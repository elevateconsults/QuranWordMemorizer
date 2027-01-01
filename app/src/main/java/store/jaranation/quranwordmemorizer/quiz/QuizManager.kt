package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import java.time.LocalDate
import kotlin.random.Random

enum class QuestionType { ARABIC_TO_ENGLISH, ENGLISH_TO_ARABIC }

data class QuizQuestion(
    val card: ReviewCard,
    val options: List<String>,
    val correctAnswer: String,
    val type: QuestionType
)

/** Chooses what a reminder asks, following the user's chosen source. */
class QuizManager(
    private val words: WordDatabase,
    private val quran: QuranDatabase,
    private val random: Random = Random.Default,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
    private val prepare: suspend () -> Unit = {}
) {
    suspend fun generateQuestion(settings: QuizSettings): QuizQuestion? {
        prepare()
        val card = pick(settings) ?: return null
        val type = if (random.nextFloat() < 0.8f) QuestionType.ARABIC_TO_ENGLISH else QuestionType.ENGLISH_TO_ARABIC
        val answer = if (type == QuestionType.ARABIC_TO_ENGLISH) card.meaning else card.arabic
        val wrong = wrongAnswers(card, type)
        if (wrong.size < 2) return null
        return QuizQuestion(card, (wrong + answer).shuffled(random), answer, type)
    }

    private suspend fun pick(settings: QuizSettings): ReviewCard? {
        val dao = words.wordDao()
        val pool = when (settings.activeSource(today())) {
            QuizSource.PRACTICE -> {
                val due = words.progressDao().dueCards(today())
                due.take(10).ifEmpty { words.progressDao().weakest(10) }
                    // Nothing learned yet: the starter words keep reminders useful from day one.
                    .ifEmpty { dao.getWordsBySource("quranic").first().map(StudyRepository::bankCard) }
            }
            QuizSource.STARTER -> dao.getWordsBySource("quranic").first().map(StudyRepository::bankCard)
            QuizSource.USER -> dao.getWordsBySource("user").first().map(StudyRepository::bankCard)
            QuizSource.BOTH -> dao.getAllWords().first().map(StudyRepository::bankCard)
            QuizSource.SELECTED -> dao.getWordsByIdsSync(settings.selectedWordIds.toList()).map(StudyRepository::bankCard)
        }
        return pool.randomOrNull(random)
    }

    private suspend fun wrongAnswers(card: ReviewCard, type: QuestionType): List<String> {
        val arabicToEnglish = type == QuestionType.ARABIC_TO_ENGLISH
        val answer = normalise(if (arabicToEnglish) card.meaning else card.arabic)
        return quran.dao().randomCommonLemmas(40)
            .filter { it.id != card.lemmaId && normalise(it.meaning) != normalise(card.meaning) }
            .map { if (arabicToEnglish) it.meaning else it.text }
            .filter { normalise(it) != answer }
            .distinctBy(::normalise)
            .take(2)
    }

    companion object {
        /** Compares answers without vowel marks, brackets or case, so two options never mean the same thing. */
        fun normalise(text: String): String = text.lowercase()
            .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
            .replace(Regex("\\p{M}"), "")
            .replace(Regex("^(and|the|a|an)\\s+"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

        fun create(context: Context): QuizManager {
            val words = WordDatabase.getDatabase(context)
            return QuizManager(words, QuranDatabase.get(context), prepare = { words.ensureStarterWords(context) })
        }
    }
}
