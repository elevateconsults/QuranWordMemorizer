package store.jaranation.quranwordmemorizer.ui.screens

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.Choices
import store.jaranation.quranwordmemorizer.ui.components.GroupLabel
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.NavRow
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.Segmented
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.SwitchRow
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.SettingsViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.Verse

@Composable
fun SettingsScreen(overview: OverviewViewModel, onBack: () -> Unit, onChapter: () -> Unit, onSurah: (Int) -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val s by viewModel.settings.collectAsStateWithLifecycle(QuizSettings())
    val app by overview.overview.collectAsStateWithLifecycle()
    SubPage("Settings", onBack) { padding ->
        SubPageBody(padding) {
            GroupLabel("Appearance")
            Segmented(
                listOf(ThemeMode.SYSTEM to "Automatic", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark"),
                app?.settings?.theme ?: ThemeMode.SYSTEM, onSelect = overview::setTheme
            )
            GroupLabel("Reminders")
            ReminderPermissionCard()
            val surahs = app?.passages.orEmpty()
            if (s.anyReminders || surahs.any { reminderLabel(it.passage) != null }) RowGroup {
                SwitchRow("All reminders", if (s.paused) "Paused. Nothing will pop up." else "Also in your notification panel", !s.paused) {
                    viewModel.setPaused(!it)
                }
            }
            WordReminders(s, app, viewModel)
            VerseReminders(s, viewModel, onChapter)
            if (s.anyReminders) ActiveHoursCard(s, viewModel)
            GroupLabel("Surah reminders, at their own time")
            RowGroup {
                surahs.forEach { r ->
                    NavRow(Icons.Rounded.MenuBook, Accent.GOLD, r.surah.name, reminderLabel(r.passage) ?: "No reminder") { onSurah(r.passage.id) }
                    Hairline(72.dp)
                }
                NavRow(Icons.Rounded.Add, Accent.GREEN, "Add a surah", "With its own days and time") { onSurah(0) }
            }
            GroupLabel("About the text")
            Credits()
        }
    }
}

@Composable
private fun Options(content: @Composable () -> Unit) =
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall)

@Composable
private fun TryNow(text: String, paused: Boolean, send: () -> Unit) {
    val context = LocalContext.current
    SoftButton(text, Modifier.fillMaxWidth(), Icons.Rounded.NotificationsActive) {
        when {
            !QuizNotificationManager.canNotify(context) -> Toast.makeText(context, "Allow reminders first", Toast.LENGTH_SHORT).show()
            paused -> Toast.makeText(context, "Turn reminders back on first", Toast.LENGTH_SHORT).show()
            else -> send()
        }
    }
}

@Composable
private fun WordReminders(s: QuizSettings, app: Overview?, viewModel: SettingsViewModel) = RowGroup {
    SwitchRow("Word questions", "They wait for you until answered, up to ${QuizNotificationManager.MAX_WAITING}", s.isNotificationEnabled, viewModel::setWordReminders)
    if (s.isNotificationEnabled) {
        Hairline()
        Options {
            Label("One every")
            Choices(listOf(5, 10, 15, 30, 60, 120), s.notificationFrequency, ::minutesLabel, viewModel::setWordMinutes)
            Label("Ask me about")
            Segmented(
                listOf(QuizSource.PRACTICE to "My words", QuizSource.CORE to "All core ${QuranDatabase.CORE_WORDS}"), s.quizSource,
                onSelect = viewModel::setSource
            )
            Text(
                if (s.quizSource == QuizSource.PRACTICE) "Every word you have met, however many. Ones you are still learning come more often. Up to ${app?.settings?.newWordsPerDay ?: 5} new words a day are shown first."
                else "The core words you have met, in random order, and today's new ones.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TryNow("Send a word now", s.paused, viewModel::sendWord)
        }
    }
}

@Composable
private fun VerseReminders(s: QuizSettings, viewModel: SettingsViewModel, onChapter: () -> Unit) = RowGroup {
    SwitchRow("Verse practice", "Your chapter, word by word", s.versesEnabled, viewModel::setVerseReminders)
    if (s.versesEnabled) {
        Hairline()
        Options {
            Label("Every")
            Choices(listOf(15, 30, 60, 120, 240), s.verseFrequency, ::minutesLabel, viewModel::setVerseMinutes)
            Label("Verses each time")
            Segmented(listOf(1 to "1", 2 to "2", 3 to "3"), s.versesAtOnce, onSelect = viewModel::setVersesAtOnce)
            SoftButton("Choose the chapter", Modifier.fillMaxWidth(), Icons.Rounded.Edit, onClick = onChapter)
            TryNow("Send a verse now", s.paused, viewModel::sendVerse)
        }
    }
}

@Composable
private fun ActiveHoursCard(s: QuizSettings, viewModel: SettingsViewModel) = AppCard {
    Text("Only between", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HourButton("From", s.startTime, Modifier.weight(1f)) { viewModel.setHours(it, s.endTime) }
        HourButton("Until", s.endTime, Modifier.weight(1f)) { viewModel.setHours(s.startTime, it) }
    }
    Text("While your phone lies still it may hold reminders back to save battery, then bring them together.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HourButton(label: String, hour: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    SoftButton("$label ${String.format(Locale.US, "%02d:00", hour)}", modifier, Icons.Rounded.Schedule) {
        // Reminders use whole hours, so minutes are dropped.
        TimePickerDialog(context, { _, picked, _ -> onPick(picked) }, hour, 0, true).show()
    }
}

@Composable
private fun Credits() = AppCard {
    val style = MaterialTheme.typography.bodyMedium
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Text("Quran text and font: King Fahd Glorious Quran Printing Complex. Page and word positions: Quran.ws. Base words and " +
        "roots: Quranic Arabic Corpus by Kais Dukes, corpus.quran.com.", style = style, color = ink)
    Text("English word meanings: the word-by-word package published by kmaslesa; its original source isn't stated. The short " +
        "meanings of the core ${QuranDatabase.CORE_WORDS} base words and some others, the meanings of joined letters, and where words come apart, were " +
        "made for this app with AI help and haven't been checked by a scholar.",
        style = style, color = ink)
    Text("Translation by Rowwad Translation Center, published by QuranEnc.com, version 1.0.22. If you notice a mistake in it, " +
        "please tell QuranEnc.com.", style = style, color = ink)
    Text("Translation by Talal Itani, ClearQuran.com (CC BY-ND 4.0).", style = style, color = ink)
    val links = LocalUriHandler.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SoftButton("QuranEnc", Modifier.weight(1f)) { links.openUri("https://quranenc.com/en/browse/english_rwwad") }
        SoftButton("ClearQuran", Modifier.weight(1f)) { links.openUri("https://clearquran.com") }
    }
}
