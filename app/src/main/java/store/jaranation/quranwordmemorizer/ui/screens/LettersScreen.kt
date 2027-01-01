package store.jaranation.quranwordmemorizer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.Chevron
import store.jaranation.quranwordmemorizer.ui.components.GroupLabel
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.JoinedWord
import store.jaranation.quranwordmemorizer.ui.components.KnewItButtons
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.markColor
import store.jaranation.quranwordmemorizer.ui.viewmodels.LettersLesson
import store.jaranation.quranwordmemorizer.ui.viewmodels.LettersRow
import store.jaranation.quranwordmemorizer.ui.viewmodels.LettersViewModel

private val PLACES = listOf("front" to "Joined to the front", "end" to "Joined to the end", "doer" to "Who is doing it")

/** The letters that join to other words, as a list and as a short lesson. */
@Composable
fun LettersScreen(onBack: () -> Unit, viewModel: LettersViewModel = viewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val lesson by viewModel.lesson.collectAsStateWithLifecycle()
    val l = lesson
    if (l == null) LettersList(rows, onBack, viewModel::start) else {
        BackHandler(onBack = viewModel::close)
        LettersLessonScreen(l, rows, viewModel)
    }
}

@Composable
private fun LettersList(rows: List<LettersRow>, onBack: () -> Unit, onStart: (LettersRow?) -> Unit) {
    val met = rows.count { it.mark != null }
    SubPage("Joined letters", onBack, bottomBar = {
        if (rows.isNotEmpty()) BottomButtons {
            PrimaryButton(if (met == 0) "Start" else if (met < rows.size) "Next letters" else "Practise again", icon = Icons.Rounded.PlayArrow) { onStart(null) }
        }
    }) { padding ->
        SubPageBody(padding) {
            Text("Small letters join to a word and change its meaning. Learn these and long words come apart.",
                Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (rows.isNotEmpty()) PLACES.forEach { (place, title) ->
                val group = rows.filter { it.letters.place == place }
                GroupLabel(title)
                RowGroup {
                    group.forEachIndexed { i, r ->
                        if (i > 0) Hairline()
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { onStart(r) }.padding(start = 20.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(r.letters.meaning, style = MaterialTheme.typography.titleMedium)
                                if (r.mark != null) Text(if (r.mark == Mark.KNOWN) "Known" else "Learning",
                                    style = MaterialTheme.typography.labelMedium, color = markColor(r.mark))
                            }
                            ArabicText(r.letters.arabic, size = 34.sp, color = MaterialTheme.colorScheme.primary)
                            Chevron()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LettersLessonScreen(l: LettersLesson, rows: List<LettersRow>, viewModel: LettersViewModel) {
    val step = l.step
    SubPage("Joined letters", viewModel::close, bottomBar = {
        BottomButtons {
            when {
                step == null -> {
                    if (rows.any { it.mark == null }) PrimaryButton("Next letters", icon = Icons.Rounded.ArrowForward) { viewModel.start() }
                    SoftButton("See the list", Modifier.fillMaxWidth(), onClick = viewModel::close)
                }
                !step.asking -> PrimaryButton("Got it", icon = Icons.Rounded.Check, onClick = viewModel::gotIt)
                l.revealed -> KnewItButtons(viewModel::answer)
                else -> PrimaryButton("Check", icon = Icons.Rounded.Visibility, onClick = viewModel::reveal)
            }
        }
    }) { padding ->
        SubPageBody(padding) {
            if (step == null) Message(Icons.Rounded.CheckCircle, "Well done", "These letters will also come up in your practice.") else {
                SessionProgress(l.finished, l.total)
                if (step.asking) LettersQuestion(step.row, l.revealed) else LettersCard(step.row)
            }
        }
    }
}

@Composable
private fun LettersCard(row: LettersRow) {
    AppCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ArabicText(row.letters.arabic, size = 72.sp, color = MaterialTheme.colorScheme.primary)
            Text(row.letters.meaning, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(row.letters.note, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    GroupLabel("From the Quran")
    RowGroup {
        // The last one is kept for the question.
        row.examples.dropLast(1).forEachIndexed { i, w ->
            if (i > 0) Hairline()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(w.meaning, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                JoinedWord(w, 38.sp, only = row.letters.key)
            }
        }
    }
}

@Composable
private fun LettersQuestion(row: LettersRow, revealed: Boolean) {
    val word = row.examples.last()
    AppCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("What do the green letters add?", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            JoinedWord(word, 72.sp, only = row.letters.key)
            if (revealed) {
                Text(row.letters.meaning, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                Text("The whole word: ${word.meaning}", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
        }
    }
}
