package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel

@Composable
fun ReadScreen(modifier: Modifier, viewModel: OverviewViewModel, onRead: (Int) -> Unit) {
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle(emptyList())
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(modifier) {
        Text("Read", Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        TabRow(tab) {
            listOf("Surahs", "Juz", "Bookmarks").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        when (tab) {
            0 -> {
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    placeholder = { Text("Find a surah or page number") }, singleLine = true
                )
                LazyColumn {
                    val page = query.trim().toIntOrNull()?.takeIf { it in 1..604 }
                    if (page != null) item { Line("Go to page $page", "") { onRead(page) } }
                    items(surahs.filter { it.matches(query) }, key = { it.id }) { s -> SurahRow(s) { onRead(s.startPage) } }
                }
            }
            1 -> LazyColumn {
                items((1..30).toList()) { juz ->
                    Line("Juz $juz", "") { scope.launch { onRead(viewModel.juzStart(juz)) } }
                }
            }
            else -> if (bookmarks.isEmpty()) {
                Text("No bookmarks yet. Tap the bookmark while reading to save a page.", Modifier.padding(20.dp))
            } else LazyColumn {
                items(bookmarks, key = { it.page }) { b ->
                    val surah = surahs.lastOrNull { it.startPage <= b.page }?.name.orEmpty()
                    Line("Page ${b.page}", surah) { onRead(b.page) }
                }
            }
        }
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
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${surah.id}", Modifier.width(40.dp), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium)
        Column(Modifier.weight(1f)) {
            Text(surah.name, style = MaterialTheme.typography.titleMedium)
            Text("${surah.meaning} · ${surah.ayahCount} verses", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ArabicText(surah.nameArabic, size = 24.sp)
    }
    Divider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Line(title: String, detail: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (detail.isNotEmpty()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Divider(color = MaterialTheme.colorScheme.outlineVariant)
}
