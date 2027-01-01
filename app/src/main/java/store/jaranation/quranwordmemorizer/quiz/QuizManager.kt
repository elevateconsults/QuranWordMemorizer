package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import androidx.compose.foundation.layout.size
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.Rotation
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.quiz.Answers.normalise

enum class QuestionType { ARABIC_TO_ENGLISH, ENGLISH_TO_ARABIC }

data class QuizQuestion(
    val card: ReviewCard,
    val options: List<String>,
    val correctAnswer: String,
    val type: QuestionType
) {
    /** One of today's new words: it is shown with its meaning, and asked about later. */
    val introduces get() = !card.met
    val arabicToEnglish get() = type == QuestionType.ARABIC_TO_ENGLISH
}

/** Writes multiple choice questions, half in each direction. */
class QuizManager(
    private val quran: QuranDatabase,
    private val study: StudyRepository,
    private val random: Random = Random.Default
) {
    /**
     * Up to [count] questions about different words, leaving out the [exclude]d ones. With [introduce], new words are
     * mixed in, to be shown with their meaning.
     */
    suspend fun questions(
        source: QuizSource, count: Int, exclude: Set<String> = emptySet(), introduce: Boolean = true
    ): List<QuizQuestion> {
        return pool(source).filter { it.key !in exclude && (introduce || it.met) }
            .let { Rotation.pick(it, count, random) }.mapNotNull { question(it) }
    }

    /** Every word that has been met, and today's new ones. Nothing else may be asked about. */
    private suspend fun pool(source: QuizSource): List<ReviewCard> {
        val new = study.newCards(study.dueCount())
        if (source == QuizSource.CORE) return study.allCoreCards().filter { it.met } + new.filter { it.isCore }
        return study.metCards() + new
    }

    private val ReviewCard.isCore get() = key.startsWith("lemma:") && (lemmaId ?: Int.MAX_VALUE) <= QuranDatabase.CORE_WORDS

    private suspend fun question(card: ReviewCard): QuizQuestion? {
        if (!card.met) return QuizQuestion(card, emptyList(), card.meaning, QuestionType.ARABIC_TO_ENGLISH)
        val arabicToEnglish = card.key.startsWith("part:") || random.nextBoolean()
        val wrong = Answers.different(card.meaning, others(card), 2) { it.second }
        if (wrong.size < 2) return null
        val answer = if (arabicToEnglish) card.meaning else card.arabic
        val options = (wrong.map { if (arabicToEnglish) it.second else it.first } + answer).shuffled(random)
        val type = if (arabicToEnglish) QuestionType.ARABIC_TO_ENGLISH else QuestionType.ENGLISH_TO_ARABIC
        return QuizQuestion(card, options, answer, type)
    }

    /** Arabic and meaning of words to offer beside the right one: for a word from a verse, its neighbours come first. */
    private suspend fun others(card: ReviewCard): List<Pair<String, String>> {
        val core = quran.dao().coreLemmas().shuffled(random).filter {
            it.id != card.lemmaId && (card.root.isBlank() || it.root != card.root) &&
                Answers.normalise(it.text) != Answers.normalise(card.arabic)
        }.map { it.text to it.meaning }
        val word = card.wordId?.let { quran.dao().word(it) } ?: return core
        val near = quran.dao().wordsInRange(word.surah, word.ayah - 4, word.ayah + 4).filter { it.lemmaId != word.lemmaId }
        return near.shuffled(random).map { it.text to it.meaning } + core
    }

    companion object {
        fun create(context: Context) = QuizManager(QuranDatabase.get(context), StudyRepository.create(context))
    }
}
