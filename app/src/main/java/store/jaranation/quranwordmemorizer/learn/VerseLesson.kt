package store.jaranation.quranwordmemorizer.learn

import androidx.compose.foundation.layout.size
import kotlin.random.Random
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.quran.QuranDao
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.quiz.Answers

/** One word of a verse. A word not [met] yet is shown with its meaning and not asked about. */
data class VerseStep(val word: QuranWord, val options: List<String>, val met: Boolean) {
    val answer get() = word.meaning
}

/** A few verses, asked word by word in order. */
data class VerseLesson(val surah: Surah, val from: Int, val to: Int, val steps: List<VerseStep>) {
    val title get() = "${surah.name} " + if (from == to) "$from" else "$from to $to"

    companion object {
        /** The same verses always give the same choices, so a notification can carry on where it was. */
        suspend fun load(dao: QuranDao, knowledge: Knowledge, surah: Int, from: Int, to: Int): VerseLesson {
            val words = dao.wordsInRange(surah, from, to)
            val common = dao.coreLemmas().map { it.meaning }
            return VerseLesson(dao.surah(surah), from, to, words.map { word ->
                val random = Random(word.id)
                // Words from the same verses first: telling neighbours apart is what reading needs.
                val candidates = words.map { it.meaning }.distinct().shuffled(random).take(12) + common.shuffled(random)
                val wrong = Answers.different(word.meaning, candidates, 2) { it }
                VerseStep(word, (wrong + word.meaning).shuffled(random), knowledge.met(word))
            })
        }

        /** The next [size] verses of the goal, starting again after the last one. */
        fun nextRange(goalFrom: Int, goalTo: Int, size: Int, pointer: Int): IntRange {
            val start = if (pointer in goalFrom..goalTo) pointer else goalFrom
            return start..minOf(start + size - 1, goalTo)
        }
    }
}
