package store.jaranation.quranwordmemorizer.data.preferences

/** Where reminder questions come from. [key] is what is stored on the phone. */
enum class QuizSource(val key: String) {
    PRACTICE("practice"), STARTER("quranic"), USER("user"), BOTH("both"), SELECTED("selected");

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key } ?: PRACTICE
    }
}

data class QuizSettings(
    val isNotificationEnabled: Boolean = true,
    val notificationFrequency: Int = 60, // minutes
    val quizSource: QuizSource = QuizSource.PRACTICE,
    val startTime: Int = 8, // 24-hour format
    val endTime: Int = 22, // 24-hour format
    val selectedWordIds: Set<Int> = emptySet(),
    val quizDuration: Int = 7, // days to quiz on selected words
    val selectedUntilDay: Long = Long.MAX_VALUE
) {
    /** Selected words are for a limited number of days, then reminders return to normal practice. */
    fun activeSource(today: Long): QuizSource =
        if (quizSource == QuizSource.SELECTED && (today > selectedUntilDay || selectedWordIds.isEmpty())) {
            QuizSource.PRACTICE
        } else quizSource
}
