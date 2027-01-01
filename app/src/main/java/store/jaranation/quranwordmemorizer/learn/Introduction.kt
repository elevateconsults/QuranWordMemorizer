package store.jaranation.quranwordmemorizer.learn

import androidx.compose.foundation.layout.size
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.quran.Ayah
import store.jaranation.quranwordmemorizer.data.quran.Lemma
import store.jaranation.quranwordmemorizer.data.quran.QuranDao
import store.jaranation.quranwordmemorizer.data.quran.QuranWord

/** A word inside its verse, or inside a few words of it when the verse is long. */
data class Excerpt(val word: QuranWord, val words: List<QuranWord>, val ayah: Ayah, val reference: String) {
    val whole get() = words.size == ayah.wordCount
}

/** Everything shown when a word is met for the first time. */
data class Introduction(
    val card: ReviewCard,
    /** Null only for words typed in by hand in old versions. */
    val word: QuranWord?,
    val lemma: Lemma?,
    val verse: Excerpt?,
    val others: List<Excerpt>
) {
    /** True when the page is about the word as it is written in the verse, not its base word. */
    val asWritten get() = card.wordId != null

    companion object {
        private const val LONG = 14
        private const val AROUND = 4

        suspend fun of(dao: QuranDao, card: ReviewCard, place: QuranWord? = null): Introduction {
            val lemmaId = card.lemmaId ?: return Introduction(card, null, null, null, emptyList())
            val word = place ?: card.wordId?.let { dao.word(it) } ?: dao.clearestWord(lemmaId)
            val lemma = dao.lemma(lemmaId)
            return Introduction(card, word, lemma, excerpt(dao, word), others(dao, word, lemma))
        }

        suspend fun excerpt(dao: QuranDao, word: QuranWord): Excerpt {
            val ayah = dao.ayah(word.surah, word.ayah)
            val all = dao.wordsInRange(word.surah, word.ayah, word.ayah)
            val at = all.indexOfFirst { it.id == word.id }
            val shown = if (all.size <= LONG) all else {
                val from = (at - AROUND).coerceIn(0, all.size - 2 * AROUND - 1)
                all.subList(from, from + 2 * AROUND + 1)
            }
            return Excerpt(word, shown, ayah, "${dao.surah(word.surah).name} ${word.reference}")
        }

        /** The base word in another shape first, then other words with the same root letters. */
        private suspend fun others(dao: QuranDao, word: QuranWord, lemma: Lemma): List<Excerpt> {
            val candidates = (if (lemma.root.isEmpty()) dao.wordsOfLemma(lemma.id, word.id) else dao.wordsOfRoot(lemma.root, word.formId))
                .filter { it.surah != word.surah || it.ayah != word.ayah }
            val chosen = mutableListOf<QuranWord>()
            fun add(w: QuranWord?) {
                if (w != null && chosen.none { it.id == w.id || (it.surah == w.surah && it.ayah == w.ayah) }) chosen += w
            }
            add(candidates.firstOrNull { it.lemmaId == lemma.id })
            candidates.distinctBy { it.lemmaId }.forEach { if (chosen.size < 3) add(it) }
            candidates.distinctBy { it.formId }.forEach { if (chosen.size < 3) add(it) }
            return chosen.map { excerpt(dao, it) }
        }
    }
}
