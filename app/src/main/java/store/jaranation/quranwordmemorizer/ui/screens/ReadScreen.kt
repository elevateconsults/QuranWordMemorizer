package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.NavRow
import store.jaranation.quranwordmemorizer.ui.components.PageHeading
import store.jaranation.quranwordmemorizer.ui.components.SearchField
import store.jaranation.quranwordmemorizer.ui.components.Segmented
import store.jaranation.quranwordmemorizer.ui.components.StarNumber
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

@Composable
fun ReadScreen(modifier: Modifier, viewModel: OverviewViewModel, onRead: (Int) -> Unit) {
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle(emptyList())
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(modifier) {
        Column(Modifier.padding(horizontal = 18.dp).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageHeading("Read")
            Segmented(listOf(0 to "Surahs", 1 to "Juz", 2 to "Bookmarks"), tab) { tab = it }
            if (tab == 0) SearchField(query, { query = it }, "Find a surah or page number")
        }
        val list = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp)
        when {
            tab == 0 -> LazyColumn(contentPadding = list) {
                val shown = surahs.filter { it.matches(query) }
                val page = query.trim().toIntOrNull()?.takeIf { it in 1..604 }
                val last = overview?.settings?.lastPage
                if (page != null) item { Joined(0, 1, 12) { NavRow(Icons.Rounded.AutoStories, Accent.GOLD, "Go to page $page", "") { onRead(page) } } }
                else if (query.isBlank() && last != null) item {
                    val name = surahs.lastOrNull { it.startPage <= last }?.name.orEmpty()
                    Joined(0, 1, 12) { NavRow(Icons.Rounded.AutoStories, Accent.GOLD, "Continue reading", "$name, page $last") { onRead(last) } }
                }
                itemsIndexed(shown, key = { _, s -> s.id }) { i, s -> Joined(i, shown.size) { SurahRow(s) { onRead(s.startPage) } } }
            }
            tab == 1 -> LazyColumn(contentPadding = list) {
                itemsIndexed((1..30).toList()) { i, juz ->
                    Joined(i, 30) { NavRow(Icons.Rounded.Layers, Accent.GREEN, "Juz $juz", "") { scope.launch { onRead(viewModel.juzStart(juz)) } } }
                }
            }
            bookmarks.isEmpty() -> Message(Icons.Rounded.BookmarkBorder, "No bookmarks yet", "Tap the bookmark while reading to save a page.")
            else -> LazyColumn(contentPadding = list) {
                itemsIndexed(bookmarks, key = { _, b -> b.page }) { i, b ->
                    val surah = surahs.lastOrNull { it.startPage <= b.page }?.name.orEmpty()
                    Joined(i, bookmarks.size) { NavRow(Icons.Rounded.Bookmark, Accent.GOLD, "Page ${b.page}", surah) { onRead(b.page) } }
                }
            }
        }
    }
}

/** Gives rows in a long list the look of one joined card. */
@Composable
internal fun Joined(index: Int, count: Int, gapBelow: Int = 0, content: @Composable () -> Unit) {
    val top = if (index == 0) 26.dp else 0.dp
    val bottom = if (index == count - 1) 26.dp else 0.dp
    Column(
        Modifier.padding(bottom = gapBelow.dp).clip(RoundedCornerShape(top, top, bottom, bottom)).background(MaterialTheme.colorScheme.surface)
    ) {
        if (index > 0) Hairline(72.dp)
        content()
    }
}

private fun simple(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

internal fun Surah.matches(query: String): Boolean {
    val q = simple(query)
    return q.isEmpty() || simple(name).contains(q) || simple(meaning).contains(q) ||
        nameArabic.contains(query.trim()) || id.toString() == q
}

@Composable
internal fun SurahRow(surah: Surah, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(start = 14.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StarNumber(surah.id)
        Column(Modifier.weight(1f)) {
            Text(surah.name, style = MaterialTheme.typography.titleMedium)
            Text("${surah.meaning}, ${surah.ayahCount} verses", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ArabicText(surah.nameArabic, size = 28.sp)
    }
}
