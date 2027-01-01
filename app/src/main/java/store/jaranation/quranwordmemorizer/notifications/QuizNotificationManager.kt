package store.jaranation.quranwordmemorizer.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.foundation.layout.size
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.MainActivity
import store.jaranation.quranwordmemorizer.R
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.learn.VerseLesson
import store.jaranation.quranwordmemorizer.quiz.QuizQuestion

class QuizNotificationManager(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val system = context.getSystemService(NotificationManager::class.java)
    private val arabic = ArabicImage(context)

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Word reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Quick word quizzes through the day"
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(VERSE_CHANNEL, "Verse practice", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "A few verses, word by word"
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(SWITCH_CHANNEL, "On and off switch", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Stays in the notification panel so you can pause reminders"
                    setShowBadge(false)
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(READING_CHANNEL, "Surah reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminders to read your surahs"
                }
            )
            manager.deleteNotificationChannel("quiz_channel") // replaced: it overrode Do Not Disturb
        }
    }

    private fun waiting() = system.activeNotifications.filter { it.id == QUIZ_ID }.sortedBy { it.postTime }

    /** The words being asked right now. Each has its own notification until it is answered. */
    fun waitingKeys(): Set<String> = waiting().mapNotNull { it.tag }.toSet()

    /** Adds questions to those already waiting. Only the last one makes a sound. */
    fun showQuizzes(questions: List<QuizQuestion>, silent: Boolean = false) {
        if (!canNotify(context)) return
        // When too many are waiting, the oldest make room.
        waiting().dropLast((MAX_WAITING - questions.size).coerceAtLeast(0)).forEach { manager.cancel(it.tag, QUIZ_ID) }
        questions.forEachIndexed { i, q -> showQuiz(q, silent || i < questions.lastIndex) }
    }

    private fun showQuiz(question: QuizQuestion, silent: Boolean) {
        val card = question.card
        val prompt = if (question.introduces) "New word" else if (question.arabicToEnglish) "What does this mean?" else "Which is the Arabic word?"
        val title = if (question.arabicToEnglish) card.arabic else card.meaning

        val small = RemoteViews(context.packageName, R.layout.notification_small)
        val big = RemoteViews(context.packageName, R.layout.notification_question)
        for (views in listOf(small, big)) {
            if (question.arabicToEnglish) {
                views.setImageViewBitmap(R.id.question_arabic, arabic.word(card.arabic, if (views === big) 42f else 28f))
                views.setContentDescription(R.id.question_arabic, card.arabic)
                views.setViewVisibility(R.id.question_text, View.GONE)
            } else {
                views.setTextViewText(R.id.question_text, card.meaning)
                views.setViewVisibility(R.id.question_arabic, View.GONE)
            }
        }
        small.setTextViewText(R.id.prompt, if (question.introduces) "New: ${card.meaning}" else prompt)

        if (question.introduces) {
            fun met(knew: Boolean) = broadcast(
                Intent(context, QuizBroadcastReceiver::class.java).setAction(ACTION_MET)
                    .setData(Uri.fromParts("met", card.key, "$knew")).putExtra(EXTRA_KEY, card.key).putExtra(EXTRA_KNEW, knew)
                    .putExtra(EXTRA_WORD, card.wordId ?: 0)
            )
            big.showMeaning(card.meaning)
            big.setViewVisibility(R.id.arabic_options, View.GONE)
            big.setTextViewText(R.id.meet_known, "I know this")
            big.setOnClickPendingIntent(R.id.meet_known, met(true))
            big.setOnClickPendingIntent(R.id.meet_ok, met(false))
        } else big.setViewVisibility(if (question.arabicToEnglish) R.id.arabic_options else R.id.english_options, View.GONE)
        fun answer(choice: String, correct: Boolean) = Intent(context, QuizBroadcastReceiver::class.java)
            .setAction(ACTION_ANSWER)
            .setData(Uri.fromParts("answer", card.key, choice))
            .putExtra(EXTRA_KEY, card.key)
            .putExtra(EXTRA_CORRECT, correct)
            .putExtra(EXTRA_UNSURE, choice == UNSURE)
            .putExtra(EXTRA_RESULT, "${card.arabic} = ${card.meaning}")
        for (view in listOf(R.id.option_unsure, R.id.arabic_option_unsure)) {
            big.setTextViewText(view, DONT_KNOW)
            big.setOnClickPendingIntent(view, broadcast(answer(UNSURE, false)))
        }
        question.options.forEachIndexed { i, option ->
            val intent = answer("$i", option == question.correctAnswer)
            val view = if (question.arabicToEnglish) ENGLISH_OPTIONS[i] else ARABIC_OPTIONS[i]
            if (question.arabicToEnglish) {
                big.setTextViewText(view, option)
            } else {
                big.setImageViewBitmap(view, arabic.word(option, 32f))
                big.setContentDescription(view, option)
            }
            big.setOnClickPendingIntent(view, broadcast(intent))
        }
        post(card.key, QUIZ_ID, base(CHANNEL, title, prompt).quiz(small, big).setSubText(prompt).setGroup("words").setSilent(silent))
    }

    private fun RemoteViews.showMeaning(meaning: String) {
        setViewVisibility(R.id.english_options, View.GONE)
        setViewVisibility(R.id.meet, View.VISIBLE)
        setTextViewText(R.id.meet_meaning, meaning)
        setTextViewText(R.id.meet_ok, "Got it")
    }

    /** One word of a verse lesson: a question, or the meaning of a word not met yet. Answering moves straight on to the next word. */
    fun showVerse(lesson: VerseLesson, index: Int, correct: Int, asked: Int, previous: String? = null) {
        if (!canNotify(context)) return
        val step = lesson.steps[index]
        val (others, current) = arabic.verse(lesson.steps.map { it.word.text }, index, 30f, 300)
        val small = RemoteViews(context.packageName, R.layout.notification_small)
        small.setImageViewBitmap(R.id.question_arabic, arabic.word(step.word.text, 28f))
        small.setContentDescription(R.id.question_arabic, step.word.text)
        small.setViewVisibility(R.id.question_text, View.GONE)
        small.setTextViewText(R.id.prompt, "${lesson.title}, word ${index + 1} of ${lesson.steps.size}")

        val big = RemoteViews(context.packageName, R.layout.notification_verse)
        big.setImageViewBitmap(R.id.verse_others, others)
        big.setImageViewBitmap(R.id.verse_current, current)
        big.setContentDescription(R.id.verse_current, step.word.text)
        fun answer(choice: String, right: Boolean) = broadcast(
            Intent(context, QuizBroadcastReceiver::class.java)
                .setAction(ACTION_VERSE_ANSWER)
                .setData(Uri.fromParts("verse", "${step.word.id}", choice))
                .putExtra(EXTRA_SURAH, lesson.surah.id).putExtra(EXTRA_FROM, lesson.from).putExtra(EXTRA_TO, lesson.to)
                .putExtra(EXTRA_INDEX, index).putExtra(EXTRA_SCORE, correct).putExtra(EXTRA_ASKED, asked)
                .putExtra(EXTRA_CORRECT, right).putExtra(EXTRA_MET, choice == MET).putExtra(EXTRA_UNSURE, choice == UNSURE)
        )
        if (step.met) {
            step.options.forEachIndexed { i, option ->
                big.setTextViewText(ENGLISH_OPTIONS[i], option)
                big.setOnClickPendingIntent(ENGLISH_OPTIONS[i], answer("$i", option == step.answer))
            }
            big.setTextViewText(R.id.option_unsure, DONT_KNOW)
            big.setOnClickPendingIntent(R.id.option_unsure, answer(UNSURE, false))
        } else {
            big.showMeaning(step.answer)
            big.setViewVisibility(R.id.meet_known, View.GONE)
            big.setOnClickPendingIntent(R.id.meet_ok, answer(MET, false))
        }
        // After an answer the line at the top says what the last word meant.
        val builder = base(VERSE_CHANNEL, step.word.text, lesson.title).quiz(small, big)
            .setSubText(previous ?: "${lesson.title}, ${index + 1} of ${lesson.steps.size}")
            .setOnlyAlertOnce(index > 0)
            .setGroup("verses")
        builder.extras.putInt(EXTRA_INDEX, index)
        post(null, VERSE_ID, builder)
    }

    fun verseInProgress(): Boolean =
        system.activeNotifications.any { it.id == VERSE_ID && it.notification.extras.getInt(EXTRA_INDEX) > 0 }

    /** Time to read a passage. Tapping it opens the page. */
    fun showReading(passage: Passage, surah: Surah, page: Int, dueAt: Long) {
        val verses = if (passage.from == 1 && passage.to == surah.ayahCount) "All ${surah.ayahCount} verses"
            else "Verses ${passage.from} to ${passage.to}"
        fun open(code: Int, intent: Intent) = PendingIntent.getActivity(
            context, code, intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val read = Intent(context, MainActivity::class.java).setData(Uri.fromParts("read", "${passage.id}", null))
            .putExtra(MainActivity.EXTRA_PAGE, page)
        post("${passage.id}", READING_ID, base(READING_CHANNEL, "Time to read ${surah.name}", "$verses. Tap to open.")
            .setContentIntent(open(200, read)).setAutoCancel(true).setGroup("reading")
            .setWhen(dueAt).setShowWhen(true))
    }

    /** Hides surah reminders and returns when each fell due. */
    fun clearReading(): List<Long> = system.activeNotifications.filter { it.id == READING_ID }
        .onEach { manager.cancel(it.tag, READING_ID) }.map { it.notification.`when` }

    /** The line that stays in the notification panel with one button: pause, or turn back on. */
    fun showSwitch(settings: QuizSettings, readingOn: Boolean) {
        if (!settings.anyReminders && !readingOn) {
            manager.cancel(SWITCH_ID)
            return
        }
        if (!canNotify(context)) return
        val title = if (settings.paused) "Reminders are paused" else "Reminders are on"
        val detail = if (settings.paused) "Nothing will pop up" else listOfNotNull(
            "Words every ${settings.notificationFrequency} min".takeIf { settings.isNotificationEnabled },
            "verses every ${settings.verseFrequency} min".takeIf { settings.versesEnabled }
        ).joinToString(", ").ifEmpty { "Your surahs, at their own times" }.replaceFirstChar { it.uppercase() }
        val views = RemoteViews(context.packageName, R.layout.notification_switch)
        views.setTextViewText(R.id.switch_title, title)
        views.setTextViewText(R.id.switch_detail, detail)
        views.setTextViewText(R.id.switch_button, if (settings.paused) "Turn on" else "Pause")
        views.setOnClickPendingIntent(R.id.switch_button, control(if (settings.paused) ACTION_RESUME else ACTION_PAUSE))
        post(null, SWITCH_ID, NotificationCompat.Builder(context, SWITCH_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(title).setContentText(detail)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views).setCustomBigContentView(views)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true).setGroup("switch")
            .setContentIntent(openApp())
            .setDeleteIntent(control(ACTION_SWITCH_REMOVED))) // newer Androids let it be swiped away
    }

    fun clearQuestion(key: String) = manager.cancel(key, QUIZ_ID)
    fun clearVerse() = manager.cancel(VERSE_ID)
    fun clearAllQuestions() {
        waiting().forEach { manager.cancel(it.tag, QUIZ_ID) }
        clearVerse()
    }

    private fun control(action: String) = broadcast(Intent(context, QuizBroadcastReceiver::class.java).setAction(action))

    private fun broadcast(intent: Intent) = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun openApp() =
        PendingIntent.getActivity(context, 100, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    private fun base(channel: String, title: String, text: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(context, R.color.brand))
        .setContentTitle(title)
        .setContentText(text)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(openApp())

    private fun NotificationCompat.Builder.quiz(small: RemoteViews, big: RemoteViews) =
        setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)

    private fun post(tag: String?, id: Int, builder: NotificationCompat.Builder) {
        if (canNotify(context)) {
            @Suppress("MissingPermission")
            manager.notify(tag, id, builder.build())
        }
    }

    companion object {
        const val CHANNEL = "word_reminders"
        const val VERSE_CHANNEL = "verse_practice"
        const val SWITCH_CHANNEL = "reminder_switch"
        const val READING_CHANNEL = "reading_reminders"
        const val QUIZ_ID = 1001
        const val VERSE_ID = 1002
        const val SWITCH_ID = 1003
        const val READING_ID = 1004
        const val MAX_WAITING = 12

        private const val PREFIX = "store.jaranation.quranwordmemorizer."
        const val ACTION_ANSWER = PREFIX + "ANSWER"
        const val ACTION_VERSE_ANSWER = PREFIX + "VERSE_ANSWER"
        const val ACTION_PAUSE = PREFIX + "PAUSE"
        const val ACTION_RESUME = PREFIX + "RESUME"
        const val ACTION_SWITCH_REMOVED = PREFIX + "SWITCH_REMOVED"
        const val EXTRA_KEY = "card_key"
        const val EXTRA_CORRECT = "correct"
        const val ACTION_MET = PREFIX + "MET"
        const val ACTION_READING_DUE = PREFIX + "READING_DUE"
        const val EXTRA_KNEW = "knew"
        const val EXTRA_WORD = "word"
        const val EXTRA_MET = "met"
        const val EXTRA_UNSURE = "unsure"
        const val EXTRA_ASKED = "asked"
        const val DONT_KNOW = "I don\u2019t know"
        private const val UNSURE = "unsure"
        private const val MET = "met"
        const val EXTRA_RESULT = "result"
        const val EXTRA_SURAH = "surah"
        const val EXTRA_FROM = "from"
        const val EXTRA_TO = "to"
        const val EXTRA_INDEX = "index"
        const val EXTRA_SCORE = "score"

        private val ENGLISH_OPTIONS = intArrayOf(R.id.option_1, R.id.option_2, R.id.option_3)
        private val ARABIC_OPTIONS = intArrayOf(R.id.arabic_option_1, R.id.arabic_option_2, R.id.arabic_option_3)

        fun canNotify(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)
    }
}
