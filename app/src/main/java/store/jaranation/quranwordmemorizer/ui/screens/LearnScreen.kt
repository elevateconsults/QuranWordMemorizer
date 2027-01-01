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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import store.jaranation.quranwordmemorizer.data.local.ReviewCard
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.data.quran.QuranDatabase
import store.jaranation.quranwordmemorizer.data.quran.QuranWord
import store.jaranation.quranwordmemorizer.learn.Mark
import store.jaranation.quranwordmemorizer.ui.components.Accent
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.Bar
import store.jaranation.quranwordmemorizer.ui.components.BottomButtons
import store.jaranation.quranwordmemorizer.ui.components.CardHeader
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.HeroCard
import store.jaranation.quranwordmemorizer.ui.components.KnewItButtons
import store.jaranation.quranwordmemorizer.ui.components.MarkLegend
import store.jaranation.quranwordmemorizer.ui.components.MeetButtons
import store.jaranation.quranwordmemorizer.ui.components.Message
import store.jaranation.quranwordmemorizer.ui.components.NavRow
import store.jaranation.quranwordmemorizer.ui.components.PartsRow
import store.jaranation.quranwordmemorizer.ui.components.PrimaryButton
import store.jaranation.quranwordmemorizer.ui.components.RoundButton
import store.jaranation.quranwordmemorizer.ui.components.RowGroup
import store.jaranation.quranwordmemorizer.ui.components.SoftButton
import store.jaranation.quranwordmemorizer.ui.components.SubPage
import store.jaranation.quranwordmemorizer.ui.components.SubPageBody
import store.jaranation.quranwordmemorizer.ui.components.TabPage
import store.jaranation.quranwordmemorizer.ui.components.arabicStyle
import store.jaranation.quranwordmemorizer.ui.components.markColor
import store.jaranation.quranwordmemorizer.ui.components.plural
import store.jaranation.quranwordmemorizer.ui.components.pressable
import store.jaranation.quranwordmemorizer.ui.theme.HeroGold
import store.jaranation.quranwordmemorizer.ui.theme.HeroInk
import store.jaranation.quranwordmemorizer.ui.theme.OnHeroSoft
import store.jaranation.quranwordmemorizer.ui.viewmodels.Overview
import store.jaranation.quranwordmemorizer.ui.viewmodels.OverviewViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.RecallState
import store.jaranation.quranwordmemorizer.ui.viewmodels.RecallViewModel
import store.jaranation.quranwordmemorizer.ui.viewmodels.Verse

