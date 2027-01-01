package store.jaranation.quranwordmemorizer.learn

import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import kotlin.random.Random

/**
 * Chooses which words to ask about. Words still being learned come often. Familiar ones, however many there are, take
 * turns in the rest, those not seen for longest first.
 */
object Rotation {
    /** [cards] may hold any number of words. Returns up to [count] different ones in a random order. */
    fun pick(cards: List<ReviewCard>, count: Int, random: Random): List<ReviewCard> {
        val (learning, familiar) = cards.partition { it.stage < Srs.KNOWN_STAGE }
        val fresh = learning.shuffled(random).toMutableList()
        // A random choice from the fifth that has waited longest, so the order can't be guessed.
        val waiting = familiar.sortedBy { it.lastReviewedAt }.toMutableList()
        // Half of the questions, or less when only a few words are being learned, so those few aren't worn out.
        val share = (fresh.size / 10.0).coerceAtMost(0.5)
        return buildList {
            while (size < count && (fresh.isNotEmpty() || waiting.isNotEmpty())) {
                val takeFresh = waiting.isEmpty() || (fresh.isNotEmpty() && random.nextDouble() < share)
                add(if (takeFresh) fresh.removeAt(0) else waiting.removeAt(random.nextInt((waiting.size + 4) / 5)))
            }
        }
    }
}
