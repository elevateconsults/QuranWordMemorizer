package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.learn.Step
import store.jaranation.quranwordmemorizer.learn.cardKey
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.GroupLabel
import store.jaranation.quranwordmemorizer.ui.components.KnewItButtons
import store.jaranation.quranwordmemorizer.ui.components.MeetButtons
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.PartsRow
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.WordsInOrder
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.viewmodels.LessonState
import store.jaranation.quranwordmemorizer.ui.viewmodels.LessonViewModel

/** Meet the new words of a few verses, recall them, then join them into phrases and the whole verse. */
@Composable
fun LessonScreen(surah: Int, from: Int, to: Int, onBack: () -> Unit, viewModel: LessonViewModel = viewModel()) {
    LaunchedEffect(Unit) { viewModel.open(surah, from, to) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val s = state
    SubPage(s?.title.orEmpty(), onBack, bottomBar = {
        when {
            s == null -> Unit
            s.done -> BottomButtons {
                PrimaryButton(if (s.part + 1 < s.parts) "Next verses" else "Start from the beginning", icon = Icons.Rounded.ArrowForward, onClick = viewModel::nextPart)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoftButton("Again", Modifier.weight(1f), Icons.Rounded.Replay, onClick = viewModel::again)
                    SoftButton("Done", Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant,
                        ink = MaterialTheme.colorScheme.onSurface, onClick = onBack)
                }
            }
            s.step is Step.Meet -> BottomButtons { MeetButtons(viewModel::alreadyKnow, viewModel::gotIt) }
            s.revealed -> BottomButtons { KnewItButtons(viewModel::answer) }
            else -> BottomButtons { PrimaryButton("Check", icon = Icons.Rounded.Visibility, onClick = viewModel::reveal) }
        }
    }) { padding ->
        when {
            s == null -> Unit
            s.done -> SubPageBody(padding) { LessonSummary(s) }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SessionProgress(s.finished, s.total)
                AnimatedContent(
                    s, Modifier.weight(1f), contentKey = { it.turn },
                    transitionSpec = { slideInHorizontally { it / 3 } + fadeIn() togetherWith fadeOut() }, label = "step"
                ) { shown -> StepView(shown, settings?.translation ?: Translation.ROWWAD) }
            }
        }
    }
}

@Composable
private fun StepView(s: LessonState, translation: Translation) {
    val meeting = s.meeting
    val step = s.step
    if (step is Step.Meet) {
        if (meeting != null) IntroductionView(meeting, translation)
    } else if (step != null) Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(30.dp))
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(
            when (step) {
                is Step.Recall -> "This word"
                is Step.Phrase -> "These words together"
                is Step.Whole -> if (step.complete) "The whole verse" else "This part of the verse"
                is Step.Meet -> ""
            }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary
        )
        if (step is Step.Recall) {
            ArabicText(step.word.text, size = 68.sp)
            if (s.revealed) {
                Text(step.word.meaning, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(18.dp))
                if (step.word.partList.isNotEmpty()) PartsRow(step.word)
            }
        } else {
            Spacer(Modifier.height(8.dp))
            WordsInOrder(step.words, s.revealed) { s.marks[it.cardKey] ?: Mark.NEW }
            val verse = s.verse
            if (s.revealed && verse != null && step is Step.Whole && step.complete) {
                Spacer(Modifier.height(10.dp))
                TranslatedVerse(verse, translation)
            }
        }
        if (!s.revealed) Text("Say what it means, then check.", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LessonSummary(s: LessonState) {
    Message(
        Icons.Rounded.CheckCircle, "${s.title} done",
        when {
            s.missed.isNotEmpty() -> "The words you missed will come up again today."
            s.studied.isNotEmpty() -> "You met ${plural(s.studied.size, "new word")}. They will come up often now."
            else -> "You went through every word."
        }
    )
    val list = s.missed.ifEmpty { s.studied }
    if (list.isNotEmpty()) {
        GroupLabel(if (s.missed.isNotEmpty()) "Look at these again" else "New today")
        MeaningList(list.map { it.text to it.meaning })
    }
}
