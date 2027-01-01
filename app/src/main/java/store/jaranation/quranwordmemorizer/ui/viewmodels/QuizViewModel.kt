package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.quiz.QuizManager
import store.jaranation.quranwordmemorizer.quiz.QuizQuestion

data class QuizState(
    val question: QuizQuestion? = null,
    val picked: String? = null,
    val index: Int = 0,
    val total: Int = 0,
    val correct: Int = 0,
    val missed: List<ReviewCard> = emptyList(),
    val loading: Boolean = true
)

/** Ten quick multiple choice questions in both directions. */
class QuizViewModel(application: Application) : AndroidViewModel(application) {
    private val study = StudyRepository.create(application)
    private var questions: List<QuizQuestion> = emptyList()
    private var source = QuizSource.PRACTICE
    private val _state = MutableStateFlow(QuizState())
    val state: StateFlow<QuizState> = _state.asStateFlow()

    fun start(from: QuizSource, again: Boolean = false) {
        if (questions.isNotEmpty() && !again) return // the screen was only rebuilt
        source = from
        _state.value = QuizState()
        viewModelScope.launch {
            questions = QuizManager.create(getApplication()).questions(source, QUESTIONS, introduce = false)
            _state.value = QuizState(questions.firstOrNull(), total = questions.size, loading = false)
        }
    }

    /** [option] is null for "I don't know". */
    fun answer(option: String?) {
        val s = _state.value
        val q = s.question ?: return
        if (s.picked != null) return
        val right = option == q.correctAnswer
        _state.value = s.copy(
            picked = option ?: NO_IDEA, correct = s.correct + if (right) 1 else 0, missed = if (right) s.missed else s.missed + q.card
        )
        saving {
            study.recordAnswer(q.card.key, right)
            if (right) {
                delay(AFTER_CORRECT)
                next(s.index)
            }
        }
    }

    /** Moves on from question [from], once. */
    fun next(from: Int = _state.value.index) {
        val s = _state.value
        if (s.index != from || s.picked == null) return
        _state.value = s.copy(question = questions.getOrNull(s.index + 1), picked = null, index = s.index + 1)
    }

    companion object {
        const val QUESTIONS = 10
        const val NO_IDEA = ""
        const val AFTER_CORRECT = 700L
    }
}
