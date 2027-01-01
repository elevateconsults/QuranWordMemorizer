package store.jaranation.quranwordmemorizer.learn

import store.jaranation.quranwordmemorizer.data.quran.Lemma
import store.jaranation.quranwordmemorizer.data.quran.QuranDao
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.data.quran.SearchForm
import store.jaranation.quranwordmemorizer.data.quran.searchKey

data class FoundWord(val lemma: Lemma, val word: QuranWord)

/** What was found for one typed or pasted word. */
data class WordMatches(val query: String, val words: List<FoundWord>)

/** Finds Quran words from pasted Arabic (a word or a whole verse) or from an English meaning. */
class WordFinder(private val dao: QuranDao) {

    suspend fun find(text: String): List<WordMatches> {
        val arabic = text.split(Regex("[^\\p{L}\\p{M}\u0640]+")).filter { searchKey(it).isNotEmpty() }.distinctBy(::searchKey)
        if (arabic.isNotEmpty()) {
            val limit = if (arabic.size == 1) 8 else 1
            return arabic.take(MAX_WORDS).map { WordMatches(it, load(arabicForms(searchKey(it), limit))) }
        }
        val english = text.trim()
        if (english.length < 2) return emptyList()
        return listOf(WordMatches(english, load(dao.formsMeaning(english, 30))))
    }

    private suspend fun arabicForms(key: String, limit: Int): List<SearchForm> {
        var rest = key
        while (rest.isNotEmpty()) {
            dao.formsFor(rest, limit).ifEmpty { null }?.let { return it }
            // Drop joined letters such as "and", "so", "by", "the", one at a time.
            if (rest.length <= 2 || rest.first() !in PREFIXES) break
            rest = rest.drop(1)
        }
        return emptyList()
    }

    private suspend fun load(forms: List<SearchForm>) =
        forms.map { FoundWord(dao.lemma(it.lemmaId), dao.word(it.wordId)) }

    private companion object {
        const val MAX_WORDS = 40
        val PREFIXES = setOf('\u0648', '\u0641', '\u0628', '\u0644', '\u0643', '\u0633') // wa, fa, bi, l, ka, sa
    }
}
