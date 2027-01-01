package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

enum class Reminder(val workName: String, val worker: Class<out CoroutineWorker>) {
    WORDS("quiz_reminder", QuizWorker::class.java),
    VERSES("verse_reminder", VerseWorker::class.java);

    fun isOn(s: QuizSettings) = !s.paused && if (this == WORDS) s.isNotificationEnabled else s.versesEnabled
    fun minutes(s: QuizSettings) = if (this == WORDS) s.notificationFrequency else s.verseFrequency
}

/**
 * Keeps exactly one reminder of each kind queued. Each worker queues the next one itself, and WorkManager
 * stores it, so reminders carry on after the app is closed or the phone restarts.
 */
object QuizScheduler {
    private const val OLD_WORK_NAME = "quiz_notification_work"

    /** On app start: starts reminders if none are queued, without resetting the wait. */
    suspend fun ensureScheduled(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(OLD_WORK_NAME)
        val preferences = QuizPreferences(context)
        if (preferences.quizSettings.first().lastReminderAt == 0L) preferences.updateLastReminder(System.currentTimeMillis())
        Reminder.entries.forEach { enqueue(context, it, ExistingWorkPolicy.KEEP) }
    }

    /** After a settings change: starts the wait again with the new settings. */
    suspend fun reschedule(context: Context) {
        QuizPreferences(context).updateLastReminder(System.currentTimeMillis())
        Reminder.entries.forEach { enqueue(context, it, ExistingWorkPolicy.REPLACE) }
    }

    /** From a running reminder: queues the one after it. */
    suspend fun scheduleNext(context: Context, reminder: Reminder) =
        enqueue(context, reminder, ExistingWorkPolicy.APPEND_OR_REPLACE)

    private suspend fun enqueue(context: Context, reminder: Reminder, policy: ExistingWorkPolicy) {
        val settings = QuizPreferences(context).quizSettings.first()
        val work = WorkManager.getInstance(context)
        if (!reminder.isOn(settings)) {
            work.cancelUniqueWork(reminder.workName)
            return
        }
        val delay = ActiveHours(settings.startTime, settings.endTime)
            .delayUntilNext(LocalDateTime.now(), reminder.minutes(settings).coerceAtLeast(1).toLong())
        work.enqueueUniqueWork(
            reminder.workName, policy,
            OneTimeWorkRequest.Builder(reminder.worker).setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS).build()
        )
    }
}
