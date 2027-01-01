package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import java.time.LocalDateTime

class QuizWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            val settings = QuizPreferences(applicationContext).quizSettings.first()
            // The phone may have held this reminder back until after the active hours ended.
            if (settings.isNotificationEnabled &&
                ActiveHours(settings.startTime, settings.endTime).contains(LocalDateTime.now())
            ) {
                QuizManager.create(applicationContext).generateQuestion(settings)?.let {
                    QuizNotificationManager(applicationContext).showQuiz(it)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // One failed question must not end the chain of reminders.
            Log.e("QuizWorker", "Could not show a quiz", e)
        }
        QuizScheduler.scheduleNext(applicationContext)
        return Result.success()
    }
}
