package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.data.quran.Lemma
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.pressable
import store.jaranation.quranwordmemorizer.ui.viewmodels.CheckViewModel

/** A fast look through the core words: say them, check, and tap the ones you missed. */
@Composable
fun CheckScreen(onBack: () -> Unit, viewModel: CheckViewModel = viewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    SubPage("Quick check", onBack, bottomBar = {
        if (!s.loading && !s.finished) BottomButtons {
            if (!s.revealed) PrimaryButton("Show the meanings", icon = Icons.Rounded.Visibility, onClick = viewModel::reveal)
            else PrimaryButton(
                if (s.missed.isEmpty()) "I knew them all" else "Next, I missed ${s.missed.size}", icon = Icons.Rounded.ArrowForward,
                onClick = viewModel::next
            )
        } else if (s.finished) BottomButtons { PrimaryButton("Done", onClick = onBack) }
    }) { padding ->
        if (s.finished) SubPageBody(padding) {
            Message(
                Icons.Rounded.CheckCircle, if (s.total == 0) "You know them all" else "Check finished",
                when {
                    s.total == 0 -> "Every core word is already marked as known."
                    s.missedInAll == 0 -> "You knew all ${s.known}. They will come up from time to time."
                    else -> "You knew ${s.known}. The ${s.missedInAll} you missed will be your next new words."
                }
            )
        } else if (!s.loading) SubPageBody(padding) {
            SessionProgress(s.seen, s.total)
            Text(
                if (s.revealed) "Tap any word you missed." else "Say what each word means.", Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    s.words.chunked(2).forEach { pair ->
                        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { w -> CheckTile(w, s.revealed, w.id in s.missed, Modifier.weight(1f)) { viewModel.toggle(w) } }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckTile(word: Lemma, revealed: Boolean, missed: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (missed) colors.tertiaryContainer else colors.surface, label = "tile")
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.fillMaxHeight().pressable(shape, enabled = revealed, onClick = onClick).background(back)
            .border(2.dp, if (missed) colors.tertiary else Color.Transparent, shape).defaultMinSize(minHeight = 116.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        ArabicText(word.text, size = 38.sp, color = if (missed) colors.tertiary else Color.Unspecified)
        // Keeps its place while hidden, so nothing jumps.
        Text(word.meaning, Modifier.alpha(if (revealed) 1f else 0f).then(if (revealed) Modifier else Modifier.clearAndSetSemantics {}),
            style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
            color = if (missed) colors.tertiary else colors.primary, maxLines = 2)
    }
}
