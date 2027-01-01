package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import kotlin.random.Random

enum class QuestionType { ARABIC_TO_ENGLISH, ENGLISH_TO_ARABIC }

data class QuizQuestion(
    val card: ReviewCard,
    val options: List<String>,
    val correctAnswer: String,
    val type: QuestionType,
    /** True when this is one of today's new words, so answering starts learning it. */
    val introduces: Boolean
) {
    val arabicToEnglish get() = type == QuestionType.ARABIC_TO_ENGLISH
}

/** Writes multiple choice questions, half in each direction. */
class QuizManager(
    private val quran: QuranDatabase,
    private val study: StudyRepository,
    private val random: Random = Random.Default
) {
    /** Up to [count] questions about different words, leaving out the [exclude]d ones. */
    suspend fun questions(source: QuizSource, count: Int, exclude: Set<String> = emptySet()): List<QuizQuestion> {
        val all = pool(source)
        val pool = all.cards.filter { it.key !in exclude }.shuffled(random)
        // Early on there are few words to practise, so the next core words keep the rest company.
        val extra = if (pool.size >= count) emptyList() else study.allCoreCards()
            .filter { c -> c.key !in exclude && c.reps == 0 && all.cards.none { it.key == c.key } }
            .take(count * 2).shuffled(random)
        return (pool + extra).take(count).mapNotNull { question(it, it.key in all.new) }.shuffled(random)
    }

    private class Pool(val cards: List<ReviewCard>, val new: Set<String>)

    private suspend fun pool(source: QuizSource): Pool {
        val due = study.dueCards()
        val new = study.newCards(due.size)
        val newKeys = new.map { it.key }.toSet()
        if (source == QuizSource.CORE) return Pool(study.allCoreCards(), newKeys)
        val cards = (due.take(15) + new).toMutableList()
        // The weakest words keep coming round even when nothing is due.
        cards += study.weakest(20).filter { w -> cards.none { it.key == w.key } }
        return Pool(cards, newKeys)
    }

    private suspend fun question(card: ReviewCard, introduces: Boolean): QuizQuestion? {
        val type = if (random.nextBoolean()) QuestionType.ARABIC_TO_ENGLISH else QuestionType.ENGLISH_TO_ARABIC
        val wrong = Answers.different(
            card.meaning,
            quran.dao().coreLemmas().shuffled(random).filter {
                it.id != card.lemmaId && (card.root.isBlank() || it.root != card.root) &&
                    Answers.normalise(it.text) != Answers.normalise(card.arabic)
            }, 2
        ) { it.meaning }
        if (wrong.size < 2) return null
        val arabicToEnglish = type == QuestionType.ARABIC_TO_ENGLISH
        val answer = if (arabicToEnglish) card.meaning else card.arabic
        val options = (wrong.map { if (arabicToEnglish) it.meaning else it.text } + answer).shuffled(random)
        return QuizQuestion(card, options, answer, type, introduces)
    }

    companion object {
        fun create(context: Context) = QuizManager(QuranDatabase.get(context), StudyRepository.create(context))
    }
}
