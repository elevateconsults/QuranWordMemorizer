package store.jaranation.quranwordmemorizer.quiz

import java.time.Duration
import java.time.LocalDateTime

/** The daily window for reminders. An end before the start runs past midnight; equal hours mean all day. */
data class ActiveHours(val start: Int, val end: Int) {
    fun contains(time: LocalDateTime): Boolean = when {
        start == end -> true
        start < end -> time.hour in start until end
        else -> time.hour >= start || time.hour < end
    }

    /** How long to wait so the next reminder is at least [intervalMinutes] away and inside the window. */
    fun delayUntilNext(now: LocalDateTime, intervalMinutes: Long): Duration {
        val next = now.plusMinutes(intervalMinutes)
        if (contains(next)) return Duration.between(now, next)
        var opening = next.toLocalDate().atTime(start % 24, 0)
        if (!opening.isAfter(next)) opening = opening.plusDays(1)
        return Duration.between(now, opening)
    }

    /** How many reminders fell due after [last], up to [now], inside the window. At most [limit]. */
    fun dueBetween(last: LocalDateTime, now: LocalDateTime, intervalMinutes: Long, limit: Int): Int {
        var time = now
        var count = 0
        // Counts back from now, so a long gap doesn't need walking through from its start.
        while (count < limit && !time.minusMinutes(intervalMinutes).isBefore(last.minusSeconds(30)) &&
            time.isAfter(now.minusDays(1))
        ) {
            if (contains(time)) count++
            time = time.minusMinutes(intervalMinutes)
        }
        return count
    }
}
