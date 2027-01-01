package store.jaranation.quranwordmemorizer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.ui.components.SectionCard
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.TimeSelector
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.SettingsViewModel

@Composable
fun SettingsScreen(
    overview: OverviewViewModel,
    onBack: () -> Unit,
    onSelectWords: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val s by viewModel.settings.collectAsStateWithLifecycle(QuizSettings())
    val app by overview.overview.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SubPage("Settings", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard {
                Text("Appearance", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ThemeMode.SYSTEM to "Same as phone", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
                        .forEach { (mode, label) ->
                            FilterChip(app?.settings?.theme == mode, { overview.setTheme(mode) }, { Text(label) })
                        }
                }
            }
            ReminderPermissionCard()
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Word reminders", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    Switch(s.isNotificationEnabled, viewModel::updateNotificationEnabled)
                }
                if (!s.isNotificationEnabled) return@SectionCard
                Text("How often", style = MaterialTheme.typography.titleMedium)
                Choices(listOf(5, 15, 30, 60, 120, 240), s.notificationFrequency, {
                    if (it < 60) "$it min" else if (it == 60) "1 hour" else "${it / 60} hours"
                }, viewModel::updateNotificationFrequency)
                Text("To save battery, your phone may deliver reminders late, mostly when it's been lying still.",
                    style = MaterialTheme.typography.bodyMedium)
                Text("Active hours", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TimeSelector("From", s.startTime, { viewModel.updateTimeRange(it, s.endTime) })
                    TimeSelector("Until", s.endTime, { viewModel.updateTimeRange(s.startTime, it) })
                }
                Text("Ask me about", style = MaterialTheme.typography.titleMedium)
                Source("My practice", "Your weakest words and your chapter", QuizSource.PRACTICE, s, viewModel)
                Source("Starter words", "The built-in list of common words", QuizSource.STARTER, s, viewModel)
                Source("My own words", "Only words you added", QuizSource.USER, s, viewModel)
                Source("The whole word bank", "Starter words and your own", QuizSource.BOTH, s, viewModel)
                Source("Chosen words", "Pick from your own words, for a few days", QuizSource.SELECTED, s, viewModel, onSelectWords)
                OutlinedButton(onClick = {
                    if (!QuizNotificationManager.canNotify(context)) {
                        Toast.makeText(context, "Allow notifications first", Toast.LENGTH_LONG).show()
                    } else viewModel.sendTestNotification { sent ->
                        if (!sent) Toast.makeText(context, "No words to ask about in that source yet", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Send one now") }
            }
            SectionCard {
                Text("About the text", style = MaterialTheme.typography.titleLarge)
                Text("Quran text and font: King Fahd Glorious Quran Printing Complex. Page and word positions: " +
                    "Quran.ws. Base words and roots: Quranic Arabic Corpus " +
                    "by Kais Dukes, corpus.quran.com. English word meanings: the word-by-word package published " +
                    "by kmaslesa; its original source isn't stated.",
                    style = MaterialTheme.typography.bodyMedium)
                Text("Translation by Rowwad Translation Center, published by QuranEnc.com, version 1.0.22. If you " +
                    "notice a mistake in it, please tell QuranEnc.com.", style = MaterialTheme.typography.bodyMedium)
                Text("Translation by Talal Itani, ClearQuran.com (CC BY-ND 4.0).", style = MaterialTheme.typography.bodyMedium)
                val links = LocalUriHandler.current
                Row {
                    TextButton(onClick = { links.openUri("https://quranenc.com/en/browse/english_rwwad") }) { Text("QuranEnc.com") }
                    TextButton(onClick = { links.openUri("https://clearquran.com") }) { Text("ClearQuran.com") }
                }
            }
        }
    }
}

@Composable
private fun Source(
    title: String, detail: String, source: QuizSource, settings: QuizSettings, viewModel: SettingsViewModel,
    onClick: () -> Unit = { viewModel.updateQuizSource(source) }
) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(settings.quizSource == source, onClick)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
