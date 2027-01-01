package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.cardKey
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.Bar
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.Chevron
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.JoinedWord
import store.jaranation.quranwordmemorizer.ui.components.MarkButtons
import store.jaranation.quranwordmemorizer.ui.components.MarkLegend
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.RoundButton
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.markBack
import store.jaranation.quranwordmemorizer.ui.components.markColor
import store.jaranation.quranwordmemorizer.ui.components.verseMarker
import store.jaranation.quranwordmemorizer.ui.viewmodels.PassageState
import store.jaranation.quranwordmemorizer.ui.viewmodels.PassageViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.SortState
import store.jaranation.quranwordmemorizer.ui.viewmodels.SortViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.Verse
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordDetail

/** A surah or some verses, with every word coloured by how well it is known. */
@Composable
fun PassageScreen(
    surah: Int, from: Int, to: Int, onBack: () -> Unit, onRange: (Int, Int) -> Unit, onSort: () -> Unit, onStudy: () -> Unit,
    onRead: (Int) -> Unit, onVerse: (Int, Int) -> Unit, viewModel: PassageViewModel = viewModel()
) {
    LaunchedEffect(surah, from, to) { viewModel.open(surah, from, to) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var detail by remember { mutableStateOf<WordDetail?>(null) }
    val scope = rememberCoroutineScope()
    val s = state
    SubPage(s?.title.orEmpty(), onBack, actions = {
        if (s != null) RoundButton(Icons.Rounded.AutoStories, "Read", Modifier.padding(end = 10.dp)) { onRead(s.page) }
    }, bottomBar = {
        if (s != null && s.ranges.isEmpty()) BottomButtons {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.progress.sorted) {
                    PrimaryButton("Sort again", Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant,
                        ink = MaterialTheme.colorScheme.onSurface, onClick = onSort)
                    PrimaryButton("Study", Modifier.weight(1f), Icons.Rounded.PlayArrow, onClick = onStudy)
                } else {
                    PrimaryButton("Study", Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant,
                        ink = MaterialTheme.colorScheme.onSurface, onClick = onStudy)
                    PrimaryButton("Sort words", Modifier.weight(1f), Icons.Rounded.Checklist, onClick = onSort)
                }
            }
        }
    }) { padding ->
        if (s != null) SubPageBody(padding) {
            if (s.ranges.isNotEmpty()) Ranges(s, onRange) else {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text("${s.progress.understoodPercent}% known", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Bar(s.progress.understoodPercent / 100f)
                    if (!s.progress.sorted) Text("Sort the words first, so your time goes to the ones you don\u2019t know.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AppCard {
                    MarkLegend()
                    val colours = Mark.entries.associateWith { markColor(it) }
                    VerseText(s.verses, 36, { colours.getValue(s.mark(it)) }) { word -> scope.launch { detail = viewModel.detail(word) } }
                }
                Text("Tap a word to see its parts or change its colour.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    WordDetailSheet(detail, { detail = null }, viewModel::mark, viewModel::remove, onVerse)
}

@Composable
private fun Ranges(s: PassageState, onRange: (Int, Int) -> Unit) {
    Text("Choose the verses to work on.", Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    RowGroup {
        s.ranges.forEachIndexed { i, r ->
            if (i > 0) Hairline()
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onRange(r.from, r.to) }.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (r.from == r.to) "Verse ${r.from}" else "Verses ${r.from} to ${r.to}", style = MaterialTheme.typography.titleMedium)
                    Bar(r.understoodPercent / 100f, height = 7.dp)
                }
                Text("${r.understoodPercent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Chevron()
            }
        }
    }
}

/** The sheet for a word tapped in a passage or while reading. */
@Composable
internal fun WordDetailSheet(
    detail: WordDetail?, close: () -> Unit, mark: suspend (WordDetail, Mark) -> Unit, remove: suspend (WordDetail) -> Unit,
    onVerse: (Int, Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    if (detail != null) ModalBottomSheet(onDismissRequest = close, containerColor = MaterialTheme.colorScheme.surface) {
        WordSheet(
            detail,
            onMark = { scope.launch { mark(detail, it); close() } },
            onRemove = { scope.launch { remove(detail); close() } },
            onVerse = { close(); onVerse(detail.word.surah, detail.word.ayah) }
        )
    }
}

/** One word at a time: know, not sure or new. The app has already guessed, and the user corrects it. */
@Composable
fun SortScreen(surah: Int, from: Int, to: Int, onBack: () -> Unit, onStudy: () -> Unit, viewModel: SortViewModel = viewModel()) {
    LaunchedEffect(Unit) { viewModel.open(surah, from, to) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = state
    SubPage("Sort words", onBack, actions = {
        if (s != null && !s.finished) Text("${s.index + 1} of ${s.words.size}", Modifier.padding(end = 18.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }, bottomBar = {
        val word = s?.current
        if (s != null && word != null) BottomButtons {
            MarkButtons(s.marks[word.cardKey], viewModel::choose)
            SoftButton("Keep these colours and finish", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant,
                ink = MaterialTheme.colorScheme.onSurface, onClick = viewModel::keepRest)
        } else if (s != null) BottomButtons {
            PrimaryButton("Start studying", icon = Icons.Rounded.PlayArrow) { viewModel.save(onStudy) }
            SoftButton("Done", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant,
                ink = MaterialTheme.colorScheme.onSurface) { viewModel.save(onBack) }
        }
    }) { padding ->
        val word = s?.current
        when {
            s == null -> Unit
            word == null -> SubPageBody(padding) {
                Message(Icons.Rounded.CheckCircle, "All sorted", "New words will come up often. Words you know will come up from time to time.")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Mark.entries.reversed().forEach { Count(s.count(it), it, Modifier.weight(1f)) }
                }
            }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SortedVerses(s, Modifier.weight(1f), viewModel::goTo)
                AppCard(onClick = if (s.showMeaning) null else viewModel::showMeaning) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        JoinedWord(word, 54.sp)
                        if (s.showMeaning) Text(word.meaning, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.primary)
                        else Text("Tap to see the meaning", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SortedVerses(s: SortState, modifier: Modifier, onWord: (QuranWord) -> Unit) {
    val scroll = rememberScrollState()
    val current = s.current?.cardKey
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surface).verticalScroll(scroll).padding(12.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                s.verses.forEach { verse ->
                    verse.words.forEach { w ->
                        SortedWord(w.text, s.marks.getValue(w.cardKey), w.cardKey == current, first = s.current?.id == w.id) { onWord(w) }
                    }
                    ArabicText(verseMarker(verse.ayah.number), Modifier.padding(horizontal = 4.dp), 28.sp, MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SortedWord(text: String, mark: Mark, current: Boolean, first: Boolean, onClick: () -> Unit) {
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(first) { if (first) view.bringIntoView() }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.bringIntoViewRequester(view).padding(1.dp).clip(shape).background(if (current) markBack(mark) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 7.dp)
    ) { ArabicText(text, size = 32.sp, color = markColor(mark)) }
}

@Composable
private fun Count(number: Int, mark: Mark, modifier: Modifier) = Column(
    modifier.background(markBack(mark), RoundedCornerShape(22.dp)).padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally
) {
    Text("$number", style = MaterialTheme.typography.headlineMedium, color = markColor(mark))
    Text(mark.label, style = MaterialTheme.typography.labelLarge, color = markColor(mark))
}
