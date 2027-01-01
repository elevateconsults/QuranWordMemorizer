package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.Bar
import store.jaranation.quranwordmemorizer.ui.components.CardHeader
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.HeroCard
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.NavRow
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.theme.HeroGold
import store.jaranation.quranwordmemorizer.ui.theme.HeroInk
import store.jaranation.quranwordmemorizer.ui.theme.OnHeroSoft
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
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
    onWords: () -> Unit,
    onFind: () -> Unit,
    onVerses: () -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    Box(modifier) {
        TabPage("Learn") {
            val o = overview
            if (o != null) {
                CoreCard(o, onWords)
                WordsCard(o, onRecall)
                RowGroup {
                    NavRow(Icons.Rounded.FormatQuote, Accent.GOLD, "Verse practice", o.verseTitle, onVerses)
                    Hairline(72.dp)
                    NavRow(Icons.Rounded.Bolt, Accent.CORAL, "Quick quiz", "10 questions, both directions", onQuiz)
                    Hairline(72.dp)
                    NavRow(Icons.Rounded.Search, Accent.GREEN, "Find a word", "Type it, or paste it from another app", onFind)
                }
                ChapterCard(o, onChapter)
            }
        }
    }
}

@Composable
private fun CoreCard(o: Overview, onWords: () -> Unit) {
    val all = QuranDatabase.CORE_WORDS
    HeroCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("The core $all", style = MaterialTheme.typography.headlineMedium)
            Text("These base words make up 75% of the Quran.", style = MaterialTheme.typography.bodyLarge, color = OnHeroSoft)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(o.coreStarted / all.toFloat(), color = HeroGold, track = Color.White.copy(alpha = 0.2f))
            Text("${o.coreStarted} met, ${o.coreKnown} known", style = MaterialTheme.typography.labelLarge)
        }
        PrimaryButton("See the words", color = Color.White, ink = HeroInk, onClick = onWords)
    }
}

@Composable
private fun ChapterCard(o: Overview, onChapter: () -> Unit) {
    val c = o.chapter
    AppCard {
        CardHeader(Icons.Rounded.Bookmark, Accent.GREEN, "My chapter", "${c.surahName}, verses ${c.from} to ${c.to}")
        Bar(c.understoodPercent / 100f)
        Text("You know ${c.understoodPercent}% of its words. ${c.started} of ${c.baseWords} base words met.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SoftButton("Change chapter or pace", Modifier.fillMaxWidth(), Icons.Rounded.Edit, onClick = onChapter)
    }
}

/** See a word, recall it, check, then say honestly whether you knew it. */
@Composable
fun RecallScreen(onBack: () -> Unit, viewModel: RecallViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SubPage("Practice", onBack, bottomBar = {
        if (state.card != null) Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.revealed) {
                PrimaryButton("Check", Modifier.weight(1f), Icons.Rounded.Visibility, onClick = viewModel::reveal)
            } else {
                PrimaryButton(
                    "Missed it", Modifier.weight(1f), Icons.Rounded.Close, color = MaterialTheme.colorScheme.errorContainer,
                    ink = MaterialTheme.colorScheme.onErrorContainer
                ) { viewModel.answer(false) }
                PrimaryButton("Knew it", Modifier.weight(1f), Icons.Rounded.Check) { viewModel.answer(true) }
            }
        }
    }) { padding ->
        when {
            state.loading -> Unit
            state.card == null -> SubPageBody(padding) { SessionSummary(state, onBack) }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SessionProgress(state.finished, state.total)
                AnimatedContent(
                    state, Modifier.weight(1f), contentKey = { it.turn },
                    transitionSpec = { slideInHorizontally { it / 3 } + fadeIn() togetherWith fadeOut() }, label = "card"
                ) { shown -> shown.card?.let { RecallCard(it, shown.fromEnglish, shown.revealed) } }
            }
        }
    }
}

@Composable
internal fun SessionProgress(finished: Int, total: Int) {
    Row(
        Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Bar(finished / total.coerceAtLeast(1).toFloat(), Modifier.weight(1f))
        Text("$finished of $total", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SessionSummary(state: RecallState, onBack: () -> Unit) {
    Message(
        Icons.Rounded.CheckCircle,
        if (state.total == 0) "Nothing to practise right now" else "Practice complete",
        when {
            state.total == 0 -> "Your words will return when it's time to recall them."
            state.missed == 0 -> "You knew all ${plural(state.total, "word")} the first time."
            else -> "You knew ${state.firstTry} of ${state.total} the first time. " +
                "${plural(state.missed, "missed word")} will be back tomorrow."
        }
    ) { PrimaryButton("Done", onClick = onBack) }
}

@Composable
private fun RecallCard(card: ReviewCard, fromEnglish: Boolean, revealed: Boolean) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(30.dp))
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        if (fromEnglish && !revealed) {
            Text(card.meaning, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        } else {
            ArabicText(card.arabic, size = 72.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (revealed) {
            Text(card.meaning, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary)
            if (card.transliteration.isNotBlank()) {
                Text(card.transliteration, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(20.dp))
            if (card.root.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Root", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ArabicText(card.root, size = 28.sp)
            }
            if (card.reference.isNotBlank()) Text(card.reference, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(
                if (fromEnglish) "Say the Arabic word, then check." else "Say what it means, then check.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
        }
    }
}
