package store.jaranation.quranwordmemorizer.learn

import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.quran.QuranWord

/** How well the user knows a word. */
enum class Mark(val label: String) { NEW("New"), UNSURE("Not sure"), KNOWN("Know") }

fun lemmaKey(id: Int) = "lemma:$id"

/** What is learned about a word in a verse: its base word when nothing is joined or changed, otherwise the word as written. */
val QuranWord.cardKey get() = if (plain) lemmaKey(lemmaId) else "form:$formId"

/** Null when nothing has been saved about the word. */
fun statusOf(card: ReviewCard?): Mark? = when {
    card == null -> null
    !card.met -> Mark.NEW
    card.stage < Srs.KNOWN_STAGE -> Mark.UNSURE
    else -> Mark.KNOWN
}

/** What the user knows right now, applied to words in verses. */
class Knowledge(cards: List<ReviewCard>) {
    private val byKey = cards.associateBy { it.key }
    private val familiar = cards.filter { it.met }.mapNotNull { it.lemmaId }.toSet()

    fun card(word: QuranWord): ReviewCard? = byKey[word.cardKey]
        // Version 1.3 kept the word as written on its base word's card.
        ?: byKey[lemmaKey(word.lemmaId)]?.takeIf { it.arabic == word.text }

    fun met(word: QuranWord) = card(word)?.met == true

    fun mark(word: QuranWord): Mark = statusOf(card(word)) ?: Mark.NEW

    /** A first guess for sorting: a familiar word that looks different here is probably hard to recognise. */
    fun guess(word: QuranWord): Mark =
        statusOf(card(word)) ?: if (word.lemmaId in familiar) Mark.UNSURE else Mark.NEW
}
