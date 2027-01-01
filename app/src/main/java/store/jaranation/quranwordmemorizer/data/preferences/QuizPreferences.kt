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
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "quiz_settings")

class QuizPreferences(private val context: Context) {

    private object Keys {
        val ENABLED = booleanPreferencesKey("notification_enabled")
        val FREQUENCY = intPreferencesKey("notification_frequency")
        val SOURCE = stringPreferencesKey("quiz_source")
        val START = intPreferencesKey("start_time")
        val END = intPreferencesKey("end_time")
        val SELECTED = stringPreferencesKey("selected_word_ids")
        val DURATION = intPreferencesKey("quiz_duration")
        val SELECTED_UNTIL = longPreferencesKey("selected_until_day")
    }

    val quizSettings: Flow<QuizSettings> = context.dataStore.data.map { p ->
        val d = QuizSettings()
        QuizSettings(
            isNotificationEnabled = p[Keys.ENABLED] ?: d.isNotificationEnabled,
            notificationFrequency = p[Keys.FREQUENCY] ?: d.notificationFrequency,
            quizSource = QuizSource.from(p[Keys.SOURCE]),
            startTime = p[Keys.START] ?: d.startTime,
            endTime = p[Keys.END] ?: d.endTime,
            selectedWordIds = p[Keys.SELECTED]?.split(",")?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet(),
            quizDuration = p[Keys.DURATION] ?: d.quizDuration,
            selectedUntilDay = p[Keys.SELECTED_UNTIL] ?: d.selectedUntilDay
        )
    }

    suspend fun updateNotificationEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.ENABLED] = enabled }
    suspend fun updateNotificationFrequency(minutes: Int) = context.dataStore.edit { it[Keys.FREQUENCY] = minutes }
    suspend fun updateQuizSource(source: QuizSource) = context.dataStore.edit { it[Keys.SOURCE] = source.key }

    suspend fun updateTimeRange(startHour: Int, endHour: Int) = context.dataStore.edit {
        it[Keys.START] = startHour
        it[Keys.END] = endHour
    }

    suspend fun selectWords(wordIds: Set<Int>, days: Int) = context.dataStore.edit {
        it[Keys.SELECTED] = wordIds.joinToString(",")
        it[Keys.DURATION] = days
        it[Keys.SELECTED_UNTIL] = LocalDate.now().toEpochDay() + days - 1
        if (wordIds.isNotEmpty()) it[Keys.SOURCE] = QuizSource.SELECTED.key
    }
}
