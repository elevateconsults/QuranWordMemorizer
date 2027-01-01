package store.jaranation.quranwordmemorizer.reading

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.local.WordDatabase
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.notifications.QuizBroadcastReceiver
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager

/** When a passage is due to be read. */
object ReadingTimes {
    private fun Passage.isOn(day: LocalDateTime) = remind && days and (1 shl (day.dayOfWeek.value - 1)) != 0
    private fun Passage.timeOn(day: LocalDateTime) = day.toLocalDate().atTime(minute / 60, minute % 60)

    fun next(passage: Passage, now: LocalDateTime): LocalDateTime? = (0L..7L).map { now.plusDays(it) }
        .filter { passage.isOn(it) }.map { passage.timeOn(it) }.firstOrNull { it.isAfter(now) }

    /** The latest time it fell due after [last], up to [now]. One from long ago is no longer useful. */
    fun due(passage: Passage, last: LocalDateTime, now: LocalDateTime): LocalDateTime? =
        listOf(now, now.minusDays(1)).filter { passage.isOn(it) }.map { passage.timeOn(it) }
            .firstOrNull { it.isAfter(last) && !it.isAfter(now) && it.isAfter(now.minusHours(12)) }
}

/**
 * Reminders to read a surah at its own days and time. They use the phone's alarm clock service, because a nightly
 * reminder is no use hours late, and follow the pause switch.
 */
object ReadingReminders {
    private val zone get() = ZoneId.systemDefault()
    private fun time(millis: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
    private fun LocalDateTime.millis() = atZone(zone).toInstant().toEpochMilli()
    private suspend fun passages(context: Context) = WordDatabase.getDatabase(context).progressDao().passages().first()

    suspend fun anyOn(context: Context) = passages(context).any { it.remind && it.days != 0 }

    /** Shows what has fallen due since the last check, then waits for the next one. */
    suspend fun check(context: Context) {
        val preferences = QuizPreferences(context)
        val settings = preferences.quizSettings.first()
        if (!settings.paused) {
            val now = System.currentTimeMillis()
            val last = settings.lastReadingCheck
            if (last in 1..now) {
                val dao = QuranDatabase.get(context).dao()
                val notifications = QuizNotificationManager(context)
                passages(context).forEach { p ->
                    val due = ReadingTimes.due(p, time(last), time(now)) ?: return@forEach
                    notifications.showReading(p, dao.surah(p.surah), dao.pageOf(p.surah, p.from), due.millis())
                }
            }
            preferences.updateLastReadingCheck(now)
        }
        schedule(context)
    }

    /** After a passage changes: a time already past today isn't made up for. */
    suspend fun changed(context: Context) {
        val preferences = QuizPreferences(context)
        if (!preferences.quizSettings.first().paused) preferences.updateLastReadingCheck(System.currentTimeMillis())
        schedule(context)
    }

    /** Reminders on screen are hidden and come back when reminders are turned on again, if it is still the same evening. */
    suspend fun pause(context: Context) {
        val hidden = QuizNotificationManager(context).clearReading()
        val preferences = QuizPreferences(context)
        val last = preferences.quizSettings.first().lastReadingCheck
        preferences.updateLastReadingCheck(minOf(hidden.minOrNull()?.minus(1000) ?: Long.MAX_VALUE, if (last > 0) last else Long.MAX_VALUE, System.currentTimeMillis()))
        schedule(context)
    }

    private suspend fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, QuizBroadcastReceiver::class.java).setAction(QuizNotificationManager.ACTION_READING_DUE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarms.cancel(intent)
        if (QuizPreferences(context).quizSettings.first().paused) return
        val now = LocalDateTime.now()
        val next = passages(context).mapNotNull { ReadingTimes.next(it, now) }.minOrNull() ?: return
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.millis(), intent)
    }
}
