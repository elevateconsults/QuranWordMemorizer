package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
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
import store.jaranation.quranwordmemorizer.data.preferences.QuizSource
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.GroupLabel
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.OptionButton
import store.jaranation.quranwordmemorizer.ui.components.OptionState
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.viewmodels.QuizState
import store.jaranation.quranwordmemorizer.ui.viewmodels.QuizViewModel

internal fun optionState(option: String, answer: String, picked: String?) = when {
    picked == null -> OptionState.OPEN
    option == answer -> OptionState.RIGHT
    option == picked -> OptionState.WRONG
    else -> OptionState.OTHER
}

/** An honest way out, so nobody has to guess. */
@Composable
internal fun DontKnowButton(enabled: Boolean, onClick: () -> Unit) = SoftButton(
    "I don\u2019t know", Modifier.fillMaxWidth(), enabled = enabled, color = MaterialTheme.colorScheme.surfaceVariant,
    ink = MaterialTheme.colorScheme.onSurface, onClick = onClick
)

/** Shown after a wrong answer, so the right one is read before moving on. */
@Composable
internal fun ContinueBar(visible: Boolean, onContinue: () -> Unit) {
    if (visible) Box(Modifier.navigationBarsPadding().padding(18.dp)) {
        PrimaryButton("Continue", icon = Icons.Rounded.ArrowForward, onClick = onContinue)
    }
}

@Composable
fun QuizScreen(source: QuizSource, onBack: () -> Unit, viewModel: QuizViewModel = viewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(source) { viewModel.start(source) }
    SubPage("Quick quiz", onBack, bottomBar = {
        ContinueBar(s.picked != null && s.picked != s.question?.correctAnswer) { viewModel.next() }
    }) { padding ->
        SubPageBody(padding) {
            when {
                s.loading -> Unit
                s.total == 0 -> Message(
                    Icons.Rounded.School, "Meet some words first", "The quiz only asks about words you have already met."
                ) { PrimaryButton("Done", onClick = onBack) }
                s.question == null -> QuizSummary(s, { viewModel.start(source, again = true) }, onBack)
                else -> {
                    SessionProgress(s.index, s.total)
                    AnimatedContent(
                        s, contentKey = { it.index },
                        transitionSpec = { slideInHorizontally { it / 3 } + fadeIn() togetherWith fadeOut() }, label = "question"
                    ) { shown -> Question(shown, viewModel::answer) }
                }
            }
        }
    }
}

@Composable
private fun Question(s: QuizState, onAnswer: (String?) -> Unit) {
    val q = s.question
    if (q != null) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 210.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Text(if (q.arabicToEnglish) "What does this mean?" else "Which is the Arabic word?",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (q.arabicToEnglish) ArabicText(q.card.arabic, size = 72.sp)
            else Text(q.card.meaning, Modifier.padding(top = 24.dp), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        }
        q.options.forEach { o -> OptionButton(o, !q.arabicToEnglish, optionState(o, q.correctAnswer, s.picked)) { onAnswer(o) } }
        DontKnowButton(s.picked == null) { onAnswer(null) }
    }
}

@Composable
private fun QuizSummary(s: QuizState, onAgain: () -> Unit, onBack: () -> Unit) {
    Message(
        Icons.Rounded.EmojiEvents, "${s.correct} of ${s.total} correct",
        if (s.missed.isEmpty()) "Every one right." else "The words you missed will come up again soon."
    )
    if (s.missed.isNotEmpty()) {
        GroupLabel("Look at these again")
        MeaningList(s.missed.map { it.arabic to it.meaning })
    }
    PrimaryButton("Another 10", icon = Icons.Rounded.Replay, onClick = onAgain)
    SoftButton("Done", Modifier.fillMaxWidth(), onClick = onBack)
}

/** Arabic words with their meanings. */
@Composable
internal fun MeaningList(words: List<Pair<String, String>>) = RowGroup {
    words.forEachIndexed { i, (arabic, meaning) ->
        if (i > 0) Hairline()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(meaning, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            ArabicText(arabic, size = 32.sp)
        }
    }
}
