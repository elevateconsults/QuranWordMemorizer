package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.learn.Introduction
import store.jaranation.quranwordmemorizer.learn.RecallSession
import store.jaranation.quranwordmemorizer.learn.StudyRepository

data class RecallState(
    val loading: Boolean = true,
    val card: ReviewCard? = null,
    /** The word as written in its verse, when that is what is being learned. */
    val word: QuranWord? = null,
    /** Half the time the meaning is shown and the Arabic has to be recalled. */
    val fromEnglish: Boolean = false,
    /** Counts every card shown, so a word that returns is a new turn. */
    val turn: Int = 0,
    val revealed: Boolean = false,
    /** Set for a new word: it is shown with its meaning and not asked about yet. */
    val meeting: Introduction? = null,
    val finished: Int = 0,
    val total: Int = 0,
    val firstTry: Int = 0,
    val missed: Int = 0
)

class RecallViewModel(application: Application) : AndroidViewModel(application) {
    private val study = StudyRepository.create(application)
    private val quran = QuranDatabase.get(application).dao()
    private var asked = 0
    /** True while an answer is being saved; the next card replaces this one in a moment. */
    private var busy = false
    private val seen = mutableSetOf<String>()
    private var session = RecallSession(emptyList())
    private val _state = MutableStateFlow(RecallState())
    val state: StateFlow<RecallState> = _state.asStateFlow()

    private var started = false

    /** With [extra], words already met are practised again, as often as the user likes. */
    fun open(extra: Boolean) {
        if (!started) start(extra) // otherwise the screen was only rebuilt
    }

    fun start(extra: Boolean) {
        started = true
        _state.value = RecallState()
        viewModelScope.launch {
            session = RecallSession(if (extra) study.buildExtraSession() else study.buildSession())
            show()
        }
    }

    fun reveal() { _state.value = _state.value.copy(revealed = true) }

    /** The new word on screen has been read. It is asked about a few cards later. */
    fun gotIt() = leaveMeeting { session.met(study.meet(it)) }

    fun alreadyKnow() = leaveMeeting {
        study.known(it)
        session.alreadyKnown()
    }

    private fun leaveMeeting(save: suspend (ReviewCard) -> Unit) {
        val card = _state.value.meeting?.card ?: return
        if (busy) return
        busy = true
        saving {
            save(card)
            show()
        }
    }

    fun answer(knew: Boolean) {
        val card = session.current ?: return
        if (!_state.value.revealed || busy) return
        val outcome = session.answer(knew)
        busy = true
        saving {
            study.record(card, outcome)
            show()
        }
    }

    private suspend fun show() {
        _state.value = RecallState(
            loading = false, card = session.current, word = session.current?.wordId?.let { quran.word(it) },
            meeting = session.current?.takeIf { !it.met }?.let { Introduction.of(quran, it) },
            // A word asked about for the first time is asked in Arabic.
            fromEnglish = session.current?.let { (it.stage > 0 || it.key in seen) && !it.key.startsWith("part:") } == true && asked % 2 == 1,
            turn = asked++, finished = session.finished, total = session.total, firstTry = session.firstTryCorrect, missed = session.missedCount
        )
        busy = false
        session.current?.takeIf { it.met }?.let { seen += it.key }
    }
}
