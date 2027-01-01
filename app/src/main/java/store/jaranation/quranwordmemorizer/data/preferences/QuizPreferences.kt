package store.jaranation.quranwordmemorizer.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "quiz_settings")

class QuizPreferences(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("notification_enabled")
        val FREQUENCY = intPreferencesKey("notification_frequency")
        val SOURCE = stringPreferencesKey("quiz_source")
        val START = intPreferencesKey("start_time")
        val END = intPreferencesKey("end_time")
        val VERSES = booleanPreferencesKey("verses_enabled")
        val VERSE_FREQUENCY = intPreferencesKey("verse_frequency")
        val VERSES_AT_ONCE = intPreferencesKey("verses_at_once")
        val NEXT_VERSE = intPreferencesKey("next_verse")
        val PAUSED = booleanPreferencesKey("paused")
        val HIDDEN = intPreferencesKey("hidden_questions")
        val LAST = longPreferencesKey("last_reminder_at")
        val LAST_READING = longPreferencesKey("last_reading_check")
    }

    val quizSettings: Flow<QuizSettings> = context.dataStore.data.map { p ->
        val d = QuizSettings()
        QuizSettings(
            isNotificationEnabled = p[Keys.ENABLED] ?: d.isNotificationEnabled,
            notificationFrequency = p[Keys.FREQUENCY] ?: d.notificationFrequency,
            quizSource = QuizSource.from(p[Keys.SOURCE]),
            startTime = p[Keys.START] ?: d.startTime,
            endTime = p[Keys.END] ?: d.endTime,
            versesEnabled = p[Keys.VERSES] ?: d.versesEnabled,
            verseFrequency = p[Keys.VERSE_FREQUENCY] ?: d.verseFrequency,
            versesAtOnce = p[Keys.VERSES_AT_ONCE] ?: d.versesAtOnce,
            nextVerse = p[Keys.NEXT_VERSE] ?: d.nextVerse,
            paused = p[Keys.PAUSED] ?: d.paused,
            hiddenQuestions = p[Keys.HIDDEN] ?: d.hiddenQuestions,
            lastReminderAt = p[Keys.LAST] ?: d.lastReminderAt,
            lastReadingCheck = p[Keys.LAST_READING] ?: d.lastReadingCheck
        )
    }

    suspend fun updateNotificationEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.ENABLED] = enabled }
    suspend fun updateNotificationFrequency(minutes: Int) = context.dataStore.edit { it[Keys.FREQUENCY] = minutes }
    suspend fun updateQuizSource(source: QuizSource) = context.dataStore.edit { it[Keys.SOURCE] = source.key }

    suspend fun updateTimeRange(startHour: Int, endHour: Int) = context.dataStore.edit {
        it[Keys.START] = startHour
        it[Keys.END] = endHour
    }

    suspend fun updateVersesEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.VERSES] = enabled }
    suspend fun updateVerseFrequency(minutes: Int) = context.dataStore.edit { it[Keys.VERSE_FREQUENCY] = minutes }
    suspend fun updateVersesAtOnce(count: Int) = context.dataStore.edit { it[Keys.VERSES_AT_ONCE] = count }
    suspend fun updateNextVerse(verse: Int) = context.dataStore.edit { it[Keys.NEXT_VERSE] = verse }
    suspend fun updateLastReminder(millis: Long) = context.dataStore.edit { it[Keys.LAST] = millis }

    suspend fun updateLastReadingCheck(millis: Long) = context.dataStore.edit { it[Keys.LAST_READING] = millis }

    suspend fun updatePaused(paused: Boolean, hiddenQuestions: Int = 0) = context.dataStore.edit {
        it[Keys.PAUSED] = paused
        it[Keys.HIDDEN] = hiddenQuestions
    }
}
