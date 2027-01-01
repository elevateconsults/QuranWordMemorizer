package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.map
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.GroupLabel
import store.jaranation.quranwordmemorizer.ui.components.KnewItButtons
import store.jaranation.quranwordmemorizer.ui.components.MeetButtons
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.OptionButton
import store.jaranation.quranwordmemorizer.ui.components.PartsRow
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.Segmented
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.components.verseMarker
import store.jaranation.quranwordmemorizer.ui.viewmodels.VerseState
import store.jaranation.quranwordmemorizer.ui.viewmodels.VerseViewModel

/** A verse is answered word by word, and its meaning fills in underneath as you go. */
@Composable
fun VerseScreen(surah: Int?, verse: Int?, onBack: () -> Unit, viewModel: VerseViewModel = viewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.open(surah, verse) }
    SubPage(s.lesson?.title ?: "Verse practice", onBack, bottomBar = {
        if (s.picked != null) ContinueBar(s.picked != s.step?.answer) { viewModel.next() }
        else if (s.step != null) BottomButtons { StepButtons(s, viewModel) }
    }) { padding ->
        val lesson = s.lesson
        when {
            lesson == null -> Unit
            s.finished -> SubPageBody(padding) { VerseSummary(s, viewModel, onBack) }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SessionProgress(s.index, lesson.steps.size)
                if (s.index == 0 && s.picked == null && s.fromGoal) Segmented(
                    listOf(1 to "1 verse", 2 to "2 verses", 3 to "3 verses"), s.atOnce, onSelect = viewModel::setAtOnce
                )
                Column(
                    Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surface)
                        .verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) { VerseWords(s) }
                val step = s.step
                if (step != null && (!step.met || s.revealed)) AppCard {
                    Text(if (step.met) step.answer else "New: ${step.answer}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center, color = if (step.met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary)
                    if (step.word.partList.isNotEmpty()) PartsRow(step.word)
                } else if (step != null && s.choices) Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    step.options.forEach { o -> OptionButton(o, false, optionState(o, step.answer, s.picked)) { viewModel.answer(o) } }
                }
            }
        }
    }
}

/** New words are only shown. Words met before are recalled first, with choices for those who want them. */
@Composable
private fun StepButtons(s: VerseState, viewModel: VerseViewModel) {
    when {
        s.step?.met == false -> MeetButtons(viewModel::alreadyKnow, viewModel::gotIt)
        s.revealed -> KnewItButtons(viewModel::knew)
        s.choices -> DontKnowButton(true) { viewModel.answer(null) }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton("Show choices", Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant,
                ink = MaterialTheme.colorScheme.onSurface, onClick = viewModel::showChoices)
            PrimaryButton("Check", Modifier.weight(1f), Icons.Rounded.Visibility, onClick = viewModel::reveal)
        }
    }
}

@Composable
private fun VerseWords(s: VerseState) {
    val steps = s.lesson?.steps.orEmpty()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            steps.forEachIndexed { i, step ->
                WordCell(step.word.text, step.answer, current = i == s.index, passed = i < s.index, result = s.results.getOrNull(i))
                if (i == steps.lastIndex || steps[i + 1].word.ayah != step.word.ayah) {
                    ArabicText(verseMarker(step.word.ayah), Modifier.padding(horizontal = 4.dp), 30.sp, MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordCell(arabic: String, meaning: String, current: Boolean, passed: Boolean, result: Boolean?) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (current) colors.primaryContainer else Color.Transparent, label = "word")
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(current) { if (current) view.bringIntoView() }
    Column(
        Modifier.bringIntoViewRequester(view).padding(2.dp).background(back, RoundedCornerShape(16.dp))
            .padding(horizontal = 9.dp).padding(bottom = 6.dp).heightIn(min = 86.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ArabicText(
            arabic, size = 36.sp,
            color = if (current) colors.primary else if (!passed) colors.onSurfaceVariant else colors.onSurface
        )
        if (passed || result != null) Text(
            meaning, Modifier.widthIn(max = 130.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            color = when (result) { true -> colors.primary; false -> colors.error; null -> colors.tertiary }
        )
    }
}

@Composable
private fun VerseSummary(s: VerseState, viewModel: VerseViewModel, onBack: () -> Unit) {
    val right = s.results.count { it == true }
    val asked = s.results.count { it != null }
    val new = s.results.size - asked
    Message(
        Icons.Rounded.EmojiEvents, if (asked == 0) "Verses finished" else "$right of $asked correct",
        if (asked == 0) "You met ${plural(new, "new word")}. Go through it again to recall them."
        else if (s.missed.isEmpty() && new > 0) "And you met ${plural(new, "new word")}."
        else if (s.missed.isEmpty()) "You understood every word of ${s.lesson?.title}."
        else "${s.lesson?.title}, with ${plural(s.missed.size, "word")} to look at again."
    )
    if (s.missed.isNotEmpty()) {
        GroupLabel("Words you missed")
        MeaningList(s.missed.map { it.word.text to it.answer })
        SoftButton(
            if (s.addedMissed) "Added to your practice" else "Add these to my practice", Modifier.fillMaxWidth(),
            if (s.addedMissed) Icons.Rounded.Check else Icons.Rounded.Add, enabled = !s.addedMissed, onClick = viewModel::addMissed
        )
    }
    if (s.fromGoal) PrimaryButton("Next verses", icon = Icons.Rounded.ArrowForward, onClick = viewModel::nextVerses)
    SoftButton("Go through it again", Modifier.fillMaxWidth(), Icons.Rounded.Replay, onClick = viewModel::again)
    SoftButton("Done", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant,
        ink = MaterialTheme.colorScheme.onSurface, onClick = onBack)
}
