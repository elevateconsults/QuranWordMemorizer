package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.Bar
import store.jaranation.quranwordmemorizer.ui.components.CardHeader
import store.jaranation.quranwordmemorizer.ui.components.GroupLabel
import store.jaranation.quranwordmemorizer.ui.components.HeroCard
import store.jaranation.quranwordmemorizer.ui.components.Ring
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.theme.HeroGold
import store.jaranation.quranwordmemorizer.ui.theme.OnHeroSoft
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressScreen(modifier: Modifier, viewModel: OverviewViewModel) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    Box(modifier) {
        TabPage("Progress") {
            val o = overview
            if (o != null) ProgressCards(o)
        }
    }
}

@Composable
private fun ProgressCards(o: Overview) {
    HeroCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Ring((o.coverage / 100).toFloat(), 120.dp, HeroGold, Color.White.copy(alpha = 0.2f)) {
                Text(String.format(Locale.US, if (o.coverage < 10) "%.1f%%" else "%.0f%%", o.coverage), style = MaterialTheme.typography.headlineMedium)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("of the Quran's words", style = MaterialTheme.typography.titleLarge)
                Text("are ones you know, counting repeats. A word is known once you've recalled it days apart.",
                    style = MaterialTheme.typography.bodyMedium, color = OnHeroSoft)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("${o.known}", "Known", Modifier.weight(1f))
        Stat("${o.learning}", "Learning", Modifier.weight(1f))
        Stat("${o.streak}", "Day streak", Modifier.weight(1f))
    }
    AppCard {
        CardHeader(Icons.Rounded.BarChart, Accent.GREEN, "Reading this week", "Minutes a day. Green means goal met.")
        Week(o)
    }
    AppCard {
        CardHeader(Icons.Rounded.Flag, Accent.GOLD, "Whole Quran", "${o.khatmahPages} of 604 pages read")
        Bar(o.khatmahPages / 604f, color = MaterialTheme.colorScheme.secondary)
    }
    if (o.hardest.isNotEmpty()) {
        GroupLabel("Words that need attention")
        MeaningList(o.hardest.map { it.arabic to "${it.meaning}\nMissed ${plural(it.lapses, "time")}" })
    }
}

@Composable
private fun Stat(number: String, label: String, modifier: Modifier) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(number, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Week(o: Overview) {
    val byDay = o.days.associateBy { it.day }
    val minutes = (o.today - 6..o.today).map { it to (byDay[it]?.seconds ?: 0) / 60 }
    val most = minutes.maxOf { it.second }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
        minutes.forEach { (day, m) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (m > 0) "$m" else "", style = MaterialTheme.typography.labelMedium)
                Box(
                    Modifier.width(28.dp).height((8 + 84 * m / most).dp).background(
                        if (byDay[day]?.goalMet == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(9.dp)
                    )
                )
                Text(
                    LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US), style = MaterialTheme.typography.labelMedium,
                    color = if (day == o.today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
