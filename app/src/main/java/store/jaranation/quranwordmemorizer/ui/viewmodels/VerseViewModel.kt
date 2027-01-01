package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.learn.VerseStep
import store.jaranation.quranwordmemorizer.learn.cardKey

data class VerseState(
    val lesson: VerseLesson? = null,
    val index: Int = 0,
    val picked: String? = null,
    /** The meaning is shown, and the user says whether they knew it. */
    val revealed: Boolean = false,
    /** The user asked for options to choose from. */
    val choices: Boolean = false,
    /** For each word passed so far, whether it was right, or null if it was only shown. */
    val results: List<Boolean?> = emptyList(),
    val atOnce: Int = 2,
    val addedMissed: Boolean = false,
    /** False when this passage was opened from the reader and not from the chapter goal. */
    val fromGoal: Boolean = true
) {
    val step: VerseStep? get() = lesson?.steps?.getOrNull(index)
    val finished get() = lesson != null && index >= lesson.steps.size
    val missed: List<VerseStep> get() = lesson?.steps.orEmpty().filterIndexed { i, _ -> results.getOrNull(i) == false }
        .distinctBy { it.word.cardKey }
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
            _state.value = VerseState(VerseLesson.load(quran, study.knowledge(), surah, verse, verse), fromGoal = false)
        }
    }

    fun nextVerses() {
        viewModelScope.launch {
            val goal = goals.settings.first()
            val s = preferences.quizSettings.first()
            val range = VerseLesson.nextRange(goal.chapterFrom, goal.chapterTo, s.versesAtOnce, s.nextVerse)
            _state.value = VerseState(
                VerseLesson.load(quran, study.knowledge(), goal.chapterSurah, range.first, range.last), atOnce = s.versesAtOnce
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

    fun again() {
        val s = _state.value
        val lesson = s.lesson ?: return
        viewModelScope.launch {
            _state.value = VerseState(
                VerseLesson.load(quran, study.knowledge(), lesson.surah.id, lesson.from, lesson.to), atOnce = s.atOnce, fromGoal = s.fromGoal
            )
        }
    }

    fun reveal() { _state.value = _state.value.copy(revealed = true) }

    fun showChoices() { _state.value = _state.value.copy(choices = true) }

    /** A new word has been read. */
    fun gotIt() = pass(null) { study.meet(it) }

    fun alreadyKnow() = pass(null) { study.mark(it, Mark.KNOWN) }

    /** After seeing the meaning. */
    fun knew(right: Boolean) {
        if (_state.value.revealed) pass(right) { study.recordAnswer(study.askable(it).key, right) }
    }

    private fun pass(result: Boolean?, save: suspend (QuranWord) -> Unit) {
        val s = _state.value
        val step = s.step ?: return
        // The same word further on has now been met too.
        val lesson = if (result != null) s.lesson else s.lesson?.copy(
            steps = s.lesson.steps.map { if (it.word.cardKey == step.word.cardKey) it.copy(met = true) else it }
        )
        _state.value = s.copy(lesson = lesson, results = s.results + result)
        moveOn()
        saving { save(step.word) }
    }

    /** [option] is null for "I don't know". */
    fun answer(option: String?) {
        val s = _state.value
        val step = s.step ?: return
        if (s.picked != null) return
        val right = option == step.answer
        _state.value = s.copy(picked = option ?: QuizViewModel.NO_IDEA, results = s.results + right)
        saving {
            study.recordAnswer(study.askable(step.word).key, right)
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
        moveOn()
    }

    private fun moveOn() {
        val s = _state.value
        _state.value = s.copy(index = s.index + 1, picked = null, revealed = false, choices = false)
        val lesson = s.lesson ?: return
        if (_state.value.finished && s.fromGoal) saving { preferences.updateNextVerse(lesson.to + 1) }
    }

    fun addMissed() {
        val missed = _state.value.missed
        saving {
            missed.forEach { study.addWord(it.word) }
            _state.value = _state.value.copy(addedMissed = true)
        }
    }
}
