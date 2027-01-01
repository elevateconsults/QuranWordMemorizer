package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.preferences.ReaderMode
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.verseMarker
import store.jaranation.quranwordmemorizer.ui.components.arabicStyle
import store.jaranation.quranwordmemorizer.ui.viewmodels.PageSection
import store.jaranation.quranwordmemorizer.ui.viewmodels.ReaderViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.Verse
import store.jaranation.quranwordmemorizer.ui.viewmodels.WordDetail

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(startPage: Int, onBack: () -> Unit, viewModel: ReaderViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bookmarked by viewModel.bookmarked.collectAsStateWithLifecycle()
    val pager = rememberPagerState(initialPage = startPage.coerceIn(1, QuranDatabase.PAGES) - 1) { QuranDatabase.PAGES }
    val page = pager.currentPage + 1
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<WordDetail?>(null) }

    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { viewModel.showPage(it + 1) } }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.track() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Page $page") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = { viewModel.resize(-2) }) { Icon(Icons.Filled.TextDecrease, "Smaller text") }
                    IconButton(onClick = { viewModel.resize(2) }) { Icon(Icons.Filled.TextIncrease, "Larger text") }
                    IconButton(onClick = { viewModel.toggleBookmark(page) }) {
                        if (page in bookmarked) Icon(Icons.Filled.Bookmark, "Remove bookmark")
                        else Icon(Icons.Filled.BookmarkBorder, "Bookmark this page")
                    }
                }
            )
        }
    ) { padding ->
        val s = settings ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ReaderMode.ARABIC to "Arabic", ReaderMode.BOTH to "With translation",
                    ReaderMode.TRANSLATION to "Translation"
                ).forEach { (mode, label) ->
                    FilterChip(s.readerMode == mode, { viewModel.setMode(mode) }, { Text(label) })
                }
            }
            if (s.readerMode != ReaderMode.ARABIC) {
                Row(
                    Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Translation by", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Translation.entries.forEach { t ->
                        FilterChip(s.translation == t, { viewModel.setTranslation(t) }, { Text(t.label) })
                    }
                }
            }
            // Like a printed mushaf, the next page is to the left.
            HorizontalPager(pager, Modifier.fillMaxSize(), reverseLayout = true) { index ->
                val sections by produceState<List<PageSection>>(emptyList(), index) { value = viewModel.page(index + 1) }
                val scroll = rememberScrollState()
                LaunchedEffect(scroll.value) { viewModel.touch() }
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp)) {
                    sections.forEach { section ->
                        Section(section, s.readerMode, s.translation, s.arabicSize) { word ->
                            viewModel.touch()
                            scope.launch { detail = viewModel.detail(word) }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }

    detail?.let { d ->
        ModalBottomSheet(onDismissRequest = { detail = null }) {
            WordSheet(d) {
                scope.launch {
                    viewModel.learn(d.word)
                    detail = d.copy(learning = true)
                }
            }
        }
    }
}

@Composable
private fun Section(
    section: PageSection, mode: ReaderMode, translation: Translation, size: Int, onWord: (QuranWord) -> Unit
) {
    val first = section.verses.first()
    if (first.startsSurah) Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (mode != ReaderMode.TRANSLATION) {
            ArabicText("سُورَةُ " + section.surah.nameArabic, size = 30.sp, color = MaterialTheme.colorScheme.primary)
        }
        Text("${section.surah.name} · ${section.surah.meaning}", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        if (section.basmalah != null && mode != ReaderMode.TRANSLATION) ArabicText(section.basmalah, size = size.sp)
    }
    when (mode) {
        ReaderMode.ARABIC -> VerseText(section.verses, size, onWord)
        ReaderMode.BOTH -> section.verses.forEach { v ->
            VerseText(listOf(v), size, onWord)
            TranslatedVerse(v, translation)
        }
        ReaderMode.TRANSLATION -> section.verses.forEach { TranslatedVerse(it, translation) }
    }
}

private val NOTE_NUMBER = Regex("""\[(\d+)]""")

/** The verse in English. Rowwad's small numbers are footnotes: tapping the verse opens and closes them. */
@Composable
private fun TranslatedVerse(verse: Verse, translation: Translation) {
    val rowwad = translation == Translation.ROWWAD
    val notes = if (rowwad) verse.ayah.rowwadNotes else ""
    var open by rememberSaveable(verse.ayah.id, translation) { mutableStateOf(false) }
    val numbers = MaterialTheme.colorScheme.primary
    val text = remember(verse, translation, numbers) {
        buildAnnotatedString {
            append("${verse.ayah.number}. ")
            val source = if (rowwad) verse.ayah.rowwad else verse.ayah.itani
            var from = 0
            if (rowwad) NOTE_NUMBER.findAll(source).forEach { note ->
                append(source.substring(from, note.range.first))
                withStyle(SpanStyle(numbers, fontSize = 0.7.em, baselineShift = BaselineShift.Superscript)) {
                    append(note.groupValues[1])
                }
                from = note.range.last + 1
            }
            append(source.substring(from))
        }
    }
    val tap = if (notes.isEmpty()) Modifier else {
        Modifier.clickable(onClickLabel = if (open) "Hide notes" else "Show notes") { open = !open }
    }
    Column(Modifier.fillMaxWidth().then(tap).padding(top = 4.dp, bottom = 16.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        if (open) Text(
            notes.replace(NOTE_NUMBER, "$1."), Modifier.padding(start = 16.dp, top = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The text of some verses, and which characters belong to which word. */
internal fun verseText(verses: List<Verse>, markColor: Color): Pair<AnnotatedString, List<Pair<IntRange, QuranWord>>> {
    val ranges = mutableListOf<Pair<IntRange, QuranWord>>()
    val text = buildAnnotatedString {
        verses.forEachIndexed { i, verse ->
            if (i > 0) append(" ")
            verse.words.forEach { word ->
                append(word.beforeMark)
                val start = length
                append(word.text)
                append(word.afterMark)
                ranges += (start until length) to word
                // Keeps the verse marker on the same line as the last word.
                append(if (word === verse.words.last()) "\u00A0" else " ")
            }
            withStyle(SpanStyle(color = markColor)) { append(verseMarker(verse.ayah.number)) }
        }
    }
    return text to ranges
}

@Composable
private fun VerseText(verses: List<Verse>, size: Int, onWord: (QuranWord) -> Unit) {
    val marks = MaterialTheme.colorScheme.primary
    val (text, ranges) = remember(verses, marks) { verseText(verses, marks) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        Modifier.fillMaxWidth().pointerInput(ranges) {
            detectTapGestures { position ->
                val offset = layout?.getOffsetForPosition(position) ?: return@detectTapGestures
                ranges.firstOrNull { offset in it.first }?.let { onWord(it.second) }
            }
        },
        style = arabicStyle(size.sp, TextAlign.Justify),
        onTextLayout = { layout = it }
    )
}

@Composable
internal fun WordSheet(d: WordDetail, onLearn: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ArabicText(d.word.text, size = 48.sp)
        Text(d.word.meaning, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(d.word.transliteration, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Fact("Base word", d.lemma.text)
            if (d.lemma.root.isNotBlank()) Fact("Root", d.lemma.root)
        }
        Text("${d.reference}. This base word appears ${d.lemma.frequency} times in the Quran.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onLearn, enabled = !d.learning) {
            Text(if (d.learning) "In your practice" else "Add to my practice")
        }
    }
}

@Composable
private fun Fact(label: String, arabic: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        ArabicText(arabic, size = 26.sp)
    }
}
