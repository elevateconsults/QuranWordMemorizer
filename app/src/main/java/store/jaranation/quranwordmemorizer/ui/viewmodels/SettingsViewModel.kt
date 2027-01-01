package store.jaranation.quranwordmemorizer.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.QuizPreferences
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.notifications.ReminderSwitch
import store.jaranation.quranwordmemorizer.quiz.QuizManager
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler
import store.jaranation.quranwordmemorizer.quiz.VerseWorker

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = QuizPreferences(application)
    val settings: Flow<QuizSettings> = preferences.quizSettings

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            QuizScheduler.reschedule(getApplication())
            ReminderSwitch.refresh(getApplication())
        }
    }

    fun setPaused(paused: Boolean) {
        viewModelScope.launch {
            if (paused) ReminderSwitch.pause(getApplication()) else ReminderSwitch.resume(getApplication())
        }
    }

    fun setWordReminders(on: Boolean) = change { preferences.updateNotificationEnabled(on) }
    fun setWordMinutes(minutes: Int) = change { preferences.updateNotificationFrequency(minutes) }
    fun setVerseReminders(on: Boolean) = change { preferences.updateVersesEnabled(on) }
    fun setVerseMinutes(minutes: Int) = change { preferences.updateVerseFrequency(minutes) }
    fun setVersesAtOnce(count: Int) { viewModelScope.launch { preferences.updateVersesAtOnce(count) } }
    fun setHours(start: Int, end: Int) = change { preferences.updateTimeRange(start, end) }
    fun setSource(source: QuizSource) { viewModelScope.launch { preferences.updateQuizSource(source) } }

    fun sendWord() {
        viewModelScope.launch {
            val notifications = QuizNotificationManager(getApplication())
            notifications.showQuizzes(
                QuizManager.create(getApplication()).questions(settings.first().quizSource, 1, notifications.waitingKeys())
            )
        }
    }

    fun sendVerse() {
        viewModelScope.launch { VerseWorker.showNext(getApplication()) }
    }
}
