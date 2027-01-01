package store.jaranation.quranwordmemorizer.data.preferences

/** Where word reminders come from. [key] is what is stored on the phone. */
enum class QuizSource(val key: String) {
    PRACTICE("practice"), CORE("core");

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key } ?: PRACTICE
    }
}

data class QuizSettings(
    val isNotificationEnabled: Boolean = true,
    val notificationFrequency: Int = 10, // minutes
    val quizSource: QuizSource = QuizSource.PRACTICE,
    val startTime: Int = 8, // 24-hour format
    val endTime: Int = 22, // 24-hour format
    val versesEnabled: Boolean = true,
    val verseFrequency: Int = 30, // minutes
    val versesAtOnce: Int = 2,
    /** The next verse of the chapter goal to practise. */
    val nextVerse: Int = 0,
    /** Switched off for a while from the notification. */
    val paused: Boolean = false,
    /** How many questions were waiting when reminders were paused. */
    val hiddenQuestions: Int = 0,
    /** When word reminders last ran, in epoch milliseconds. */
    val lastReminderAt: Long = 0,
    /** Surah reminders due after this have not been shown yet, in epoch milliseconds. */
    val lastReadingCheck: Long = 0
) {
    val anyReminders get() = isNotificationEnabled || versesEnabled
}
