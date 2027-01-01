package store.jaranation.quranwordmemorizer.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.QuizSettings
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.notifications.ReminderSwitch
import store.jaranation.quranwordmemorizer.reading.GoalType
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.CardHeader
import store.jaranation.quranwordmemorizer.ui.components.HeroCard
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.Ring
import store.jaranation.quranwordmemorizer.ui.components.RoundButton
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.theme.HeroGold
import store.jaranation.quranwordmemorizer.ui.theme.HeroInk
import store.jaranation.quranwordmemorizer.ui.theme.OnHero
import store.jaranation.quranwordmemorizer.ui.theme.OnHeroSoft
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.SettingsViewModel

@Composable
fun TodayScreen(
    modifier: Modifier,
    viewModel: OverviewViewModel,
    onRead: (Int) -> Unit,
    onRecall: (Boolean) -> Unit,
    onGoal: () -> Unit,
    onSettings: () -> Unit,
    open: (String) -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    val date = remember(overview?.today) { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)) }
    Box(modifier) {
        TabPage("Today", date, trailing = { RoundButton(Icons.Rounded.Settings, "Settings", onClick = onSettings) }) {
            val o = overview
            if (o != null) TodayCards(o, viewModel, onRead, onRecall, onGoal, onSettings, open)
        }
    }
}

@Composable
private fun TodayCards(
    o: Overview, viewModel: OverviewViewModel, onRead: (Int) -> Unit, onRecall: (Boolean) -> Unit, onGoal: () -> Unit,
    onSettings: () -> Unit, open: (String) -> Unit
) {
    ReminderPermissionCard()
    ReadingCard(o, onRead, onGoal)
    val next = o.nextMinutes
    if (next != null) AppCard {
        CardHeader(Icons.Rounded.TrendingUp, Accent.GOLD, "Ready for a little more?",
            "You've kept up ${o.settings.goalMinutes} minutes a day this week.")
        SoftButton("Move up to $next minutes", Modifier.fillMaxWidth()) { viewModel.setMinutes(next) }
    }
    val s = o.settings
    val chapter = "${s.chapterSurah}/${s.chapterFrom}/${s.chapterTo}"
    ChapterCard(o, { open("passage/$chapter") }, { open("lesson/$chapter") }, { open(o.sortRoute) }, { open("chapter") })
    if (!s.coreCheckDone && o.coreKnown < QuranDatabase.CORE_WORDS) AppCard {
        CardHeader(Icons.Rounded.Checklist, Accent.CORAL, "Quick check", "Clear the core words you already know. It takes a few minutes.")
        SoftButton(if (s.coreChecked > 0) "Carry on" else "Start the check", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow) { open("check") }
    }
    WordsCard(o, onRecall)
    MySurahsCard(
        o.passages, onRead, onOpen = { open("passage/${it.surah}/${it.from}/${it.to}") },
        onStudy = { open("lesson/${it.surah}/${it.from}/${it.to}") }, onEdit = { open("mysurah/$it") }
    )
    RemindersCard(o.passages.count { reminderLabel(it.passage) != null }, onSettings)
}

@Composable
private fun ReadingCard(o: Overview, onRead: (Int) -> Unit, onGoal: () -> Unit) {
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Ring(o.goal.fraction, 112.dp, HeroGold, Color.White.copy(alpha = 0.2f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${o.goal.done}", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "of ${o.goal.target} ${if (o.goal.type == GoalType.MINUTES) "min" else "pages"}",
                        style = MaterialTheme.typography.labelMedium, color = OnHeroSoft
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Read the Quran", style = MaterialTheme.typography.headlineSmall)
                Row(
                    Modifier.background(Color.White.copy(alpha = 0.16f), CircleShape).padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(18.dp), tint = HeroGold)
                    Text(
                        when {
                            o.streak > 0 -> "${plural(o.streak, "day")} in a row"
                            o.goal.met -> "Goal met"
                            else -> "Start your streak"
                        }, style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Continue page ${o.settings.lastPage}", Modifier.weight(1f), Icons.Rounded.AutoStories,
                color = Color.White, ink = HeroInk) { onRead(o.settings.lastPage) }
            SoftButton("Goal", icon = Icons.Rounded.Tune, color = Color.White.copy(alpha = 0.18f), ink = OnHero, onClick = onGoal)
        }
    }
}

@Composable
internal fun WordsCard(o: Overview, onRecall: (Boolean) -> Unit) {
    val count = o.dueWords + o.newWords
    val familiar = o.learning + o.known
    AppCard {
        CardHeader(
            Icons.Rounded.Style, Accent.GREEN, "Words",
            if (count == 0) "All done for today" + if (familiar > 0) ". Keep going if you like." else "" else listOfNotNull(
                o.dueWords.takeIf { it > 0 }?.let { "$it to review" }, o.newWords.takeIf { it > 0 }?.let { "$it new" }
            ).joinToString(" and ")
        )
        if (count > 0) PrimaryButton("Practise words", icon = Icons.Rounded.PlayArrow, onClick = { onRecall(false) })
        else if (familiar > 0) SoftButton("Practise my ${plural(familiar, "word")}", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow) { onRecall(true) }
    }
}

/** The same on and off switch as in the notification panel. */
@Composable
private fun RemindersCard(surahs: Int, onSettings: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle(null)
    val s = settings
    if (s != null && (s.anyReminders || surahs > 0)) AppCard {
        CardHeader(
            if (s.paused) Icons.Rounded.NotificationsPaused else Icons.Rounded.NotificationsActive, Accent.CORAL,
            "Reminders", if (s.paused) "Paused. Nothing will pop up." else reminderSummary(s, surahs)
        ) {
            Switch(!s.paused, { viewModel.setPaused(!it) }, Modifier.semantics { contentDescription = "Reminders on" })
        }
        SoftButton("Change how often", Modifier.fillMaxWidth(), Icons.Rounded.Tune,
            color = MaterialTheme.colorScheme.surfaceVariant, ink = MaterialTheme.colorScheme.onSurface, onClick = onSettings)
    }
}

internal fun minutesLabel(minutes: Int) =
    if (minutes < 60) "$minutes min" else if (minutes == 60) "1 hour" else "${minutes / 60} hours"

private fun reminderSummary(s: QuizSettings, surahs: Int) = listOfNotNull(
    "Words every ${minutesLabel(s.notificationFrequency)}".takeIf { s.isNotificationEnabled },
    "verses every ${minutesLabel(s.verseFrequency)}".takeIf { s.versesEnabled },
    "${plural(surahs, "surah")} to read".takeIf { surahs > 0 }
).joinToString(", ").replaceFirstChar { it.uppercase() }

/** Android 13+ blocks notifications until the user agrees, so ask with a reason. */
@Composable
internal fun ReminderPermissionCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(QuizNotificationManager.canNotify(context)) }
    var refused by remember { mutableStateOf(false) }
    fun check() {
        allowed = QuizNotificationManager.canNotify(context)
        if (allowed) scope.launch { ReminderSwitch.refresh(context.applicationContext) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { check() }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        check()
        refused = !allowed
    }
    val openSettings = {
        val intent = if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        context.startActivity(intent)
    }
    if (!allowed) AppCard {
        CardHeader(Icons.Rounded.Notifications, Accent.CORAL, "Turn on reminders", "Quick questions through the day help words stick.")
        PrimaryButton(if (refused) "Open phone settings" else "Allow reminders") {
            if (Build.VERSION.SDK_INT >= 33 && !refused) request.launch(Manifest.permission.POST_NOTIFICATIONS)
            else openSettings()
        }
    }
}
