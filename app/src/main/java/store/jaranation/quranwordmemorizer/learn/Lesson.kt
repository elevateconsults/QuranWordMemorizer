package store.jaranation.quranwordmemorizer.learn

import androidx.compose.foundation.layout.size
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.quran.QuranWord

/** One screen of a lesson. */
sealed interface Step {
    val words: List<QuranWord>

    /** Show a word with its meaning. */
    data class Meet(val word: QuranWord) : Step { override val words get() = listOf(word) }

    /** Recall one word, without options. */
    data class Recall(val word: QuranWord) : Step { override val words get() = listOf(word) }

    /** Recall a few words together. */
    data class Phrase(override val words: List<QuranWord>) : Step

    /** Recall a whole verse, or a whole part of a long one. */
    data class Whole(override val words: List<QuranWord>, val complete: Boolean) : Step
}

/** Breaks a passage into short lessons: meet the new words, recall them, then join them into phrases and verses. */
object LessonPlan {
    private const val PART = 10
    private const val LONGEST = 14
    private val PAUSES = setOf('\u06D6', '\u06D7', '\u06D8', '\u06DA')

    /** Short verses together, one longer verse alone, and a long verse in parts that end at its pause marks. */
    fun parts(words: List<QuranWord>): List<List<QuranWord>> {
        val parts = mutableListOf<List<QuranWord>>()
        words.groupBy { it.ayah }.values.forEach { verse ->
            val last = parts.lastOrNull()
            when {
                verse.size > LONGEST -> parts += splitLong(verse)
                last != null && last.size + verse.size <= PART && startsVerse(last) -> parts[parts.lastIndex] = last + verse
                else -> parts += verse
            }
        }
        return parts
    }

    private fun startsVerse(part: List<QuranWord>) = part.first().position == 1

    private fun splitLong(verse: List<QuranWord>): List<List<QuranWord>> {
        val phrases = mutableListOf<MutableList<QuranWord>>(mutableListOf())
        verse.forEach { w ->
            phrases.last() += w
            if (w.afterMark.any { it in PAUSES } && w !== verse.last()) phrases += mutableListOf<QuranWord>()
        }
        val even = phrases.flatMap { evenly(it, LONGEST, PART) }
        return even.fold(mutableListOf()) { parts, next ->
            if (parts.isNotEmpty() && parts.last().size + next.size <= PART) parts[parts.lastIndex] = parts.last() + next else parts += next
            parts
        }
    }

    private fun evenly(words: List<QuranWord>, most: Int, aim: Int): List<List<QuranWord>> {
        if (words.size <= most) return listOf(words)
        val count = (words.size + aim - 1) / aim
        return (0 until count).map { words.subList(words.size * it / count, words.size * (it + 1) / count) }
    }

    /** The part that begins after the place reached, or the first one. */
    fun partAt(parts: List<List<QuranWord>>, place: Int?): Int =
        if (place == null) 0 else parts.indexOfFirst { it.last().id >= place }.coerceAtLeast(0)

    fun steps(part: List<QuranWord>, knowledge: Knowledge, verseSizes: Map<Int, Int>): List<Step> {
        val steps = mutableListOf<Step>()
        val done = mutableSetOf<String>()
        part.groupBy { it.ayah }.values.forEach { verse ->
            val phrases = evenly(verse, 4, 3)
            phrases.forEach { phrase ->
                val fresh = phrase.distinctBy { it.cardKey }.filter { it.cardKey !in done }
                fresh.filter { !knowledge.met(it) }.forEach { steps += Step.Meet(it) }
                fresh.filter { knowledge.mark(it) != Mark.KNOWN }.forEach { steps += Step.Recall(it) }
                done += fresh.map { it.cardKey }
                if (phrases.size > 1 && phrase.any { knowledge.mark(it) != Mark.KNOWN }) steps += Step.Phrase(phrase)
            }
            steps += Step.Whole(verse, verse.size == verseSizes[verse.first().ayah])
        }
        return steps
    }
}

/** Goes through the steps. Anything missed returns a few steps later until it is recalled. */
class LessonSession(steps: List<Step>) {
    private val queue = ArrayDeque(steps)
    private val missed = mutableSetOf<Step>()

    val total = steps.size
    val current get() = queue.firstOrNull()
    val finished get() = total - queue.size
    val missedWords get() = missed.filterIsInstance<Step.Recall>().map { it.word }

    fun next() { queue.removeFirst() }

    /** A word about to be met is already known, so it isn't asked about by itself either. */
    fun skipWord(): Int {
        val word = (queue.removeFirst() as Step.Meet).word
        return queue.filter { it is Step.Recall && it.word.cardKey == word.cardKey }.onEach(queue::remove).size
    }

    fun answer(knew: Boolean): RecallSession.Outcome {
        val step = queue.removeFirst()
        val before = step in missed
        if (knew) return if (before) RecallSession.Outcome.RECOVERED else RecallSession.Outcome.FIRST_TRY
        missed += step
        queue.add(minOf(RecallSession.RETURN_AFTER, queue.size), step)
        return if (before) RecallSession.Outcome.MISSED_AGAIN else RecallSession.Outcome.MISSED
    }
}
