package store.jaranation.quranwordmemorizer.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler

/** Handles every tap on a notification, and starts reminders again after a restart or an update. */
class QuizBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val correct = intent.getBooleanExtra(QuizNotificationManager.EXTRA_CORRECT, false)
        when (intent.action) {
            QuizNotificationManager.ACTION_ANSWER -> {
                val key = intent.getStringExtra(QuizNotificationManager.EXTRA_KEY) ?: return
                // Gone the moment it is answered; a brief message says whether it was right.
                QuizNotificationManager(app).clearQuestion(key)
                val result = intent.getStringExtra(QuizNotificationManager.EXTRA_RESULT).orEmpty()
                toast(app, if (correct) "Correct" else "Not quite: $result")
                work {
                    StudyRepository.create(app).recordNotificationAnswer(
                        key, correct, intent.getBooleanExtra(QuizNotificationManager.EXTRA_INTRODUCES, false)
                    )
                }
            }
            QuizNotificationManager.ACTION_VERSE_ANSWER -> work { nextVerseWord(app, intent, correct) }
            QuizNotificationManager.ACTION_PAUSE -> work { ReminderSwitch.pause(app) }
            QuizNotificationManager.ACTION_RESUME -> work { ReminderSwitch.resume(app) }
            QuizNotificationManager.ACTION_SWITCH_REMOVED -> work { ReminderSwitch.refresh(app) }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> work {
                QuizScheduler.ensureScheduled(app)
                ReminderSwitch.refresh(app)
            }
        }
    }

    private suspend fun nextVerseWord(context: Context, intent: Intent, correct: Boolean) {
        val lesson = VerseLesson.load(
            QuranDatabase.get(context).dao(),
            intent.getIntExtra(QuizNotificationManager.EXTRA_SURAH, 1),
            intent.getIntExtra(QuizNotificationManager.EXTRA_FROM, 1),
            intent.getIntExtra(QuizNotificationManager.EXTRA_TO, 1)
        )
        val index = intent.getIntExtra(QuizNotificationManager.EXTRA_INDEX, 0)
        val score = intent.getIntExtra(QuizNotificationManager.EXTRA_SCORE, 0) + if (correct) 1 else 0
        val step = lesson.steps.getOrNull(index) ?: return
        val notifications = QuizNotificationManager(context)
        if (index < lesson.steps.lastIndex) {
            val said = if (correct) "Correct" else "Not quite: ${step.answer}"
            notifications.showVerse(lesson, index + 1, score, "$said (${index + 2} of ${lesson.steps.size})")
        } else {
            notifications.clearVerse()
            QuizPreferences(context).updateNextVerse(lesson.to + 1)
            toast(context, (if (correct) "" else "Not quite: ${step.answer}\n") + "${lesson.title}: $score of ${lesson.steps.size} correct")
        }
        StudyRepository.create(context).recordNotificationAnswer(StudyRepository.lemmaKey(step.word.lemmaId), correct)
    }

    private fun toast(context: Context, text: String) =
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }

    private fun work(block: suspend () -> Unit) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                block()
            } finally {
                pending.finish()
            }
        }
    }
}
