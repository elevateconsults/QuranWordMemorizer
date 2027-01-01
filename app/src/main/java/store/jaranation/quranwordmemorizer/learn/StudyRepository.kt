package store.jaranation.quranwordmemorizer.learn

import android.content.Context
import androidx.compose.foundation.layout.size
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.local.StudyPlace
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.quran.JoinedLetters
import store.jaranation.quranwordmemorizer.data.quran.Lemma
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord

data class ChapterProgress(
    val surahName: String,
    val from: Int,
    val to: Int,
    /** Different words as they are written, so joined forms count separately. */
    val words: Int,
    val met: Int,
    val known: Int,
    /** Share of the words in the passage, counting repeats, that the user knows as they are written there. */
    val understoodPercent: Int,
    /** True once every word has been marked or met. */
    val sorted: Boolean
)

class StudyRepository(
    private val words: WordDatabase,
    private val quran: QuranDatabase,
    private val preferences: AppPreferences,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
    private val now: () -> Long = System::currentTimeMillis
) {
    private val progress = words.progressDao()
    private val dao = quran.dao()

    val cards: Flow<List<ReviewCard>> = progress.cards()

    suspend fun dueCount(): Int = progress.dueCards(today()).size

    /** Due reviews first, then a few new words: ones the user picked, then the core words or the chapter. */
    suspend fun buildSession(): List<ReviewCard> {
        val due = progress.dueCards(today())
        return due.take(MAX_REVIEWS) + newCards(due.size)
    }

    suspend fun newCount(): Int = newCards(dueCount()).size

    suspend fun dueCards(): List<ReviewCard> = progress.dueCards(today())

    suspend fun metCards(): List<ReviewCard> = progress.metCards()

    /** Extra practice, as often as the user likes: any words already met, without bringing in new ones. */
    suspend fun buildExtraSession(random: Random = Random.Default): List<ReviewCard> =
        Rotation.pick(metCards(), EXTRA, random)

    suspend fun newCards(due: Int): List<ReviewCard> {
        val settings = preferences.settings.first()
        val allowance = Srs.newWordAllowance(settings.newWordsPerDay, progress.introducedOn(today()), due)
        if (allowance == 0) return emptyList()
        val waiting = progress.waitingCards().take(allowance)
        val room = allowance - waiting.size
        if (room <= 0) return waiting
        val fromFirst = if (settings.newWordsFrom == NewWords.CORE) coreCards(room) else chapterCards(settings, room)
        // When one list is finished, carry on with the other.
        val more = when {
            fromFirst.size == room -> emptyList()
            settings.newWordsFrom == NewWords.CORE -> chapterCards(settings, room - fromFirst.size)
            else -> coreCards(room + fromFirst.size).filter { c -> fromFirst.none { it.key == c.key } }.take(room - fromFirst.size)
        }
        return waiting + fromFirst + more
    }

    private suspend fun coreCards(limit: Int): List<ReviewCard> {
        val have = progress.allCards().map { it.key }.toSet()
        return dao.coreLemmas().filter { lemmaKey(it.id) !in have }.take(limit).map { baseCard(it) }
    }

    /** A base word by itself. */
    suspend fun baseCard(lemma: Lemma): ReviewCard = ReviewCard(
        key = lemmaKey(lemma.id), lemmaId = lemma.id, arabic = lemma.text, meaning = lemma.meaning,
        transliteration = "", root = lemma.root, reference = reference(dao.firstWord(lemma.id))
    )

    suspend fun allCoreCards(): List<ReviewCard> {
        val have = progress.allCards().associateBy { it.key }
        return dao.coreLemmas().map {
            have[lemmaKey(it.id)] ?: ReviewCard(lemmaKey(it.id), it.id, it.text, it.meaning, "", it.root, "")
        }
    }

    private suspend fun reference(word: QuranWord) = "${dao.surah(word.surah).name} ${word.reference}"

    private suspend fun chapterCards(settings: AppSettings, limit: Int): List<ReviewCard> {
        if (limit <= 0) return emptyList()
        val knowledge = knowledge()
        return dao.wordsInRange(settings.chapterSurah, settings.chapterFrom, settings.chapterTo)
            .filter { knowledge.card(it) == null }.distinctBy { it.cardKey }
            .take(limit).map { cardFor(it) }
    }

    /** The card for a word as it is written in a verse. A word with nothing joined is its base word. */
    suspend fun cardFor(word: QuranWord): ReviewCard {
        val lemma = dao.lemma(word.lemmaId)
        if (word.plain) return baseCard(lemma)
        return ReviewCard(
            key = word.cardKey, lemmaId = word.lemmaId, arabic = word.text, meaning = word.meaning,
            transliteration = word.transliteration, root = lemma.root, reference = reference(word), wordId = word.id
        )
    }

    suspend fun knowledge() = Knowledge(progress.allCards())

    /** Saves how well the user says they know a word, as it is written in a verse. */
    suspend fun mark(word: QuranWord, mark: Mark) = markCard(knowledge().card(word) ?: cardFor(word), mark)

    /** The same for a base word. */
    suspend fun markBase(lemmaId: Int, mark: Mark) =
        markCard(progress.card(lemmaKey(lemmaId)) ?: baseCard(dao.lemma(lemmaId)), mark)

    /** Saves many at once, when sorting is finished. */
    suspend fun markAll(marks: Map<QuranWord, Mark>) {
        val knowledge = knowledge()
        marks.filter { (word, mark) -> statusOf(knowledge.card(word)) != mark }
            .forEach { (word, mark) -> markCard(knowledge.card(word) ?: cardFor(word), mark) }
    }

    private suspend fun markCard(card: ReviewCard, mark: Mark) {
        val saved = progress.card(card.key)
        if (saved != null && statusOf(saved) == mark) return
        progress.save(
            when (mark) {
                Mark.NEW -> Srs.startAgain(card).copy(introducedDay = today())
                Mark.UNSURE -> Srs.unsure(card, today(), now())
                Mark.KNOWN -> Srs.known(card, today(), now())
            }
        )
        // Whoever knows a word with letters joined also knows the word inside, so it needn't be introduced later.
        val lemmaId = card.lemmaId
        if (mark == Mark.KNOWN && card.wordId != null && lemmaId != null && lemmaId <= QuranDatabase.CORE_WORDS &&
            progress.card(lemmaKey(lemmaId)) == null
        ) progress.save(Srs.known(baseCard(dao.lemma(lemmaId)), today(), now()))
    }

    suspend fun coreNotKnown(): List<Lemma> {
        val known = progress.allCards().filter { statusOf(it) == Mark.KNOWN }.map { it.key }.toSet()
        return dao.coreLemmas().filter { lemmaKey(it.id) !in known }
    }

    /** The result of looking through some core words. Words the user missed are learned a few a day. */
    suspend fun saveCheck(known: List<Lemma>, missed: List<Lemma>) {
        known.forEach { markBase(it.id, Mark.KNOWN) }
        missed.forEach { if (progress.card(lemmaKey(it.id)) == null) progress.save(baseCard(it).copy(introducedDay = today())) }
    }

    /** A new word has been shown with its meaning. Returns its card, ready to be asked about. */
    suspend fun meet(card: ReviewCard): ReviewCard {
        val met = Srs.meet(progress.card(card.key) ?: card, today(), now())
        progress.save(met)
        return met
    }

    suspend fun meet(word: QuranWord): ReviewCard = meet(knowledge().card(word) ?: cardFor(word))

    /** Joined letters, learned in their own lesson. */
    fun lettersCard(letters: JoinedLetters) = ReviewCard(
        key = lettersKey(letters), lemmaId = null, arabic = letters.arabic, meaning = letters.meaning, transliteration = "",
        root = "", reference = ""
    )

    suspend fun known(card: ReviewCard) = markCard(progress.card(card.key) ?: card, Mark.KNOWN)

    /** The card of a word that is about to be asked about. */
    suspend fun askable(word: QuranWord): ReviewCard = knowledge().card(word) ?: cardFor(word)

    /** Queues a word the user tapped while reading. Returns false if it is already being learned. */
    suspend fun addWord(word: QuranWord): Boolean {
        if (knowledge().card(word) != null) return false
        progress.save(cardFor(word).copy(introducedDay = today()))
        return true
    }

    /** Queues a base word from the core list or from search. */
    suspend fun addBase(lemmaId: Int) {
        if (progress.card(lemmaKey(lemmaId)) == null) progress.save(baseCard(dao.lemma(lemmaId)).copy(introducedDay = today()))
    }

    suspend fun remove(key: String) = progress.deleteCard(key)

    suspend fun card(key: String): ReviewCard? = progress.card(key)

    /** The card of a word that may not have been saved yet: a word in a verse, or a base word. */
    suspend fun cardOf(key: String, wordId: Int): ReviewCard? = progress.card(key)
        ?: if (wordId > 0) cardFor(dao.word(wordId)) else key.removePrefix("lemma:").toIntOrNull()?.let { baseCard(dao.lemma(it)) }

    suspend fun record(card: ReviewCard, outcome: RecallSession.Outcome) {
        val stored = progress.card(card.key) ?: card
        when (outcome) {
            RecallSession.Outcome.FIRST_TRY -> progress.save(Srs.answer(stored, true, today(), now()))
            RecallSession.Outcome.MISSED -> progress.save(Srs.answer(stored, false, today(), now()))
            RecallSession.Outcome.RECOVERED -> progress.save(Srs.recovered(stored, today(), now()))
            RecallSession.Outcome.MISSED_AGAIN -> Unit
        }
    }

    /** An answer to a question outside a practice session. Only words already met are affected. */
    suspend fun recordAnswer(key: String, correct: Boolean) {
        val card = progress.card(key)?.takeIf { it.met } ?: return
        progress.save(Srs.answer(card, correct, today(), now()))
    }

    suspend fun chapterProgress(): ChapterProgress {
        val s = preferences.settings.first()
        return passageProgress(s.chapterSurah, s.chapterFrom, s.chapterTo)
    }

    suspend fun passageProgress(surah: Int, from: Int, to: Int): ChapterProgress {
        val words = dao.wordsInRange(surah, from, to)
        val knowledge = knowledge()
        val different = words.distinctBy { it.cardKey }
        return ChapterProgress(
            surahName = dao.surah(surah).name,
            from = from,
            to = to,
            words = different.size,
            met = different.count { knowledge.met(it) },
            known = different.count { knowledge.mark(it) == Mark.KNOWN },
            understoodPercent = words.count { knowledge.mark(it) == Mark.KNOWN } * 100 / words.size.coerceAtLeast(1),
            sorted = different.all { knowledge.card(it) != null }
        )
    }

    suspend fun studyPlace(surah: Int): Int? = progress.studyPlace(surah)

    suspend fun saveStudyPlace(surah: Int, wordId: Int) = progress.save(StudyPlace(surah, wordId))

    /** Share of every word in the Quran, counting repeats, whose base word the user knows. */
    suspend fun quranCoverage(): Double {
        val ids = progress.cards().first().filter { it.stage >= Srs.KNOWN_STAGE }.mapNotNull { it.lemmaId }.distinct()
        return ids.chunked(500).sumOf { dao.occurrences(it) } * 100.0 / QuranDatabase.WORDS
    }

    companion object {
        fun lettersKey(letters: JoinedLetters) = "part:${letters.key}"

        const val MAX_REVIEWS = 40
        const val EXTRA = 20

        fun create(context: Context) = StudyRepository(
            WordDatabase.getDatabase(context), QuranDatabase.get(context), AppPreferences(context)
        )
    }
}
