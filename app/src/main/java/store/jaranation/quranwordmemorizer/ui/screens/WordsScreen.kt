package store.jaranation.quranwordmemorizer.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.JoinedWord
import store.jaranation.quranwordmemorizer.ui.components.MarkButtons
import store.jaranation.quranwordmemorizer.ui.components.MarkLabel
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.PartsRow
import store.jaranation.quranwordmemorizer.ui.components.RoundButton
import store.jaranation.quranwordmemorizer.ui.components.SearchField
import store.jaranation.quranwordmemorizer.ui.components.Segmented
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.viewmodels.FoundGroup
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordDetail
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordRow
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordsViewModel

/**
 * The core words, the user's list, and search. [pasted] is text sent from another app; [typing] opens the
 * keyboard straight away.
 */
@Composable
fun WordsScreen(
    pasted: String?, typing: Boolean, onBack: () -> Unit, onQuiz: (QuizSource) -> Unit, onVerse: (Int, Int) -> Unit,
    viewModel: WordsViewModel = viewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()
    var mine by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<WordDetail?>(null) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!started) {
            if (pasted != null) viewModel.query.value = pasted else if (typing) field.requestFocus()
            started = true
        }
    }
    val open: (WordRow) -> Unit = { row ->
        focus.clearFocus()
        scope.launch { detail = viewModel.detail(row) }
    }

    SubPage("Words", onBack) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(
                query, { viewModel.query.value = it }, "Arabic or English",
                Modifier.padding(horizontal = 18.dp, vertical = 8.dp).focusRequester(field), textSize = 19.sp
            ) {
                SoftButton("Paste", icon = Icons.Rounded.ContentPaste) {
                    val text = clipboard.getText()?.text?.take(MAX_PASTE)
                    if (text.isNullOrBlank()) Toast.makeText(context, "Copy a word first, then tap Paste", Toast.LENGTH_SHORT).show()
                    else viewModel.query.value = text
                }
            }
            val l = lists
            when {
                query.isNotBlank() -> Results(found, open, viewModel)
                l != null -> {
                    Segmented(
                        listOf(false to "Core ${QuranDatabase.CORE_WORDS}", true to "My words (${l.mine.size})"), mine,
                        Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                    ) { mine = it }
                    LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                        if (!mine) item {
                            Column(Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Most frequent first. ${l.coreStarted} met, ${l.coreKnown} known. Tap a word to see more, or + to learn it next.",
                                    Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                SoftButton("Quiz me on the words I\u2019ve met", Modifier.fillMaxWidth(), Icons.Rounded.Bolt, onClick = { onQuiz(QuizSource.CORE) })
                            }
                        }
                        if (mine && l.mine.isEmpty()) item {
                            Message(Icons.Rounded.Style, "No words yet", "Words appear here once you practise them or add them while reading.")
                        }
                        if (mine && l.mine.any { it.status != null && it.status != Mark.NEW }) item {
                            Column(Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("New words come a few a day. Every word you have met can come up in practice and reminders.",
                                    Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                SoftButton("Quiz me on my words", Modifier.fillMaxWidth(), Icons.Rounded.Bolt) { onQuiz(QuizSource.PRACTICE) }
                            }
                        }
                        rows(if (mine) l.mine else l.core, open, viewModel)
                    }
                }
            }
        }
    }

    WordDetailSheet(detail, { detail = null }, { d, mark -> viewModel.mark(d, mark) }, { d -> d.card?.let { viewModel.remove(it.key) } }, onVerse)
}

private const val MAX_PASTE = 2000

/** Rows that look like one joined card even in a list of hundreds. */
private fun LazyListScope.rows(words: List<WordRow>, open: (WordRow) -> Unit, viewModel: WordsViewModel) {
    itemsIndexed(words, key = { _, w -> w.key }) { i, w ->
        val shape = RoundedCornerShape(
            topStart = if (i == 0) 26.dp else 0.dp, topEnd = if (i == 0) 26.dp else 0.dp,
            bottomStart = if (i == words.lastIndex) 26.dp else 0.dp, bottomEnd = if (i == words.lastIndex) 26.dp else 0.dp
        )
        Column(Modifier.clip(shape).background(MaterialTheme.colorScheme.surface)) {
            if (i > 0) Hairline()
            WordLine(w, { open(w) }, { viewModel.add(w) }, { viewModel.remove(w.key) })
        }
    }
}