@Composable
fun LearnScreen(
    modifier: Modifier,
    viewModel: OverviewViewModel,
    onRecall: (Boolean) -> Unit,
    onChapter: () -> Unit,
    onQuiz: () -> Unit,
    onWords: () -> Unit,
    onFind: () -> Unit,
    onVerses: () -> Unit,
    onLetters: () -> Unit,
    onCheck: () -> Unit,
    onPassage: () -> Unit,
    onLesson: () -> Unit,
    onSort: () -> Unit
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    Box(modifier) {
        TabPage("Learn") {
            val o = overview
            if (o != null) {
                CoreCard(o, onWords)
                WordsCard(o, onRecall)
                RowGroup {
                    NavRow(Icons.Rounded.Extension, Accent.GREEN, "Joined letters", "And, so, by, you, him: how long words come apart", onLetters)
                    Hairline(72.dp)
                    NavRow(Icons.Rounded.FormatQuote, Accent.GOLD, "Verse practice", o.verseTitle, onVerses)
                    Hairline(72.dp)
                    NavRow(Icons.Rounded.Bolt, Accent.CORAL, "Quick quiz", "10 questions on words you\u2019ve met", onQuiz)
                    Hairline(72.dp)
                    NavRow(Icons.Rounded.Search, Accent.GREEN, "Find a word", "Type it, or paste it from another app", onFind)
                    if (o.coreKnown < QuranDatabase.CORE_WORDS) {
                        Hairline(72.dp)
                        NavRow(Icons.Rounded.Checklist, Accent.GOLD, "Quick check", "Mark the core words you already know", onCheck)
                    }
                }
                ChapterCard(o, onPassage, onLesson, onSort, onChapter)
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

/** The next verses of the chapter, each word coloured by how well it is known. Tapping them opens the surah. */
@Composable
internal fun ChapterCard(o: Overview, onPassage: () -> Unit, onLesson: () -> Unit, onSort: () -> Unit, onChange: () -> Unit) {
    val c = o.chapter
    AppCard {
        CardHeader(Icons.Rounded.Bookmark, Accent.GREEN, c.surahName, "${if (c.from == c.to) "Verse ${c.from}" else "Verses ${c.from} to ${c.to}"}, ${c.understoodPercent}% known") {
            RoundButton(Icons.Rounded.Edit, "Change chapter", color = Color.Transparent,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, onClick = onChange)
        }
        val colours = Mark.entries.associateWith { markColor(it) }
        val text = remember(o.nextPart, colours) {
            buildAnnotatedString {
                o.nextPart.forEachIndexed { i, (word, mark) ->
                    if (i > 0) append(" ")
                    withStyle(SpanStyle(colours.getValue(mark))) { append(word.text) }
                    append(word.afterMark)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().pressable(RoundedCornerShape(20.dp), label = "Open ${c.surahName}", onClick = onPassage)
                .background(MaterialTheme.colorScheme.background).padding(horizontal = 14.dp).padding(top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text, style = arabicStyle(32.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
            MarkLegend()
        }
        if (c.sorted) PrimaryButton("Study", icon = Icons.Rounded.PlayArrow, onClick = onLesson)
        else PrimaryButton("Sort the words", icon = Icons.Rounded.Checklist, onClick = onSort)
        SoftButton("See every word", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant,
            ink = MaterialTheme.colorScheme.onSurface, onClick = onPassage)
    }
}

/** See a word, recall it, check, then say honestly whether you knew it. */
@Composable
fun RecallScreen(overviewModel: OverviewViewModel, extra: Boolean, onBack: () -> Unit, viewModel: RecallViewModel = viewModel()) {
    val overview by overviewModel.overview.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.open(extra) }
    SubPage("Practice", onBack, bottomBar = {
        if (state.card != null) BottomButtons {
            when {
                state.meeting != null -> MeetButtons(viewModel::alreadyKnow, viewModel::gotIt)
                state.revealed -> KnewItButtons(viewModel::answer)
                else -> PrimaryButton("Check", icon = Icons.Rounded.Visibility, onClick = viewModel::reveal)
            }
        }
    }) { padding ->
        when {
            state.loading -> Unit
            state.card == null -> SubPageBody(padding) { SessionSummary(state, { viewModel.start(extra = true) }, onBack) }
            else -> Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SessionProgress(state.finished, state.total)
                AnimatedContent(
                    state, Modifier.weight(1f), contentKey = { it.turn },
                    transitionSpec = { slideInHorizontally { it / 3 } + fadeIn() togetherWith fadeOut() }, label = "card"
                ) { shown ->
                    val meeting = shown.meeting
                    if (meeting != null) IntroductionView(meeting, overview?.settings?.translation ?: Translation.ROWWAD)
                    else shown.card?.let { RecallCard(it, shown.word, shown.fromEnglish, shown.revealed) }
                }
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
private fun SessionSummary(state: RecallState, onMore: () -> Unit, onBack: () -> Unit) {
    Message(
        Icons.Rounded.CheckCircle,
        if (state.total == 0) "Nothing to practise right now" else "Practice complete",
        when {
            state.total == 0 -> "Your words will return when it's time to recall them."
            state.missed == 0 -> "You knew all ${plural(state.total, "word")} the first time."
            else -> "You knew ${state.firstTry} of ${state.total} the first time. " +
                "${plural(state.missed, "missed word")} will be back tomorrow."
        }
    ) {
        PrimaryButton("Done", onClick = onBack)
        if (state.total > 0) SoftButton("Keep practising", Modifier.fillMaxWidth(), Icons.Rounded.Replay, onClick = onMore)
    }
}

@Composable
private fun RecallCard(card: ReviewCard, word: QuranWord?, fromEnglish: Boolean, revealed: Boolean) {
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
            if (word != null && word.partList.isNotEmpty()) {
                PartsRow(word)
                Spacer(Modifier.height(14.dp))
            }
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
