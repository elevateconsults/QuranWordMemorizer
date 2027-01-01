package store.jaranation.quranwordmemorizer.quiz

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.preferences.AppPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.notifications.ReminderSwitch

abstract class ReminderWorker(context: Context, params: WorkerParameters, private val reminder: Reminder) :
    CoroutineWorker(context, params) {

    protected val preferences = QuizPreferences(context)

    abstract suspend fun show(settings: QuizSettings, now: LocalDateTime)

    final override suspend fun doWork(): Result {
        try {
            val settings = preferences.quizSettings.first()
            val now = LocalDateTime.now()
            // The phone may have held this reminder back until after the active hours ended.
            if (reminder.isOn(settings) && ActiveHours(settings.startTime, settings.endTime).contains(now)) {
                show(settings, now)
            }
            ReminderSwitch.refresh(applicationContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // One failed question must not end the chain of reminders.
            Log.e("ReminderWorker", "Could not show a reminder", e)
        }
        QuizScheduler.scheduleNext(applicationContext, reminder)
        return Result.success()
    }
}

class QuizWorker(context: Context, params: WorkerParameters) : ReminderWorker(context, params, Reminder.WORDS) {
    /**
     * A sleeping phone holds reminders back. When this runs late it asks every question that fell due meanwhile,
     * so an hour away at one every 10 minutes still leaves 6 waiting.
     */
    override suspend fun show(settings: QuizSettings, now: LocalDateTime) {
        val last = LocalDateTime.ofInstant(Instant.ofEpochMilli(settings.lastReminderAt), ZoneId.systemDefault())
        val count = ActiveHours(settings.startTime, settings.endTime)
            .dueBetween(last, now, settings.notificationFrequency.toLong(), QuizNotificationManager.MAX_WAITING)
            .coerceAtLeast(1)
        val notifications = QuizNotificationManager(applicationContext)
        val questions = QuizManager.create(applicationContext)
            .questions(settings.quizSource, count, notifications.waitingKeys())
        // Paused while this was being prepared?
        if (!Reminder.WORDS.isOn(preferences.quizSettings.first())) return
        notifications.showQuizzes(questions)
        preferences.updateLastReminder(System.currentTimeMillis())
    }
}

class VerseWorker(context: Context, params: WorkerParameters) : ReminderWorker(context, params, Reminder.VERSES) {
    override suspend fun show(settings: QuizSettings, now: LocalDateTime) {
        // Don't interrupt one the user is halfway through.
        if (!QuizNotificationManager(applicationContext).verseInProgress()) showNext(applicationContext)
    }

    companion object {
        /** Shows the verses after the ones last practised. They move on only once they have been answered. */
        suspend fun showNext(context: Context) {
            val settings = QuizPreferences(context).quizSettings.first()
            val goal = AppPreferences(context).settings.first()
            val range = VerseLesson.nextRange(goal.chapterFrom, goal.chapterTo, settings.versesAtOnce, settings.nextVerse)
            val lesson = VerseLesson.load(QuranDatabase.get(context).dao(), StudyRepository.create(context).knowledge(), goal.chapterSurah, range.first, range.last)
            if (!QuizPreferences(context).quizSettings.first().paused) QuizNotificationManager(context).showVerse(lesson, 0, 0, 0)
        }
    }
}
