package store.jaranation.quranwordmemorizer.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.learn.StudyRepository

/** Handles an answer tapped on a reminder: shows the result and updates that word's schedule. */
class QuizBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != QuizNotificationManager.ACTION_ANSWER) return
        val key = intent.getStringExtra(QuizNotificationManager.EXTRA_KEY) ?: return
        val correct = intent.getBooleanExtra(QuizNotificationManager.EXTRA_CORRECT, false)
        QuizNotificationManager(context).showFeedback(
            correct,
            intent.getStringExtra(QuizNotificationManager.EXTRA_ARABIC).orEmpty(),
            intent.getStringExtra(QuizNotificationManager.EXTRA_MEANING).orEmpty()
        )
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                StudyRepository.create(context.applicationContext).recordNotificationAnswer(key, correct)
            } finally {
                pending.finish()
            }
        }
    }
}
