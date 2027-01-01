package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.data.preferences.NewWords
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.reading.GoalType
import store.jaranation.quranwordmemorizer.reading.ReadingPlan
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.CardHeader
import store.jaranation.quranwordmemorizer.ui.components.Choices
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.SearchField
import store.jaranation.quranwordmemorizer.ui.components.Segmented
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

@Composable
fun ReadingGoalScreen(viewModel: OverviewViewModel, onBack: () -> Unit) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    SubPage("Reading goal", onBack) { padding ->
        val s = overview?.settings
        if (s != null) SubPageBody(padding) {
            AppCard {
                CardHeader(Icons.Rounded.Schedule, Accent.GREEN, "Minutes a day", "After a good week, the app offers the next step.")
                Choices(listOf(5, 10, 15, 20, 30, 45, 60), s.goalMinutes.takeIf { s.goalType == GoalType.MINUTES }, { "$it" }, viewModel::setMinutes)
            }
            AppCard {
                CardHeader(Icons.Rounded.AutoStories, Accent.GOLD, "Pages a day", "A page counts after 20 seconds on it.")
                Choices(listOf(1, 2, 3, 4, 5, 10, 20), s.goalPages.takeIf { s.goalType == GoalType.PAGES }, { "$it" }, viewModel::setPages)
            }
            AppCard {
                CardHeader(Icons.Rounded.Flag, Accent.CORAL, "Finish the whole Quran", "For Ramadan, choose 30 days on the first day.")
                val current = (s.khatmahFinishDay - s.khatmahStartDay + 1).toInt().takeIf { s.goalType == GoalType.FINISH }
                Choices(listOf(30, 60, 90, 180, 365), current, {
                    "$it days, ${ReadingPlan.pagesForToday(QuranDatabase.PAGES, 0, 0, it - 1L)} a day"
                }, viewModel::startKhatmah)
                Text(
                    if (current != null) "${overview?.khatmahPages} of 604 pages read. Choosing again starts over."
                    else "The daily pages adjust if you fall behind or get ahead.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ChapterScreen(viewModel: OverviewViewModel, onBack: () -> Unit) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    overview?.let { ChapterForm(it, viewModel, onBack) }
}

@Composable
private fun ChapterForm(o: Overview, viewModel: OverviewViewModel, onBack: () -> Unit) {
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    var surahId by rememberSaveable { mutableStateOf(o.settings.chapterSurah) }
    var from by rememberSaveable { mutableStateOf("${o.settings.chapterFrom}") }
    var to by rememberSaveable { mutableStateOf("${o.settings.chapterTo}") }
    var days by rememberSaveable { mutableStateOf(o.settings.chapterDays) }
    var newWords by rememberSaveable { mutableStateOf(o.settings.newWordsPerDay) }
    var source by rememberSaveable { mutableStateOf(o.settings.newWordsFrom) }
    var choosing by rememberSaveable { mutableStateOf(false) }

    val surah = surahs.firstOrNull { it.id == surahId }
    val first = from.toIntOrNull()
    val last = to.toIntOrNull()
    val valid = surah != null && first != null && last != null && first in 1..last && last <= surah.ayahCount
    if (choosing) SurahChooser(surahs, { choosing = false }) {
        surahId = it.id
        from = "1"
        to = "${it.ayahCount}"
        choosing = false
    } else SubPage("Chapter and pace", onBack, bottomBar = {
        PrimaryButton("Save", Modifier.fillMaxWidth().navigationBarsPadding().padding(18.dp), Icons.Rounded.Check, enabled = valid) {
            viewModel.setNewWords(newWords)
            viewModel.setNewWordsFrom(source)
            viewModel.setChapter(surahId, first!!, last!!, days)
            onBack()
        }
    }) { padding ->
        SubPageBody(padding) {
            AppCard {
                CardHeader(Icons.Rounded.Bookmark, Accent.GREEN, surah?.name.orEmpty(),
                    surah?.let { "${it.meaning}, ${it.ayahCount} verses" }.orEmpty())
                SoftButton("Choose another surah", Modifier.fillMaxWidth(), Icons.Rounded.SwapHoriz) { choosing = true }
                VerseFields(from, to, valid, surah, { from = it }, { to = it })
            }
            AppCard {
                CardHeader(Icons.Rounded.CalendarMonth, Accent.CORAL, "How long?", "Your time to learn this chapter")
                Choices(listOf(7, 14, 30, 60, 90), days, { "$it days" }) { days = it }
            }
            AppCard {
                CardHeader(Icons.Rounded.AddCircle, Accent.GOLD, "New words a day", "They pause by themselves when reviews pile up.")
                Choices(listOf(3, 5, 10, 15, 20), newWords, { "$it" }) { newWords = it }
                Text("Take new words from", style = MaterialTheme.typography.titleMedium)
                Segmented(listOf(NewWords.CORE to "Core ${QuranDatabase.CORE_WORDS}", NewWords.CHAPTER to "My chapter"), source) { source = it }
            }
        }
    }
}

@Composable
internal fun SurahChooser(surahs: List<Surah>, onBack: () -> Unit, onChoose: (Surah) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    SubPage("Choose a surah", onBack) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(query, { query = it }, "Find a surah", Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
            LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                val shown = surahs.filter { it.matches(query) }
                itemsIndexed(shown, key = { _, s -> s.id }) { i, s -> Joined(i, shown.size) { SurahRow(s) { onChoose(s) } } }
            }
        }
    }
}

@Composable
internal fun VerseFields(
    from: String, to: String, valid: Boolean, surah: Surah?, onFrom: (String) -> Unit, onTo: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val number = KeyboardOptions(keyboardType = KeyboardType.Number)
        val shape = RoundedCornerShape(16.dp)
        OutlinedTextField(from, onFrom, Modifier.weight(1f), label = { Text("From verse") },
            keyboardOptions = number, singleLine = true, isError = !valid, shape = shape)
        OutlinedTextField(to, onTo, Modifier.weight(1f), label = { Text("To verse") },
            keyboardOptions = number, singleLine = true, isError = !valid, shape = shape)
    }
    if (!valid && surah != null) Text("Enter verses between 1 and ${surah.ayahCount}.", color = MaterialTheme.colorScheme.error)
}