@Composable
private fun WordLine(w: WordRow, onOpen: () -> Unit, onAdd: () -> Unit, onRemove: () -> Unit) {
    val tap = if (w.lemmaId == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onOpen)
    Row(
        Modifier.fillMaxWidth().then(tap).padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(w.meaning, style = MaterialTheme.typography.titleMedium)
            if (w.status != null) MarkLabel(w.status)
        }
        ArabicText(w.arabic, size = 34.sp)
        when {
            w.lemmaId == null -> RoundButton(Icons.Rounded.DeleteOutline, "Remove ${w.meaning}", color = MaterialTheme.colorScheme.surfaceVariant, onClick = onRemove)
            w.status == null -> RoundButton(Icons.Rounded.Add, "Add ${w.meaning}", tint = MaterialTheme.colorScheme.primary,
                color = MaterialTheme.colorScheme.primaryContainer, onClick = onAdd)
            else -> Spacer(Modifier.size(44.dp))
        }
    }
}

@Composable
private fun Results(groups: List<FoundGroup>?, open: (WordRow) -> Unit, viewModel: WordsViewModel) {
    val all = groups.orEmpty().flatMap { it.rows }.distinctBy { it.key }
    val missing = groups.orEmpty().filter { it.rows.isEmpty() }.map { it.query }
    val addable = all.filter { it.status == null }
    LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
        if (groups != null && all.isEmpty()) item {
            Message(Icons.Rounded.SearchOff, "Not found in the Quran",
                "Check the spelling, or try the word without extra letters joined to the start or end.")
        }
        // Several words were pasted, such as a verse.
        if (groups.orEmpty().size > 1 && addable.isNotEmpty()) item {
            SoftButton("Add all ${addable.size} to my practice", Modifier.fillMaxWidth().padding(bottom = 14.dp), Icons.Rounded.Add) {
                viewModel.addAll(addable)
            }
        }
        rows(all, open, viewModel)
        if (all.isNotEmpty() && missing.isNotEmpty()) item {
            Text("Not found in the Quran: ${missing.joinToString("، ")}", Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Everything about one word. */
@Composable
internal fun WordSheet(d: WordDetail, onMark: (Mark) -> Unit, onRemove: () -> Unit, onVerse: () -> Unit) {
    val asBaseWord = d.asBaseWord
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (asBaseWord) ArabicText(d.lemma.text, size = 60.sp) else JoinedWord(d.word, 60.sp)
        Text(if (asBaseWord) d.lemma.meaning else d.word.meaning, style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
        if (!asBaseWord) Text(d.word.transliteration, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!asBaseWord && d.word.partList.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            PartsRow(d.word)
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (asBaseWord) Fact("In the verse", d.word.text, d.word.meaning, Modifier.weight(1f))
            else Fact("Base word", d.lemma.text, d.lemma.meaning, Modifier.weight(1f))
            if (d.lemma.root.isNotBlank()) Fact("Root letters", d.lemma.root, "", Modifier.weight(1f))
        }
        Text("How well do you know it?", style = MaterialTheme.typography.titleMedium)
        MarkButtons(d.mark, onMark)
        Spacer(Modifier.height(4.dp))
        SoftButton("Practise this verse", Modifier.fillMaxWidth(), Icons.Rounded.FormatQuote, onClick = onVerse)
        if (d.card != null) SoftButton("Remove from my practice", Modifier.fillMaxWidth(), Icons.Rounded.DeleteOutline,
            color = MaterialTheme.colorScheme.surfaceVariant, ink = MaterialTheme.colorScheme.onSurface, onClick = onRemove)
        Text("${d.reference}. This base word appears ${plural(d.lemma.frequency, "time")} in the Quran.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Fact(label: String, arabic: String, meaning: String, modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().background(MaterialTheme.colorScheme.background, RoundedCornerShape(18.dp)).padding(horizontal = 10.dp).padding(top = 10.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ArabicText(arabic, size = 28.sp)
        if (meaning.isNotEmpty()) Text(meaning, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}
