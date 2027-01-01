package store.jaranation.quranwordmemorizer.learn

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.AppSettings
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.quran.Lemma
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

    /** Due reviews first, then a few new words: ones the user picked, then the core words or the chapter. */
    suspend fun buildSession(): List<ReviewCard> {
        val due = progress.dueCards(today())
        return due.take(MAX_REVIEWS) + newCards(due.size)
    }

    suspend fun newCount(): Int = newCards(dueCount()).size

    suspend fun dueCards(): List<ReviewCard> = progress.dueCards(today())

    suspend fun weakest(limit: Int): List<ReviewCard> = progress.weakest(limit)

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
        val have = progress.lemmaIdsWithCards().toSet()
        return dao.coreLemmas().filter { it.id !in have }.take(limit).map { coreCard(it) }
    }

    suspend fun coreCard(lemma: Lemma): ReviewCard {
        val word = dao.firstWord(lemma.id)
        return ReviewCard(
            key = lemmaKey(lemma.id), lemmaId = lemma.id, arabic = lemma.text, meaning = lemma.meaning,
            transliteration = "", root = lemma.root, reference = reference(word)
        )
    }

    suspend fun allCoreCards(): List<ReviewCard> = dao.coreLemmas().map {
        progress.card(lemmaKey(it.id)) ?: ReviewCard(lemmaKey(it.id), it.id, it.text, it.meaning, "", it.root, "")
    }

    private suspend fun reference(word: QuranWord) = "${dao.surah(word.surah).name} ${word.surah}:${word.ayah}"

    private suspend fun chapterCards(settings: AppSettings, limit: Int): List<ReviewCard> {
        if (limit <= 0) return emptyList()
        val have = progress.lemmaIdsWithCards().toSet()
        return dao.firstWordsInRange(settings.chapterSurah, settings.chapterFrom, settings.chapterTo)
            .filter { it.lemmaId !in have }
            .take(limit)
            .map { cardFor(it) }
    }

    suspend fun cardFor(word: QuranWord): ReviewCard {
        return ReviewCard(
            key = lemmaKey(word.lemmaId),
            lemmaId = word.lemmaId,
            arabic = word.text,
            meaning = word.meaning,
            transliteration = word.transliteration,
            root = dao.lemma(word.lemmaId).root,
            reference = reference(word)
        )
    }

    /** Queues a word the user tapped while reading. Returns false if it is already being learned. */
    suspend fun addWord(word: QuranWord): Boolean {
        val card = cardFor(word)
        if (progress.card(card.key) != null) return false
        progress.save(card.copy(introducedDay = today()))
        return true
    }

    /** Adds a base word from the core list or from search. */
    suspend fun addLemma(lemmaId: Int, word: QuranWord) {
        if (lemmaId > QuranDatabase.CORE_WORDS) {
            addWord(word)
        } else if (!isLearning(lemmaId)) {
            progress.save(coreCard(dao.lemma(lemmaId)).copy(introducedDay = today()))
        }
    }

    suspend fun markKnown(lemmaId: Int, word: QuranWord) {
        val card = progress.card(lemmaKey(lemmaId))
            ?: if (lemmaId > QuranDatabase.CORE_WORDS) cardFor(word) else coreCard(dao.lemma(lemmaId))
        progress.save(Srs.known(card, today(), now()))
    }

    suspend fun remove(key: String) = progress.deleteCard(key)

    suspend fun card(key: String): ReviewCard? = progress.card(key)

    suspend fun isLearning(lemmaId: Int): Boolean = progress.card(lemmaKey(lemmaId)) != null

    suspend fun record(card: ReviewCard, outcome: RecallSession.Outcome) {
        val stored = progress.card(card.key) ?: card
        when (outcome) {
            RecallSession.Outcome.FIRST_TRY -> progress.save(Srs.answer(stored, true, today(), now()))
            RecallSession.Outcome.MISSED -> progress.save(Srs.answer(stored, false, today(), now()))
            RecallSession.Outcome.RECOVERED -> progress.save(Srs.recovered(stored, today(), now()))
            RecallSession.Outcome.MISSED_AGAIN -> Unit
        }
    }

    /**
     * An answer given on a notification. [introduce] is true when the reminder was teaching one of today's new
     * words; otherwise only words already being learned are affected.
     */
    suspend fun recordNotificationAnswer(key: String, correct: Boolean, introduce: Boolean = false) {
        val card = progress.card(key)?.takeIf { it.reps > 0 }
        if (card != null) {
            progress.save(Srs.answer(card, correct, today(), now()))
        } else if (introduce) {
            val new = progress.card(key) ?: newCards(0).firstOrNull { it.key == key } ?: return
            progress.save(if (correct) Srs.introduced(new, today(), now()) else Srs.answer(new, false, today(), now()))
        }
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

        fun lemmaKey(id: Int) = "lemma:$id"

        fun create(context: Context) = StudyRepository(
            WordDatabase.getDatabase(context), QuranDatabase.get(context), AppPreferences(context)
        )
    }
}
