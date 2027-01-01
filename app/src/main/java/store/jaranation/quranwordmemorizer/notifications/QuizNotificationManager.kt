package store.jaranation.quranwordmemorizer.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import store.jaranation.quranwordmemorizer.MainActivity
import store.jaranation.quranwordmemorizer.R
import store.jaranation.quranwordmemorizer.quiz.QuestionType
import store.jaranation.quranwordmemorizer.quiz.QuizQuestion

class QuizNotificationManager(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Word reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Quick word quizzes through the day"
                }
            )
            manager.deleteNotificationChannel("quiz_channel") // replaced: it overrode Do Not Disturb
        }
    }

    /** A new question replaces an unanswered one, so reminders never pile up. */
    fun showQuiz(question: QuizQuestion) {
        val arabicToEnglish = question.type == QuestionType.ARABIC_TO_ENGLISH
        val title = if (arabicToEnglish) question.card.arabic else question.card.meaning
        val prompt = if (arabicToEnglish) "What does this word mean?" else "Which is the Arabic word?"
        val detail = listOf(prompt, question.card.reference).filter { it.isNotBlank() }.joinToString("\n")
        val builder = base(title, prompt)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
        question.options.forEachIndexed { index, option ->
            val intent = Intent(context, QuizBroadcastReceiver::class.java)
                .setAction(ACTION_ANSWER)
                .putExtra(EXTRA_KEY, question.card.key)
                .putExtra(EXTRA_CORRECT, option == question.correctAnswer)
                .putExtra(EXTRA_ARABIC, question.card.arabic)
                .putExtra(EXTRA_MEANING, question.card.meaning)
            builder.addAction(
                0, option,
                PendingIntent.getBroadcast(
                    context, index, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        show(builder)
    }

    fun showFeedback(correct: Boolean, arabic: String, meaning: String) = show(
        base(if (correct) "Correct" else "Not quite", "$arabic  means  $meaning")
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(if (correct) 6_000 else 15_000)
    )

    private fun base(title: String, text: String) = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setContentIntent(
            PendingIntent.getActivity(
                context, 100, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
        )

    private fun show(builder: NotificationCompat.Builder) {
        if (canNotify(context)) {
            @Suppress("MissingPermission")
            manager.notify(NOTIFICATION_ID, builder.build())
        }
    }

    companion object {
        const val CHANNEL = "word_reminders"
        const val NOTIFICATION_ID = 1001
        const val ACTION_ANSWER = "store.jaranation.quranwordmemorizer.ANSWER"
        const val EXTRA_KEY = "card_key"
        const val EXTRA_CORRECT = "correct"
        const val EXTRA_ARABIC = "arabic"
        const val EXTRA_MEANING = "meaning"

        fun canNotify(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)
    }
}
