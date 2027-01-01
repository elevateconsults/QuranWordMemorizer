package store.jaranation.quranwordmemorizer.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.StudyRepository
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.reading.ReadingReminders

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
                toast(app, if (correct) "Correct" else if (intent.unsure) result else "Not quite: $result")
                work { StudyRepository.create(app).recordAnswer(key, correct) }
            }
            QuizNotificationManager.ACTION_MET -> {
                val key = intent.getStringExtra(QuizNotificationManager.EXTRA_KEY) ?: return
                QuizNotificationManager(app).clearQuestion(key)
                work {
                    val study = StudyRepository.create(app)
                    val card = study.cardOf(key, intent.getIntExtra(QuizNotificationManager.EXTRA_WORD, 0))
                    if (card != null) if (intent.knew) study.known(card) else study.meet(card)
                }
            }
            QuizNotificationManager.ACTION_READING_DUE, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> work {
                ReadingReminders.check(app)
            }
            QuizNotificationManager.ACTION_VERSE_ANSWER -> work { nextVerseWord(app, intent, correct) }
            QuizNotificationManager.ACTION_PAUSE -> work { ReminderSwitch.pause(app) }
            QuizNotificationManager.ACTION_RESUME -> work { ReminderSwitch.resume(app) }
            QuizNotificationManager.ACTION_SWITCH_REMOVED -> work { ReminderSwitch.refresh(app) }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> work {
                QuizScheduler.ensureScheduled(app)
                ReadingReminders.check(app)
                ReminderSwitch.refresh(app)
            }
        }
    }

    private suspend fun nextVerseWord(context: Context, intent: Intent, correct: Boolean) {
        val lesson = VerseLesson.load(
            QuranDatabase.get(context).dao(), StudyRepository.create(context).knowledge(),
            intent.getIntExtra(QuizNotificationManager.EXTRA_SURAH, 1),
            intent.getIntExtra(QuizNotificationManager.EXTRA_FROM, 1),
            intent.getIntExtra(QuizNotificationManager.EXTRA_TO, 1)
        )
        val index = intent.getIntExtra(QuizNotificationManager.EXTRA_INDEX, 0)
        val step = lesson.steps.getOrNull(index) ?: return
        // A word shown for the first time isn't scored.
        val asked = intent.getIntExtra(QuizNotificationManager.EXTRA_ASKED, 0) + if (intent.met) 0 else 1
        val score = intent.getIntExtra(QuizNotificationManager.EXTRA_SCORE, 0) + if (correct) 1 else 0
        val study = StudyRepository.create(context)
        if (intent.met) study.meet(step.word) else study.recordAnswer(study.askable(step.word).key, correct)
        val notifications = QuizNotificationManager(context)
        if (index < lesson.steps.lastIndex) {
            val said = when {
                intent.met -> null
                correct -> "Correct"
                intent.unsure -> step.answer
                else -> "Not quite: ${step.answer}"
            }
            notifications.showVerse(lesson, index + 1, score, asked, said?.let { "$it (${index + 2} of ${lesson.steps.size})" })
        } else {
            notifications.clearVerse()
            QuizPreferences(context).updateNextVerse(lesson.to + 1)
            val last = if (correct || intent.met) "" else "${step.word.text} = ${step.answer}\n"
            toast(context, last + if (asked == 0) "${lesson.title}: you met its words" else "${lesson.title}: $score of $asked correct")
        }
    }

    private val Intent.met get() = getBooleanExtra(QuizNotificationManager.EXTRA_MET, false)
    private val Intent.knew get() = getBooleanExtra(QuizNotificationManager.EXTRA_KNEW, false)
    private val Intent.unsure get() = getBooleanExtra(QuizNotificationManager.EXTRA_UNSURE, false)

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
