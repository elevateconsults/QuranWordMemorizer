package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.SectionCard
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.RecallState
import store.jaranation.quranwordmemorizer.ui.viewmodels.RecallViewModel

@Composable
fun LearnScreen(
    modifier: Modifier,
    viewModel: OverviewViewModel,
    onRecall: () -> Unit,
    onChapter: () -> Unit,
    onQuiz: () -> Unit,
    onWordBank: () -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    Box(modifier) {
        TabPage("Learn") {
            val o = overview ?: return@TabPage
            WordsCard(o, onRecall)
            ChapterCard(o, onChapter)
            SectionCard(Modifier.clickable(onClick = onQuiz)) {
                Text("Quick quiz", style = MaterialTheme.typography.titleLarge)
                Text("Multiple choice from your word bank.")
            }
            SectionCard(Modifier.clickable(onClick = onWordBank)) {
                Text("Word bank", style = MaterialTheme.typography.titleLarge)
                Text("Browse the starter words and add your own. Words you add join your practice.")
            }
        }
    }
}

/** See a word, guess it, check, then say honestly whether you knew it. */
@Composable
fun RecallScreen(onBack: () -> Unit, viewModel: RecallViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SubPage("Practice", onBack, bottomBar = {
        if (state.card != null) Row(
            Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.revealed) {
                Button(onClick = viewModel::reveal, Modifier.weight(1f).height(56.dp)) { Text("Show meaning") }
            } else {
                OutlinedButton(onClick = { viewModel.answer(false) }, Modifier.weight(1f).height(56.dp)) { Text("Missed it") }
                Button(onClick = { viewModel.answer(true) }, Modifier.weight(1f).height(56.dp)) { Text("Knew it") }
            }
        }
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val card = state.card
            when {
                state.loading -> Unit
                card == null -> SessionSummary(state, onBack)
                else -> RecallCard(card, state)
            }
        }
    }
}

@Composable
private fun SessionSummary(state: RecallState, onBack: () -> Unit) {
    Spacer(Modifier.height(80.dp))
    Text(if (state.total == 0) "Nothing to practise right now" else "Practice complete",
        style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(12.dp))
    Text(
        when {
            state.total == 0 -> "Your words will return when it's time to recall them."
            state.missed == 0 -> "You knew ${plural(state.total, "word")} out of ${state.total} the first time."
            else -> "You knew ${state.firstTry} of ${state.total} the first time. " +
                "${plural(state.missed, "missed word")} will be back tomorrow."
        },
        textAlign = TextAlign.Center
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = onBack) { Text("Done") }
}

@Composable
private fun RecallCard(card: ReviewCard, state: RecallState) {
    LinearProgressIndicator(
        progress = state.finished / state.total.toFloat(), modifier = Modifier.fillMaxWidth(),
        trackColor = MaterialTheme.colorScheme.outlineVariant
    )
    Spacer(Modifier.height(8.dp))
    Text("${state.finished} of ${state.total} done", style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(56.dp))
    ArabicText(card.arabic, size = 60.sp)
    Spacer(Modifier.height(16.dp))
    if (state.revealed) {
        Text(card.meaning, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        if (card.transliteration.isNotBlank()) {
            Text(card.transliteration, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(24.dp))
        if (card.root.isNotBlank()) {
            Text("Root", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            ArabicText(card.root, size = 26.sp)
        }
    } else {
        Text("Say the meaning to yourself, then check.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (card.reference.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(card.reference, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
