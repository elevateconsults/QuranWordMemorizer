package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.WordFinder
import store.jaranation.quranwordmemorizer.learn.lemmaKey
import store.jaranation.quranwordmemorizer.learn.statusOf

data class WordRow(
    val key: String, val lemmaId: Int?, val arabic: String, val meaning: String, val status: Mark?,
    /** The place it was found, if not its first. */
    val wordId: Int? = null,
    /** How a pasted word is written in the Quran, when that differs from the base word. */
    val form: String? = null
)

data class FoundGroup(val query: String, val rows: List<WordRow>)

data class WordLists(val core: List<WordRow>, val mine: List<WordRow>, val coreKnown: Int, val coreStarted: Int)

/** The core 333, the user's own list, and search. */
@OptIn(ExperimentalCoroutinesApi::class)
class WordsViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val finder = WordFinder(dao)

    val query = MutableStateFlow("")

    val lists: StateFlow<WordLists?> = combine(flow { emit(dao.coreLemmas()) }, study.cards) { core, cards ->
        val byKey = cards.associateBy { it.key }
        val rows = core.map {
            WordRow(lemmaKey(it.id), it.id, it.text, it.meaning, statusOf(byKey[lemmaKey(it.id)]))
        }
        WordLists(
            rows,
            // Newest first, so a word just added is at the top.
            cards.sortedByDescending { it.introducedDay }.map { WordRow(it.key, it.lemmaId, it.arabic, it.meaning, statusOf(it), it.wordId) },
            rows.count { it.status == Mark.KNOWN },
            rows.count { it.status == Mark.UNSURE || it.status == Mark.KNOWN }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Null while searching or with nothing typed. */
    val found: StateFlow<List<FoundGroup>?> = query.mapLatest { text ->
        if (text.isBlank()) return@mapLatest null
        delay(200) // wait for typing to settle
        finder.find(text)
    }.combine(study.cards) { groups, cards ->
        val byKey = cards.associateBy { it.key }
        groups?.map { g ->
            FoundGroup(g.query, g.words.map { (lemma, word) ->
                val key = lemmaKey(lemma.id)
                WordRow(key, lemma.id, lemma.text, lemma.meaning, statusOf(byKey[key]), word.id, word.text)
            })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    suspend fun detail(row: WordRow): WordDetail? {
        val lemmaId = row.lemmaId ?: return null // added by hand in an older version
        val word = row.wordId?.let { dao.word(it) } ?: dao.firstWord(lemmaId)
        return WordDetail(word, dao.lemma(lemmaId), "${dao.surah(word.surah).name} ${word.surah}:${word.ayah}", study.card(row.key),
            asBaseWord = row.key == lemmaKey(lemmaId))
    }

    fun add(row: WordRow) {
        val lemmaId = row.lemmaId ?: return
        saving { study.addBase(lemmaId) }
    }

    fun addAll(rows: List<WordRow>) = rows.filter { it.status == null }.forEach(::add)

    fun mark(d: WordDetail, mark: Mark) {
        saving { if (d.asBaseWord) study.markBase(d.lemma.id, mark) else study.mark(d.word, mark) }
    }

    fun remove(key: String) { saving { study.remove(key) } }
}
