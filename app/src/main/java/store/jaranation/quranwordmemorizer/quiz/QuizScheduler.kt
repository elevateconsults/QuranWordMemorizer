package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Keeps exactly one reminder queued. Each [QuizWorker] run queues the next one itself, and WorkManager
 * stores it, so reminders carry on after the app is closed or the phone restarts.
 */
object QuizScheduler {
    private const val WORK_NAME = "quiz_reminder"
    private const val OLD_WORK_NAME = "quiz_notification_work"

    /** On app start: starts reminders if none are queued, without resetting the wait. */
    suspend fun ensureScheduled(context: Context) {
        WorkManager.getInstance(context).cancelAllWorkByTag(OLD_WORK_NAME)
        enqueue(context, settings(context), ExistingWorkPolicy.KEEP)
    }

    /** After a settings change: starts the wait again with the new settings. */
    suspend fun reschedule(context: Context) =
        enqueue(context, settings(context), ExistingWorkPolicy.REPLACE)

    /** From a running reminder: queues the one after it. */
    suspend fun scheduleNext(context: Context) =
        enqueue(context, settings(context), ExistingWorkPolicy.APPEND_OR_REPLACE)

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private suspend fun settings(context: Context) = QuizPreferences(context).quizSettings.first()

    private fun enqueue(context: Context, settings: QuizSettings, policy: ExistingWorkPolicy) {
        if (!settings.isNotificationEnabled) {
            cancel(context)
            return
        }
        val delay = ActiveHours(settings.startTime, settings.endTime)
            .delayUntilNext(LocalDateTime.now(), settings.notificationFrequency.coerceAtLeast(1).toLong())
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            policy,
            OneTimeWorkRequestBuilder<QuizWorker>()
                .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                .build()
        )
    }
}
