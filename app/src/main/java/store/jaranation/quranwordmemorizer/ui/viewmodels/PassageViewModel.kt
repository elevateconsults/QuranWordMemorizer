package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.learn.ChapterProgress
import store.jaranation.quranwordmemorizer.learn.Knowledge
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.cardKey

/** Verses of a surah with how well each word is known. */
data class PassageState(
    val surah: Surah,
    val from: Int,
    val to: Int,
    val verses: List<Verse>,
    val marks: Map<String, Mark>,
    val progress: ChapterProgress,
    val page: Int,
    /** For a long passage: its parts of ten verses, to choose from. */
    val ranges: List<RangeRow> = emptyList()
) {
    val title get() = surah.name
    val label get() = versesLabel(surah, from, to)
    fun mark(word: QuranWord) = marks[word.cardKey] ?: Mark.NEW
}

data class RangeRow(val from: Int, val to: Int, val understoodPercent: Int)

class PassageViewModel(application: Application) : AndroidViewModel(application) {
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val place = MutableStateFlow<Triple<Int, Int, Int>?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<PassageState?> = combine(place.filterNotNull(), study.cards) { p, cards -> p to cards }
        .mapLatest { (p, cards) -> build(p.first, p.second, p.third, Knowledge(cards)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun open(surah: Int, from: Int, to: Int) { place.value = Triple(surah, from, to) }

    private suspend fun build(surah: Int, from: Int, to: Int, knowledge: Knowledge): PassageState {
        val all = quran.wordsInRange(surah, from, to)
        fun percent(words: List<QuranWord>) = words.count { knowledge.mark(it) == Mark.KNOWN } * 100 / words.size.coerceAtLeast(1)
        val long = to - from + 1 > LONG
        val byVerse = all.groupBy { it.ayah }
        return PassageState(
            quran.surah(surah), from, to,
            verses = if (long) emptyList() else byVerse.map { (n, words) -> Verse(quran.ayah(surah, n), words) },
            marks = all.associate { it.cardKey to knowledge.mark(it) },
            progress = study.passageProgress(surah, from, to),
            page = quran.pageOf(surah, from),
            ranges = if (!long) emptyList() else (from..to step PART).map { first ->
                val last = minOf(first + PART - 1, to)
                RangeRow(first, last, percent((first..last).flatMap { byVerse[it].orEmpty() }))
            }
        )
    }

    suspend fun detail(word: QuranWord) = WordDetail(
        word, quran.lemma(word.lemmaId), "${quran.surah(word.surah).name} ${word.reference}", study.knowledge().card(word)
    )

    suspend fun mark(d: WordDetail, mark: Mark) = study.mark(d.word, mark)
    suspend fun remove(d: WordDetail) { d.card?.let { study.remove(it.key) } }

    companion object {
        /** More verses than this are chosen from in parts. */
        const val LONG = 15
        const val PART = 10
    }
}

data class SortState(
    val verses: List<Verse>,
    /** Each different word once, in reading order. */
    val words: List<QuranWord>,
    val marks: Map<String, Mark>,
    val index: Int = 0,
    val showMeaning: Boolean = false
) {
    val current get() = words.getOrNull(index)
    val finished get() = index >= words.size
    fun count(mark: Mark) = marks.values.count { it == mark }
}

/** Goes through a passage word by word, and saves how well each is known. */
class SortViewModel(application: Application) : AndroidViewModel(application) {
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val _state = MutableStateFlow<SortState?>(null)
    val state: StateFlow<SortState?> = _state.asStateFlow()

    fun open(surah: Int, from: Int, to: Int) {
        if (_state.value != null) return // the screen was only rebuilt
        viewModelScope.launch {
            val all = quran.wordsInRange(surah, from, to)
            val knowledge = study.knowledge()
            val words = all.distinctBy { it.cardKey }
            _state.value = SortState(
                all.groupBy { it.ayah }.map { (n, verse) -> Verse(quran.ayah(surah, n), verse) }, words,
                words.associate { it.cardKey to knowledge.guess(it) },
                // Words marked before are kept; begin at the first one that isn't.
                words.indexOfFirst { knowledge.card(it) == null }.coerceAtLeast(0)
            )
        }
    }

    fun choose(mark: Mark) {
        val s = _state.value ?: return
        val word = s.current ?: return
        _state.value = s.copy(marks = s.marks + (word.cardKey to mark), index = s.index + 1, showMeaning = false)
        saving { study.mark(word, mark) }
    }

    fun goTo(word: QuranWord) {
        val s = _state.value ?: return
        val index = s.words.indexOfFirst { it.cardKey == word.cardKey }
        if (index >= 0) _state.value = s.copy(index = index, showMeaning = false)
    }

    fun showMeaning() { _state.value = _state.value?.copy(showMeaning = true) }

    /** Keeps the app's guesses for the words not looked at. */
    fun keepRest() {
        val s = _state.value ?: return
        _state.value = s.copy(index = s.words.size)
    }

    fun save(then: () -> Unit) {
        val s = _state.value ?: return
        viewModelScope.launch {
            study.markAll(s.words.associateWith { s.marks.getValue(it.cardKey) })
            then()
        }
    }
}
