package store.jaranation.quranwordmemorizer.learn

import androidx.compose.foundation.layout.size
import store.jaranation.quranwordmemorizer.data.local.ReviewCard

/** Decides when a word comes back: sooner when missed, later each time it is remembered. */
object Srs {
    private val INTERVALS = longArrayOf(1, 3, 7, 14, 30, 60, 120, 240)

    /** From this stage a word has survived at least a week's gap. */
    const val KNOWN_STAGE = 3

    fun answer(card: ReviewCard, knew: Boolean, today: Long, now: Long): ReviewCard {
        val isNew = card.reps == 0
        val base = card.copy(
            reps = card.reps + 1,
            lastReviewedAt = now,
            introducedDay = if (isNew) today else card.introducedDay
        )
        return when {
            // Missed: due again today until it is recalled.
            !knew -> base.copy(stage = card.stage / 2, dueDay = today, lapses = card.lapses + 1)
            // Already known on first sight: no need to see it tomorrow.
            isNew -> base.copy(stage = 2, dueDay = today + INTERVALS[1])
            // Extra practice before it is due keeps the schedule, so cramming can't fake mastery.
            card.dueDay > today -> base
            else -> {
                val stage = (card.stage + 1).coerceAtMost(INTERVALS.size)
                base.copy(stage = stage, dueDay = today + INTERVALS[stage - 1])
            }
        }
    }

    /** Shown for the first time with its meaning. It is asked about later the same day. */
    fun meet(card: ReviewCard, today: Long, now: Long): ReviewCard = if (card.met) card else
        card.copy(reps = 1, stage = 0, dueDay = today, introducedDay = today, lastReviewedAt = now)

    /** The user has seen this word but isn't sure of it, so it comes up often. */
    fun unsure(card: ReviewCard, today: Long, now: Long): ReviewCard = card.copy(
        reps = card.reps.coerceAtLeast(1), stage = card.stage.coerceAtMost(1), dueDay = today, lastReviewedAt = now
    )

    /** The user says this word is new to them: it is shown with its meaning before it is asked about again. */
    fun startAgain(card: ReviewCard): ReviewCard = card.copy(reps = 0, stage = 0, dueDay = 0)

    /** The user says they already know this word well. Its next check is spread out, so hundreds don't return on one day. */
    fun known(card: ReviewCard, today: Long, now: Long): ReviewCard = card.copy(
        reps = card.reps + 1, stage = maxOf(card.stage, KNOWN_STAGE + 1), dueDay = today + INTERVALS[KNOWN_STAGE] + Math.floorMod(card.key.hashCode(), 45),
        // Not one of today's new words, so it doesn't use up the daily limit.
        introducedDay = if (card.reps == 0) 0 else card.introducedDay, lastReviewedAt = now
    )

    /** The user got a missed word right later in the same session. */
    fun recovered(card: ReviewCard, today: Long, now: Long): ReviewCard =
        card.copy(dueDay = today + 1, lastReviewedAt = now)

    /** How many new words to introduce, easing off when reviews have piled up. */
    fun newWordAllowance(dailyLimit: Int, alreadyToday: Int, due: Int): Int {
        val eased = when {
            due >= 40 -> 0
            due >= 20 -> dailyLimit / 2
            else -> dailyLimit
        }
        return (eased - alreadyToday).coerceAtLeast(0)
    }
}

/** A run of cards where anything missed returns a few cards later until it is recalled. */
class RecallSession(cards: List<ReviewCard>) {
    enum class Outcome { FIRST_TRY, MISSED, RECOVERED, MISSED_AGAIN }

    private val queue = ArrayDeque(cards)
    private val missed = mutableSetOf<String>()

    val total = cards.size
    var firstTryCorrect = 0
        private set
    val current: ReviewCard? get() = queue.firstOrNull()
    val finished: Int get() = total - queue.size
    val missedCount: Int get() = missed.size

    /** The current card has just been shown with its meaning; it is asked about a few cards later. */
    fun met(card: ReviewCard) {
        queue.removeFirst()
        queue.add(minOf(RETURN_AFTER - 1, queue.size), card)
    }

    /** The user already knew a card that was about to be shown. */
    fun alreadyKnown() {
        queue.removeFirst()
        firstTryCorrect++
    }

    fun answer(knew: Boolean): Outcome {
        val card = queue.removeFirst()
        val before = card.key in missed
        if (knew) {
            if (!before) firstTryCorrect++
            return if (before) Outcome.RECOVERED else Outcome.FIRST_TRY
        }
        missed += card.key
        queue.add(minOf(RETURN_AFTER, queue.size), card)
        return if (before) Outcome.MISSED_AGAIN else Outcome.MISSED
    }

    companion object { const val RETURN_AFTER = 3 }
}
