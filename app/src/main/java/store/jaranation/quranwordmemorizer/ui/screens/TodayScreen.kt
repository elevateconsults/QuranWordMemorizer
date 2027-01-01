package store.jaranation.quranwordmemorizer.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.jaranation.quranwordmemorizer.notifications.QuizNotificationManager
import store.jaranation.quranwordmemorizer.reading.GoalType
import store.jaranation.quranwordmemorizer.ui.components.SectionCard
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

@Composable
fun TodayScreen(
    modifier: Modifier,
    viewModel: OverviewViewModel,
    onRead: (Int) -> Unit,
    onRecall: () -> Unit,
    onGoal: () -> Unit,
    onChapter: () -> Unit,
    onSettings: () -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    Box(modifier) {
        TabPage("Today", trailing = {
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
        }) {
            val o = overview ?: return@TabPage
            ReadingCard(o, onRead, onGoal)
            o.nextMinutes?.let { next ->
                SectionCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text("Ready for a little more?", style = MaterialTheme.typography.titleMedium)
                    Text("You've kept up ${o.settings.goalMinutes} minutes a day this week. Move up to $next?")
                    TextButton(onClick = { viewModel.setMinutes(next) }) { Text("Move to $next minutes") }
                }
            }
            WordsCard(o, onRecall)
            ChapterCard(o, onChapter)
            ReminderPermissionCard()
        }
    }
}

@Composable
private fun ReadingCard(o: Overview, onRead: (Int) -> Unit, onGoal: () -> Unit) {
    SectionCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = o.goal.fraction, modifier = Modifier.size(88.dp), strokeWidth = 8.dp,
                    trackColor = MaterialTheme.colorScheme.surface
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${o.goal.done}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("of ${o.goal.target}", style = MaterialTheme.typography.labelMedium)
                }
            }
            Column(Modifier.weight(1f)) {
                Text("Read the Quran", style = MaterialTheme.typography.titleLarge)
                Text(if (o.goal.type == GoalType.MINUTES) "minutes today" else "pages today")
                Text(
                    when {
                        o.streak > 0 -> "${plural(o.streak, "day")} in a row"
                        o.goal.met -> "Goal met"
                        else -> "Your streak starts today"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Button(onClick = { onRead(o.settings.lastPage) }) { Text("Continue at page ${o.settings.lastPage}") }
            TextButton(onClick = onGoal) { Text("Goal") }
        }
    }
}

@Composable
internal fun WordsCard(o: Overview, onRecall: () -> Unit) {
    SectionCard {
        val count = o.dueWords + o.newWords
        Text("Words", style = MaterialTheme.typography.titleLarge)
        if (count == 0) {
            Text("All done for today. Your words will return when it's time to recall them.")
        } else {
            Text(
                listOfNotNull(
                    o.dueWords.takeIf { it > 0 }?.let { "$it to review" },
                    o.newWords.takeIf { it > 0 }?.let { "$it new" }
                ).joinToString(" and ")
            )
            Button(onClick = onRecall) { Text("Start practice") }
        }
    }
}

@Composable
internal fun ChapterCard(o: Overview, onChapter: () -> Unit) {
    val c = o.chapter
    SectionCard {
        Text("My chapter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text("${c.surahName}, verses ${c.from} to ${c.to}", style = MaterialTheme.typography.titleLarge)
        LinearProgressIndicator(
            progress = c.understoodPercent / 100f, modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.outlineVariant
        )
        Text("You know ${c.understoodPercent}% of its words. ${c.started} of ${c.baseWords} base words started.")
        if (c.started < c.baseWords) {
            val late = c.daysToFinish > c.daysLeftInGoal
            Text(
                "At ${o.settings.newWordsPerDay} new words a day, you'll have met them all in " +
                    plural(c.daysToFinish, "day") +
                    if (late) ". Your goal has ${plural(c.daysLeftInGoal, "day")} left." else ".",
                style = MaterialTheme.typography.bodyMedium,
                color = if (late) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onChapter) { Text("Change chapter or pace") }
    }
}

/** Android 13+ blocks notifications until the user agrees, so ask with a reason. */
@Composable
internal fun ReminderPermissionCard() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(QuizNotificationManager.canNotify(context)) }
    var refused by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = QuizNotificationManager.canNotify(context) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = QuizNotificationManager.canNotify(context)
        refused = !allowed
    }
    if (allowed) return
    val openSettings = {
        val intent = if (Build.VERSION.SDK_INT >= 26) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
        }
        context.startActivity(intent)
    }
    SectionCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Text("Word reminders are off", style = MaterialTheme.typography.titleMedium)
        Text("Allow notifications to get quick word quizzes through the day.")
        Button(onClick = {
            if (Build.VERSION.SDK_INT >= 33 && !refused) request.launch(Manifest.permission.POST_NOTIFICATIONS)
            else openSettings()
        }) { Text(if (refused) "Open phone settings" else "Allow reminders") }
    }
}
