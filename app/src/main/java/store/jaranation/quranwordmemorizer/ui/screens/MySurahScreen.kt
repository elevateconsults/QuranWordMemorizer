package store.jaranation.quranwordmemorizer.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import store.jaranation.quranwordmemorizer.data.local.Passage
import store.jaranation.quranwordmemorizer.data.quran.Surah
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.CardHeader
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.RoundButton
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.SwitchRow
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.PassageRow

private val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

internal fun timeLabel(minute: Int) = LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))

internal fun reminderLabel(p: Passage): String? = if (!p.remind || p.days == 0) null else {
    val days = DAYS.filterIndexed { i, _ -> p.days and (1 shl i) != 0 }
    (if (days.size == 7) "Every day" else days.joinToString(", ")) + " at " + timeLabel(p.minute)
}

/** Surahs the user comes back to. Each opens with one tap to read or study. */
@Composable
internal fun MySurahsCard(
    rows: List<PassageRow>, onRead: (Int) -> Unit, onOpen: (Passage) -> Unit, onStudy: (Passage) -> Unit, onEdit: (Int) -> Unit
) {
    AppCard {
        CardHeader(Icons.Rounded.MenuBook, Accent.GOLD, "My surahs", "Read or study with one tap") {
            RoundButton(Icons.Rounded.Add, "Add a surah", tint = MaterialTheme.colorScheme.primary,
                color = MaterialTheme.colorScheme.primaryContainer) { onEdit(0) }
        }
        rows.forEach { r ->
            Hairline(0.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onOpen(r.passage) }) {
                    Text(r.surah.name, style = MaterialTheme.typography.titleMedium)
                    Text(r.verses, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val reminder = reminderLabel(r.passage)
                    if (reminder != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Notifications, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(reminder, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                }
                RoundButton(Icons.Rounded.Edit, "Change ${r.surah.name}", color = Color.Transparent,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant) { onEdit(r.passage.id) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Read", Modifier.weight(1f).semantics { contentDescription = "Read ${r.surah.name}" }, Icons.Rounded.AutoStories) { onRead(r.page) }
                SoftButton("Study", Modifier.weight(1f).semantics { contentDescription = "Study ${r.surah.name}" }, Icons.Rounded.School,
                    color = MaterialTheme.colorScheme.surfaceVariant, ink = MaterialTheme.colorScheme.onSurface) { onStudy(r.passage) }
            }
        }
    }
}

/** Add or change one of My surahs. [id] 0 adds a new one. */
@Composable
fun PassageEditScreen(id: Int, viewModel: OverviewViewModel, onBack: () -> Unit) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val surahs by viewModel.surahs.collectAsStateWithLifecycle()
    val o = overview
    if (o != null && surahs.isNotEmpty()) {
        // Kept from when the page opened, so saving or removing doesn't change it while it closes.
        val start = remember { o.passages.firstOrNull { it.passage.id == id }?.passage }
        PassageForm(start, surahs, viewModel, onBack)
    }
}

@Composable
private fun PassageForm(start: Passage?, surahs: List<Surah>, viewModel: OverviewViewModel, onBack: () -> Unit) {
    var surahId by rememberSaveable { mutableStateOf(start?.surah) }
    var from by rememberSaveable { mutableStateOf("${start?.from ?: 1}") }
    var to by rememberSaveable { mutableStateOf("${start?.to ?: 1}") }
    var remind by rememberSaveable { mutableStateOf(start?.remind ?: false) }
    var days by rememberSaveable { mutableStateOf(start?.days ?: Passage.EVERY_DAY) }
    var minute by rememberSaveable { mutableStateOf(start?.minute ?: (20 * 60)) }
    var choosing by rememberSaveable { mutableStateOf(start == null) }
    val surah = surahs.firstOrNull { it.id == surahId }
    val first = from.toIntOrNull()
    val last = to.toIntOrNull()
    val valid = surah != null && first != null && last != null && first in 1..last && last <= surah.ayahCount
    if (choosing) SurahChooser(surahs, { if (surah == null) onBack() else choosing = false }) {
        surahId = it.id
        from = "1"
        to = "${it.ayahCount}"
        choosing = false
    } else SubPage(if (start == null) "Add a surah" else "Change surah", onBack, bottomBar = {
        BottomButtons {
            PrimaryButton("Save", icon = Icons.Rounded.Check, enabled = valid) {
                viewModel.savePassage(Passage(start?.id ?: 0, surah!!.id, first!!, last!!, remind, days, minute))
                onBack()
            }
        }
    }) { padding ->
        SubPageBody(padding) {
            AppCard {
                CardHeader(Icons.Rounded.MenuBook, Accent.GOLD, surah?.name.orEmpty(), surah?.let { "${it.meaning}, ${it.ayahCount} verses" }.orEmpty())
                SoftButton("Choose another surah", Modifier.fillMaxWidth(), Icons.Rounded.SwapHoriz) { choosing = true }
                VerseFields(from, to, valid, surah, { from = it }, { to = it })
            }
            RowGroup {
                SwitchRow("Remind me to read it", if (remind) "Follows the pause switch" else "Off", remind) { remind = it }
                if (remind) {
                    Hairline()
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        DayButtons(days) { days = it }
                        val context = LocalContext.current
                        SoftButton("At ${timeLabel(minute)}", Modifier.fillMaxWidth(), Icons.Rounded.Schedule) {
                            TimePickerDialog(context, { _, h, m -> minute = h * 60 + m }, minute / 60, minute % 60, false).show()
                        }
                    }
                }
            }
            if (start != null) SoftButton("Remove from My surahs", Modifier.fillMaxWidth(), Icons.Rounded.DeleteOutline,
                color = MaterialTheme.colorScheme.surfaceVariant, ink = MaterialTheme.colorScheme.error) {
                viewModel.deletePassage(start.id)
                onBack()
            }
        }
    }
}

@Composable
private fun DayButtons(days: Int, onChange: (Int) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    DAYS.forEachIndexed { i, day ->
        val bit = 1 shl i
        val on = days and bit != 0
        Box(
            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                .toggleable(on, role = Role.Checkbox) { if (!on || days != bit) onChange(days xor bit) }.height(46.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(day, style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        }
    }
}
