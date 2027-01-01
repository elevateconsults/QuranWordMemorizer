package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.reading.GoalType
import store.jaranation.quranwordmemorizer.reading.ReadingPlan
import store.jaranation.quranwordmemorizer.ui.components.SectionCard
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Choices(options: List<Int>, selected: Int?, label: (Int) -> String, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onSelect(it) }, { Text(label(it)) }) }
    }
}

@Composable
fun ReadingGoalScreen(viewModel: OverviewViewModel, onBack: () -> Unit) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    SubPage("Reading goal", onBack) { padding ->
        val s = overview?.settings ?: return@SubPage
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard {
                Text("Minutes a day", style = MaterialTheme.typography.titleLarge)
                Text("Start small. Once you've kept it up for a week, the app will offer the next step.")
                Choices(listOf(5, 10, 15, 20, 30, 45, 60), s.goalMinutes.takeIf { s.goalType == GoalType.MINUTES },
                    { "$it" }, viewModel::setMinutes)
            }
            SectionCard {
                Text("Pages a day", style = MaterialTheme.typography.titleLarge)
                Text("A page counts after you've spent 20 seconds on it.")
                Choices(listOf(1, 2, 3, 4, 5, 10, 20), s.goalPages.takeIf { s.goalType == GoalType.PAGES },
                    { "$it" }, viewModel::setPages)
            }
            SectionCard {
                Text("Finish the whole Quran", style = MaterialTheme.typography.titleLarge)
                Text("Choose how long you want. The daily pages adjust if you fall behind or get ahead. " +
                    "For Ramadan, choose 30 days on the first day.")
                val current = (s.khatmahFinishDay - s.khatmahStartDay + 1).toInt().takeIf { s.goalType == GoalType.FINISH }
                Choices(listOf(30, 60, 90, 180, 365), current, {
                    "$it days · ${ReadingPlan.pagesForToday(QuranDatabase.PAGES, 0, 0, it - 1L)} pages"
                }, viewModel::startKhatmah)
                if (current != null) Text("${overview?.khatmahPages} of 604 pages read. Choosing again starts over.")
            }
        }
    }
}

@Composable
fun ChapterScreen(viewModel: OverviewViewModel, onBack: () -> Unit) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val o = overview ?: return
    var surahId by rememberSaveable { mutableStateOf(o.settings.chapterSurah) }
    var from by rememberSaveable { mutableStateOf("${o.settings.chapterFrom}") }
    var to by rememberSaveable { mutableStateOf("${o.settings.chapterTo}") }
    var days by rememberSaveable { mutableStateOf(o.settings.chapterDays) }
    var newWords by rememberSaveable { mutableStateOf(o.settings.newWordsPerDay) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    if (choosing) {
        SubPage("Choose a surah", { choosing = false }) { padding ->
            Column(Modifier.padding(padding)) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    placeholder = { Text("Find a surah") }, singleLine = true)
                LazyColumn {
                    items(surahs.filter { it.matches(query) }, key = { it.id }) { s ->
                        SurahRow(s) {
                            surahId = s.id
                            from = "1"
                            to = "${s.ayahCount}"
                            choosing = false
                        }
                    }
                }
            }
        }
        return
    }

    val surah = surahs.firstOrNull { it.id == surahId }
    val first = from.toIntOrNull()
    val last = to.toIntOrNull()
    val valid = surah != null && first != null && last != null && first in 1..last && last <= surah.ayahCount
    SubPage("My chapter", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard {
                Text(surah?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                Text("${surah?.meaning} · ${surah?.ayahCount} verses")
                TextButton(onClick = { choosing = true }) { Text("Choose another surah") }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val number = KeyboardOptions(keyboardType = KeyboardType.Number)
                    OutlinedTextField(from, { from = it }, Modifier.weight(1f), label = { Text("From verse") },
                        keyboardOptions = number, singleLine = true, isError = !valid)
                    OutlinedTextField(to, { to = it }, Modifier.weight(1f), label = { Text("To verse") },
                        keyboardOptions = number, singleLine = true, isError = !valid)
                }
                if (!valid) Text("Enter verses between 1 and ${surah?.ayahCount}.", color = MaterialTheme.colorScheme.error)
            }
            SectionCard {
                Text("How long?", style = MaterialTheme.typography.titleLarge)
                Choices(listOf(7, 14, 30, 60, 90), days, { "$it days" }) { days = it }
            }
            SectionCard {
                Text("New words a day", style = MaterialTheme.typography.titleLarge)
                Text("Five is a good start. New words pause by themselves when reviews pile up.")
                Choices(listOf(3, 5, 8, 10, 15), newWords, { "$it" }) { newWords = it }
            }
            Button(enabled = valid, modifier = Modifier.fillMaxWidth(), onClick = {
                viewModel.setNewWords(newWords)
                viewModel.setChapter(surahId, first!!, last!!, days)
                onBack()
            }) { Text("Save chapter") }
        }
    }
}
