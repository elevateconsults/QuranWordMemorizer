package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.SectionCard
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressScreen(modifier: Modifier, viewModel: OverviewViewModel) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    Box(modifier) {
        TabPage("Progress") {
            val o = overview ?: return@TabPage
            SectionCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(String.format(Locale.US, "%.1f%%", o.coverage), style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold)
                Text("of the words in the Quran are ones you know, counting repeats.")
                LinearProgressIndicator(progress = (o.coverage / 100).toFloat(), modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.surface)
                Text("${plural(o.known, "base word")} known, ${o.learning} still learning",
                    style = MaterialTheme.typography.bodyMedium)
                Text("A word counts as known once you've recalled it after several days apart.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            SectionCard {
                Text("Reading this week", style = MaterialTheme.typography.titleLarge)
                val byDay = o.days.associateBy { it.day }
                val minutes = (o.today - 6..o.today).map { it to (byDay[it]?.seconds ?: 0) / 60 }
                val most = minutes.maxOf { it.second }.coerceAtLeast(1)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
                    minutes.forEach { (day, m) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$m", style = MaterialTheme.typography.labelMedium)
                            Box(
                                Modifier.width(24.dp).height((4 + 76 * m / most).dp).background(
                                    if (byDay[day]?.goalMet == true) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)
                                )
                            )
                            Text(LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Text("Minutes each day. Green days met your goal. Streak: ${plural(o.streak, "day")}.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            SectionCard {
                Text("Whole Quran", style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(progress = o.khatmahPages / 604f, modifier = Modifier.fillMaxWidth(),
                    trackColor = MaterialTheme.colorScheme.outlineVariant)
                Text("${o.khatmahPages} of 604 pages read")
            }
            if (o.hardest.isNotEmpty()) SectionCard {
                Text("Words that need attention", style = MaterialTheme.typography.titleLarge)
                o.hardest.forEach { c ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("${c.meaning} · missed ${plural(c.lapses, "time")}", Modifier.weight(1f))
                        ArabicText(c.arabic, size = 26.sp)
                    }
                }
            }
        }
    }
}
