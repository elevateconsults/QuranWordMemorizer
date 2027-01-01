package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.learn.Introduction
import store.jaranation.quranwordmemorizer.learn.LessonPlan
import store.jaranation.quranwordmemorizer.learn.LessonSession
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.Step
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.cardKey

data class LessonState(
    val title: String,
    val step: Step? = null,
    /** Counts every step shown, so one that returns is a new turn. */
    val turn: Int = 0,
    val revealed: Boolean = false,
    val meeting: Introduction? = null,
    /** The verse being recalled as a whole, for its translation. */
    val verse: Verse? = null,
    val finished: Int = 0,
    val total: Int = 0,
    val part: Int = 0,
    val parts: Int = 1,
    val marks: Map<String, Mark> = emptyMap(),
    /** The words this part was about, once it is finished. */
    val studied: List<QuranWord> = emptyList(),
    val missed: List<QuranWord> = emptyList()
) {
    val done get() = step == null
}

/** Teaches the next few words of a passage, then joins them into phrases and whole verses. */
class LessonViewModel(application: Application) : AndroidViewModel(application) {
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private var session = LessonSession(emptyList())
    private var words: List<List<QuranWord>> = emptyList()
    private var surah: Surah? = null
    private var part = 0
    private var turn = 0
    /** True while an answer is being saved; the next step replaces this one in a moment. */
    private var busy = false
    private val met = mutableListOf<QuranWord>()
    private val _state = MutableStateFlow<LessonState?>(null)
    val state: StateFlow<LessonState?> = _state.asStateFlow()

    val settings: StateFlow<AppSettings?> =
        AppPreferences(application).settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun open(surahId: Int, from: Int, to: Int) {
        if (surah != null) return // the screen was only rebuilt
        viewModelScope.launch {
            surah = quran.surah(surahId)
            words = LessonPlan.parts(quran.wordsInRange(surahId, from, to))
            part = LessonPlan.partAt(words, study.studyPlace(surahId))
            startPart()
        }
    }

    private suspend fun startPart() {
        val now = words[part]
        val sizes = now.map { it.ayah }.distinct().associateWith { quran.ayah(now.first().surah, it).wordCount }
        session = LessonSession(LessonPlan.steps(now, study.knowledge(), sizes))
        met.clear()
        show()
    }

    fun nextPart() {
        viewModelScope.launch {
            part = (part + 1) % words.size
            startPart()
        }
    }

    fun again() { viewModelScope.launch { startPart() } }

    fun reveal() { _state.value = _state.value?.copy(revealed = true) }

    fun gotIt() = leaveMeeting { word ->
        study.meet(word)
        met += word
        session.next()
    }

    fun alreadyKnow() = leaveMeeting { word ->
        study.mark(word, Mark.KNOWN)
        session.skipWord()
    }

    private fun leaveMeeting(save: suspend (QuranWord) -> Unit) {
        val word = _state.value?.meeting?.word ?: return
        if (busy) return
        busy = true
        saving {
            save(word)
            show()
        }
    }

    fun answer(knew: Boolean) {
        if (_state.value?.revealed != true || busy) return
        val step = session.current ?: return
        val outcome = session.answer(knew)
        busy = true
        saving {
            if (step is Step.Recall) study.record(study.askable(step.word), outcome)
            show()
        }
    }

    private suspend fun show() {
        val step = session.current
        val now = words[part]
        if (step == null) study.saveStudyPlace(now.first().surah, now.last().id + 1)
        val knowledge = study.knowledge()
        val first = now.first().ayah
        val last = now.last().ayah
        _state.value = LessonState(
            title = "${surah?.name} " + if (first == last) "$first" else "$first to $last",
            step = step, turn = turn++,
            meeting = (step as? Step.Meet)?.let { Introduction.of(quran, study.cardFor(it.word), it.word) },
            verse = (step as? Step.Whole)?.let { Verse(quran.ayah(it.words.first().surah, it.words.first().ayah), it.words) },
            finished = session.finished, total = session.total, part = part, parts = words.size,
            marks = now.associate { it.cardKey to knowledge.mark(it) },
            studied = met.toList(), missed = session.missedWords
        )
        busy = false
    }
}
