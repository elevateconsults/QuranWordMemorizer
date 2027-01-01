package store.jaranation.quranwordmemorizer.notifications

import android.content.Context
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.quiz.QuizManager
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.reading.ReadingReminders

/** Pauses every reminder and turns them back on, from the notification panel or the app. */
object ReminderSwitch {
    /** Quran words leave the screen at once; nothing pops up until [resume]. */
    suspend fun pause(context: Context) {
        val notifications = QuizNotificationManager(context)
        val preferences = QuizPreferences(context)
        preferences.updatePaused(true, notifications.waitingKeys().size)
        notifications.clearAllQuestions()
        ReadingReminders.pause(context)
        QuizScheduler.reschedule(context)
        refresh(context)
    }

    /** Brings back as many questions as were waiting, quietly. */
    suspend fun resume(context: Context) {
        val notifications = QuizNotificationManager(context)
        val preferences = QuizPreferences(context)
        val before = preferences.quizSettings.first()
        preferences.updatePaused(false)
        QuizScheduler.reschedule(context)
        ReadingReminders.check(context)
        if (before.hiddenQuestions > 0 && before.isNotificationEnabled) {
            notifications.showQuizzes(
                QuizManager.create(context).questions(before.quizSource, before.hiddenQuestions), silent = true
            )
        }
        refresh(context)
    }

    suspend fun refresh(context: Context) =
        QuizNotificationManager(context).showSwitch(QuizPreferences(context).quizSettings.first(), ReadingReminders.anyOn(context))
}
