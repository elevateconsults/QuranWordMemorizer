package store.jaranation.quranwordmemorizer.learn

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.local.Word
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import java.time.LocalDate

data class ChapterProgress(
    val surahName: String,
    val from: Int,
    val to: Int,
    val baseWords: Int,
    val started: Int,
    val known: Int,
    /** Share of the words in the passage, counting repeats, that the user knows. */
    val understoodPercent: Int,
    /** Days to introduce what is left at the current daily limit. */
    val daysToFinish: Int,
    val daysLeftInGoal: Int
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

    /** Due reviews first, then a few new words: ones the user picked, then the chapter in reading order. */
    suspend fun buildSession(): List<ReviewCard> {
        val due = progress.dueCards(today())
        return due.take(MAX_REVIEWS) + newCards(due.size)
    }

    suspend fun newCount(): Int = newCards(dueCount()).size

    private suspend fun newCards(due: Int): List<ReviewCard> {
        val settings = preferences.settings.first()
        val allowance = Srs.newWordAllowance(settings.newWordsPerDay, progress.introducedOn(today()), due)
        if (allowance == 0) return emptyList()
        val waiting = progress.waitingCards().take(allowance)
        return waiting + chapterCards(settings, allowance - waiting.size)
    }

    private suspend fun chapterCards(settings: AppSettings, limit: Int): List<ReviewCard> {
        if (limit <= 0) return emptyList()
        val have = progress.lemmaIdsWithCards().toSet()
        return dao.firstWordsInRange(settings.chapterSurah, settings.chapterFrom, settings.chapterTo)
            .filter { it.lemmaId !in have }
            .take(limit)
            .map { cardFor(it) }
    }

    suspend fun cardFor(word: QuranWord): ReviewCard {
        val surah = dao.surah(word.surah)
        return ReviewCard(
            key = "lemma:${word.lemmaId}",
            lemmaId = word.lemmaId,
            arabic = word.text,
            meaning = word.meaning,
            transliteration = word.transliteration,
            root = dao.lemma(word.lemmaId).root,
            reference = "${surah.name} ${word.surah}:${word.ayah}"
        )
    }

    /** Queues a word the user tapped while reading. Returns false if it is already being learned. */
    suspend fun addWord(word: QuranWord): Boolean {
        val card = cardFor(word)
        if (progress.card(card.key) != null) return false
        progress.save(card.copy(introducedDay = today()))
        return true
    }

    suspend fun addBankWord(word: Word): Boolean {
        val card = bankCard(word)
        if (progress.card(card.key) != null) return false
        progress.save(card.copy(introducedDay = today()))
        return true
    }

    suspend fun isLearning(lemmaId: Int): Boolean = progress.card("lemma:$lemmaId") != null

    suspend fun record(card: ReviewCard, outcome: RecallSession.Outcome) {
        val stored = progress.card(card.key) ?: card
        when (outcome) {
            RecallSession.Outcome.FIRST_TRY -> progress.save(Srs.answer(stored, true, today(), now()))
            RecallSession.Outcome.MISSED -> progress.save(Srs.answer(stored, false, today(), now()))
            RecallSession.Outcome.RECOVERED -> progress.save(Srs.recovered(stored, today(), now()))
            RecallSession.Outcome.MISSED_AGAIN -> Unit
        }
    }

    /** An answer given on a notification. Only words already being learned are affected. */
    suspend fun recordNotificationAnswer(key: String, correct: Boolean) {
        val card = progress.card(key)?.takeIf { it.reps > 0 } ?: return
        progress.save(Srs.answer(card, correct, today(), now()))
    }

    suspend fun chapterProgress(): ChapterProgress {
        val s = preferences.settings.first()
        val counts = dao.lemmaCounts(s.chapterSurah, s.chapterFrom, s.chapterTo)
        val byLemma = progress.cards().first().filter { it.lemmaId != null && it.reps > 0 }.associateBy { it.lemmaId }
        val known = counts.filter { (byLemma[it.lemmaId]?.stage ?: 0) >= Srs.KNOWN_STAGE }
        val started = counts.count { it.lemmaId in byLemma }
        val left = counts.size - started
        return ChapterProgress(
            surahName = dao.surah(s.chapterSurah).name,
            from = s.chapterFrom,
            to = s.chapterTo,
            baseWords = counts.size,
            started = started,
            known = known.size,
            understoodPercent = known.sumOf { it.count } * 100 / counts.sumOf { it.count }.coerceAtLeast(1),
            daysToFinish = (left + s.newWordsPerDay - 1) / s.newWordsPerDay,
            daysLeftInGoal = (s.chapterStartDay + s.chapterDays - today()).toInt().coerceAtLeast(0)
        )
    }

    /** Share of every word in the Quran, counting repeats, whose base word the user knows. */
    suspend fun quranCoverage(): Double {
        val ids = progress.cards().first().filter { it.stage >= Srs.KNOWN_STAGE }.mapNotNull { it.lemmaId }
        return ids.chunked(500).sumOf { dao.occurrences(it) } * 100.0 / QuranDatabase.WORDS
    }

    companion object {
        const val MAX_REVIEWS = 40

        fun bankKey(id: Int) = "bank:$id"

        fun bankCard(word: Word) = ReviewCard(
            key = bankKey(word.id),
            lemmaId = null,
            arabic = word.arabicWord,
            meaning = word.englishMeaning,
            transliteration = word.transliteration.orEmpty(),
            root = word.rootWord.orEmpty(),
            reference = word.context.orEmpty()
        )

        fun create(context: Context) = StudyRepository(
            WordDatabase.getDatabase(context), QuranDatabase.get(context), AppPreferences(context)
        )
    }
}
