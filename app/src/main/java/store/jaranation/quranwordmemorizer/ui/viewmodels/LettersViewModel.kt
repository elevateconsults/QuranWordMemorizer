package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import store.jaranation.quranwordmemorizer.data.quran.JoinedLetters
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.RecallSession
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.statusOf

data class LettersRow(val letters: JoinedLetters, val examples: List<QuranWord>, val mark: Mark?)

/** What the lesson shows: letters with examples, or a question about letters met a moment ago. */
data class LettersStep(val row: LettersRow, val asking: Boolean)

data class LettersLesson(
    val step: LettersStep?, val turn: Int = 0, val revealed: Boolean = false, val finished: Int = 0, val total: Int = 0
)

/** The letters that join to other words: and, so, by, you, him, and so on. */
class LettersViewModel(application: Application) : AndroidViewModel(application) {
    private val quran = QuranDatabase.get(application).dao()
    private val study = StudyRepository.create(application)
    private val queue = ArrayDeque<LettersStep>()
    private val missed = mutableSetOf<String>()
    private val _lesson = MutableStateFlow<LettersLesson?>(null)
    val lesson: StateFlow<LettersLesson?> = _lesson.asStateFlow()

    val rows: StateFlow<List<LettersRow>> = combine(flow {
        emit(quran.joinedLetters().map { l ->
            val words = quran.words(l.exampleIds).associateBy { it.id }
            l to l.exampleIds.map(words::getValue)
        })
    }, study.cards) { all, cards ->
        val byKey = cards.associateBy { it.key }
        all.map { (l, examples) -> LettersRow(l, examples, statusOf(byKey[StudyRepository.lettersKey(l)])) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Three at a time: see each, then recall each in a word not shown yet. */
    fun start(chosen: LettersRow? = null) {
        val some = if (chosen != null) listOf(chosen) else {
            rows.value.filter { it.mark == null }.ifEmpty { rows.value.filter { it.mark != Mark.KNOWN } }.ifEmpty { rows.value }.take(3)
        }
        queue.clear()
        missed.clear()
        some.forEach { queue += LettersStep(it, asking = false) }
        some.forEach { queue += LettersStep(it, asking = true) }
        _lesson.value = LettersLesson(queue.firstOrNull(), total = queue.size)
    }

    fun close() { _lesson.value = null }

    fun reveal() { _lesson.value = _lesson.value?.copy(revealed = true) }

    fun gotIt() {
        val step = queue.removeFirstOrNull() ?: return
        show()
        saving { study.meet(study.lettersCard(step.row.letters)) }
    }

    fun answer(knew: Boolean) {
        val step = queue.removeFirstOrNull() ?: return
        val key = step.row.letters.key
        val before = key in missed
        if (!knew) {
            missed += key
            queue.add(minOf(2, queue.size), step)
        }
        show()
        val outcome = if (knew) (if (before) RecallSession.Outcome.RECOVERED else RecallSession.Outcome.FIRST_TRY)
            else if (before) RecallSession.Outcome.MISSED_AGAIN else RecallSession.Outcome.MISSED
        saving { study.record(study.lettersCard(step.row.letters), outcome) }
    }

    private fun show() {
        val l = _lesson.value ?: return
        _lesson.value = l.copy(step = queue.firstOrNull(), turn = l.turn + 1, revealed = false, finished = l.total - queue.size)
    }
}
