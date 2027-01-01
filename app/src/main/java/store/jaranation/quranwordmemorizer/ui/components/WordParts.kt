package store.jaranation.quranwordmemorizer.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.learn.Mark

/** Green for known, gold for not sure, coral for new, the same everywhere. */
@Composable
fun markColor(mark: Mark?): Color = when (mark) {
    Mark.KNOWN -> MaterialTheme.colorScheme.primary
    Mark.UNSURE -> MaterialTheme.colorScheme.secondary
    Mark.NEW -> MaterialTheme.colorScheme.tertiary
    null -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun markBack(mark: Mark): Color = when (mark) {
    Mark.KNOWN -> MaterialTheme.colorScheme.primaryContainer
    Mark.UNSURE -> MaterialTheme.colorScheme.secondaryContainer
    Mark.NEW -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
fun MarkLabel(mark: Mark) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.size(9.dp).background(markColor(mark), CircleShape))
        Text(mark.label, style = MaterialTheme.typography.labelMedium, color = markColor(mark))
    }
}

/** What the colours mean. */
@Composable
fun MarkLegend(modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)) {
        Mark.entries.reversed().forEach { MarkLabel(it) }
    }

/** Three buttons to say how well a word is known. */
@Composable
fun MarkButtons(selected: Mark?, onMark: (Mark) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Mark.entries.forEach { mark ->
            val on = mark == selected
            val edge = if (on) markColor(mark) else Color.Transparent
            Box(
                Modifier.weight(1f).pressable(shape) { onMark(mark) }.background(markBack(mark)).border(2.dp, edge, shape).height(56.dp)
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center
            ) { Text(mark.label, style = MaterialTheme.typography.titleMedium, color = markColor(mark)) }
        }
    }
}

/** The word with its joined letters in green. With [only], just one kind of letter is coloured. */
@Composable
fun JoinedWord(word: QuranWord, size: TextUnit, modifier: Modifier = Modifier, only: String? = null) {
    val colour = MaterialTheme.colorScheme.primary
    val text = remember(word, colour, only) {
        buildAnnotatedString {
            append(word.text)
            var at = 0
            word.partList.forEach { part ->
                val end = (at + part.length).coerceAtMost(word.text.length)
                if (part.joined && (only == null || part.key == only)) addStyle(SpanStyle(color = colour), at, end)
                at = end
            }
        }
    }
    Text(text, modifier, style = arabicStyle(size))
}

/** Each joined part and the word inside, with its meaning underneath: and + he found + you. */
@Composable
fun PartsRow(word: QuranWord) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            word.partList.forEach { part ->
                Column(
                    Modifier.background(
                        if (part.joined) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(18.dp)
                    ).widthIn(min = 64.dp, max = 168.dp).padding(horizontal = 14.dp).padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArabicText(part.text, size = 34.sp,
                        color = if (part.joined) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    Text(part.meaning, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                        color = if (part.joined) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** Words of a verse in order, each with its meaning underneath when [meanings] is on. */
@Composable
fun WordsInOrder(words: List<QuranWord>, meanings: Boolean, mark: (QuranWord) -> Mark) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            words.forEach { word ->
                Column(
                    Modifier.padding(horizontal = 9.dp).padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArabicText(word.text, size = 42.sp)
                    if (meanings) Text(
                        word.meaning, Modifier.widthIn(max = 132.dp), style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center, color = markColor(mark(word))
                    )
                }
            }
        }
    }
}

/** Buttons that stay at the bottom of a page. */
@Composable
fun BottomButtons(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(top = 10.dp, bottom = 18.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp), content = content
)

/** Left out when letters are large, so the words on the button stay whole. */
@Composable
private fun ImageVector.ifRoom() = takeIf { LocalDensity.current.fontScale < 1.2f }

/** After the meaning is shown: did you know it? */
@Composable
fun KnewItButtons(onAnswer: (Boolean) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    PrimaryButton(
        "Missed it", Modifier.weight(1f), Icons.Rounded.Close.ifRoom(), color = MaterialTheme.colorScheme.errorContainer,
        ink = MaterialTheme.colorScheme.onErrorContainer
    ) { onAnswer(false) }
    PrimaryButton("Knew it", Modifier.weight(1f), Icons.Rounded.Check.ifRoom()) { onAnswer(true) }
}

/** For a word shown for the first time. */
@Composable
fun MeetButtons(onKnown: () -> Unit, onOk: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    PrimaryButton(
        "I know this", Modifier.weight(1f), color = MaterialTheme.colorScheme.surfaceVariant, ink = MaterialTheme.colorScheme.onSurface,
        onClick = onKnown
    )
    PrimaryButton("Got it", Modifier.weight(1f), Icons.Rounded.Check.ifRoom(), onClick = onOk)
}
