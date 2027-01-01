package store.jaranation.quranwordmemorizer.reading

import store.jaranation.quranwordmemorizer.data.local.ReadingDay

enum class GoalType { MINUTES, PAGES, FINISH }

/** Today's target and how much of it is done, in the goal's own unit. */
data class GoalStatus(val type: GoalType, val done: Int, val target: Int) {
    val met: Boolean get() = done >= target
    val fraction: Float get() = if (target == 0) 1f else (done.toFloat() / target).coerceIn(0f, 1f)
}

object ReadingPlan {
    private val MINUTE_STEPS = listOf(5, 10, 15, 20, 30, 45, 60)

    /** Pages to read today to finish on time, sharing what is left over the days that remain, today included. */
    fun pagesForToday(totalPages: Int, readBeforeToday: Int, today: Long, finishDay: Long): Int {
        val left = (totalPages - readBeforeToday).coerceAtLeast(0)
        val days = (finishDay - today + 1).coerceAtLeast(1)
        return ((left + days - 1) / days).toInt()
    }

    /** Consecutive days with the goal met. Today only adds to it, so an unfinished day doesn't show a broken streak. */
    fun streak(days: List<ReadingDay>, today: Long): Int {
        val met = days.filter { it.goalMet }.map { it.day }.toSet()
        var day = if (today in met) today else today - 1
        var count = 0
        while (day in met) { count++; day-- }
        return count
    }

    /** The next minute goal, once the current one has been held for a week and met on 5 of the last 7 days. */
    fun nextStep(minutes: Int, levelSince: Long, days: List<ReadingDay>, today: Long): Int? {
        if (today - levelSince < 6) return null
        if (days.count { it.goalMet && it.day in (today - 6)..today } < 5) return null
        return MINUTE_STEPS.firstOrNull { it > minutes }
    }
}

/**
 * Turns "the reader is open on this page" into reading time and pages read.
 * Call [tick] once a second while the reader is in the foreground.
 */
class ReadingTracker(
    private val pageSeconds: Int = 20,
    private val idleSeconds: Int = 300
) {
    private var page = 0
    private var onPage = 0
    private var sinceTouch = 0
    private var counted = false

    fun show(newPage: Int) {
        if (newPage == page) return
        page = newPage
        onPage = 0
        counted = false
        sinceTouch = 0
    }

    fun touch() { sinceTouch = 0 }

    data class Tick(val counts: Boolean, val finishedPage: Int?)

    fun tick(): Tick {
        if (page == 0 || sinceTouch >= idleSeconds) return Tick(false, null)
        sinceTouch++
        onPage++
        val finished = if (!counted && onPage >= pageSeconds) page else null
        if (finished != null) counted = true
        return Tick(true, finished)
    }
}
