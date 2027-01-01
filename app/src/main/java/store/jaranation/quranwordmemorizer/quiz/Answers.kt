package store.jaranation.quranwordmemorizer.quiz

import androidx.compose.foundation.layout.size

/** Decides whether two meanings are too alike to be offered side by side. */
object Answers {
    private val SMALL_WORDS = setOf(
        "the", "a", "an", "of", "and", "to", "is", "are", "was", "be", "he", "she", "it", "they", "we", "you", "i",
        "his", "her", "its", "their", "our", "your", "my", "them", "him", "us", "me", "in", "for", "with", "so",
        "then", "one", "who", "that", "will", "surely", "all", "or"
    )

    /** Without vowel marks, brackets, punctuation, case or a leading "the". */
    fun normalise(text: String): String = text.lowercase()
        .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
        .replace(Regex("\\p{M}"), "")
        .replace(Regex("^\\s*(and|the|a|an)\\s+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    fun alike(a: String, b: String): Boolean {
        val (x, y) = normalise(a) to normalise(b)
        if (x == y) return true
        val (wordsX, wordsY) = x.split(" ").toSet() to y.split(" ").toSet()
        val (keyX, keyY) = (wordsX - SMALL_WORDS) to (wordsY - SMALL_WORDS)
        return if (keyX.isEmpty() || keyY.isEmpty()) wordsX.any { it in wordsY } else keyX.any { it in keyY }
    }

    /** Up to [count] of [candidates], none alike to the answer or to each other. */
    fun <T> different(answer: String, candidates: Iterable<T>, count: Int, meaning: (T) -> String): List<T> {
        val chosen = mutableListOf<T>()
        for (c in candidates) {
            if (chosen.size == count) break
            if (!alike(answer, meaning(c)) && chosen.none { alike(meaning(it), meaning(c)) }) chosen += c
        }
        return chosen
    }
}
