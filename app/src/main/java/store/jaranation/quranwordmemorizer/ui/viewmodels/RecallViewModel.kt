package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.learn.RecallSession
import store.jaranation.quranwordmemorizer.learn.StudyRepository

data class RecallState(
    val loading: Boolean = true,
    val card: ReviewCard? = null,
    /** Half the time the meaning is shown and the Arabic has to be recalled. */
    val fromEnglish: Boolean = false,
    /** Counts every card shown, so a word that returns is a new turn. */
    val turn: Int = 0,
    val revealed: Boolean = false,
    val finished: Int = 0,
    val total: Int = 0,
    val firstTry: Int = 0,
    val missed: Int = 0
)

class RecallViewModel(application: Application) : AndroidViewModel(application) {
    private val study = StudyRepository.create(application)
    private var asked = 0
    private val seen = mutableSetOf<String>()
    private var session = RecallSession(emptyList())
    private val _state = MutableStateFlow(RecallState())
    val state: StateFlow<RecallState> = _state.asStateFlow()

    init { start() }

    fun start() {
        _state.value = RecallState()
        viewModelScope.launch {
            session = RecallSession(study.buildSession())
            show()
        }
    }

    fun reveal() { _state.value = _state.value.copy(revealed = true) }

    fun answer(knew: Boolean) {
        val card = session.current ?: return
        if (!_state.value.revealed) return
        val outcome = session.answer(knew)
        show()
        viewModelScope.launch { study.record(card, outcome) }
    }

    private fun show() {
        _state.value = RecallState(
            loading = false, card = session.current,
            // A brand new word is first met in Arabic.
            fromEnglish = session.current?.let { it.reps > 0 || it.key in seen } == true && asked % 2 == 1, turn = asked++, finished = session.finished, total = session.total,
            firstTry = session.firstTryCorrect, missed = session.missedCount
        )
        session.current?.let { seen += it.key }
    }
}
