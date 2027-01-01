package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.learn.VerseStep

data class VerseState(
    val lesson: VerseLesson? = null,
    val index: Int = 0,
    val picked: String? = null,
    /** For each word answered so far, whether it was right. */
    val results: List<Boolean> = emptyList(),
    val atOnce: Int = 2,
    val addedMissed: Boolean = false,
    /** False when this passage was opened from the reader and not from the chapter goal. */
    val fromGoal: Boolean = true
) {
    val step: VerseStep? get() = lesson?.steps?.getOrNull(index)
    val finished get() = lesson != null && index >= lesson.steps.size
    val missed: List<VerseStep> get() = lesson?.steps.orEmpty().filterIndexed { i, _ -> results.getOrNull(i) == false }
        .distinctBy { it.word.lemmaId }
}

/** Goes through a few verses word by word, in order. */
class VerseViewModel(application: Application) : AndroidViewModel(application) {
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val goals = AppPreferences(application)
    private val preferences = QuizPreferences(application)
    private val _state = MutableStateFlow(VerseState())
    val state: StateFlow<VerseState> = _state.asStateFlow()

    /** A given verse, or with none the next ones of the chapter goal. */
    fun open(surah: Int?, verse: Int?) {
        if (_state.value.lesson != null) return // the screen was only rebuilt
        if (surah == null || verse == null) nextVerses() else viewModelScope.launch {
            _state.value = VerseState(VerseLesson.load(quran, surah, verse, verse), fromGoal = false)
        }
    }

    fun nextVerses() {
        viewModelScope.launch {
            val goal = goals.settings.first()
            val s = preferences.quizSettings.first()
            val range = VerseLesson.nextRange(goal.chapterFrom, goal.chapterTo, s.versesAtOnce, s.nextVerse)
            _state.value = VerseState(
                VerseLesson.load(quran, goal.chapterSurah, range.first, range.last), atOnce = s.versesAtOnce
            )
        }
    }

    /** Changes how many verses make up a round, starting from the verse on screen. */
    fun setAtOnce(count: Int) {
        val first = _state.value.lesson?.from ?: return
        viewModelScope.launch {
            preferences.updateVersesAtOnce(count)
            preferences.updateNextVerse(first)
            nextVerses()
        }
    }

    fun again() { _state.value = _state.value.copy(index = 0, picked = null, results = emptyList(), addedMissed = false) }

    fun answer(option: String) {
        val s = _state.value
        val step = s.step ?: return
        if (s.picked != null) return
        val right = option == step.answer
        _state.value = s.copy(picked = option, results = s.results + right)
        viewModelScope.launch {
            study.recordNotificationAnswer(StudyRepository.lemmaKey(step.word.lemmaId), right)
            if (right) {
                delay(QuizViewModel.AFTER_CORRECT)
                next(s.index)
            }
        }
    }

    /** Moves on from word [from], once. */
    fun next(from: Int = _state.value.index) {
        val s = _state.value
        if (s.index != from || s.picked == null) return
        _state.value = s.copy(index = s.index + 1, picked = null)
        val lesson = s.lesson ?: return
        if (_state.value.finished && s.fromGoal) viewModelScope.launch { preferences.updateNextVerse(lesson.to + 1) }
    }

    fun addMissed() {
        val missed = _state.value.missed
        viewModelScope.launch {
            missed.forEach { study.addLemma(it.word.lemmaId, it.word) }
            _state.value = _state.value.copy(addedMissed = true)
        }
    }
}
