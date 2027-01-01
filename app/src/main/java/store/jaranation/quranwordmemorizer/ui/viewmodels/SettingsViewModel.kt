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
import store.jaranation.quranwordmemorizer.quiz.QuizManager
import store.jaranation.quranwordmemorizer.quiz.QuizScheduler

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = QuizPreferences(application)
    val settings: Flow<QuizSettings> = preferences.quizSettings

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            QuizScheduler.reschedule(getApplication())
        }
    }

    fun updateNotificationEnabled(enabled: Boolean) = change { preferences.updateNotificationEnabled(enabled) }
    fun updateNotificationFrequency(minutes: Int) = change { preferences.updateNotificationFrequency(minutes) }
    fun updateTimeRange(startHour: Int, endHour: Int) = change { preferences.updateTimeRange(startHour, endHour) }
    fun updateQuizSource(source: QuizSource) { viewModelScope.launch { preferences.updateQuizSource(source) } }

    /** Shows a question now. [onResult] gets false if the chosen source has no words to ask about. */
    fun sendTestNotification(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val question = QuizManager.create(getApplication()).generateQuestion(settings.first())
            question?.let { QuizNotificationManager(getApplication()).showQuiz(it) }
            onResult(question != null)
        }
    }
}
