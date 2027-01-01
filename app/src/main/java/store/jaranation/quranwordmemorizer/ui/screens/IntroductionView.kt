package store.jaranation.quranwordmemorizer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import store.jaranation.quranwordmemorizer.data.preferences.Translation
import store.jaranation.quranwordmemorizer.learn.Excerpt
import store.jaranation.quranwordmemorizer.learn.Introduction
import store.jaranation.quranwordmemorizer.ui.components.AppCard
import store.jaranation.quranwordmemorizer.ui.components.ArabicText
import store.jaranation.quranwordmemorizer.ui.components.Hairline
import store.jaranation.quranwordmemorizer.ui.components.JoinedWord
import store.jaranation.quranwordmemorizer.ui.components.PartsRow
import store.jaranation.quranwordmemorizer.ui.components.arabicStyle
import store.jaranation.quranwordmemorizer.ui.viewmodels.Verse

/** A new word: its parts, its meaning, its verse, and other verses with the same root. Nothing is asked here. */
@Composable
internal fun IntroductionView(intro: Introduction, translation: Translation, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val word = intro.word
        // The page is about the word as written, unless its base word is being learned.
        val written = intro.asWritten
        AppCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("New word", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                if (written && word != null) JoinedWord(word, 64.sp) else ArabicText(intro.card.arabic, size = 64.sp)
                Text(if (written && word != null) word.meaning else intro.card.meaning, style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
                if (word != null && written) Text(word.transliteration, style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (word != null && word.partList.isNotEmpty() && written) PartsRow(word)
            val lemma = intro.lemma
            if (lemma != null && intro.asWritten) {
                Hairline(0.dp)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Base word", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(lemma.meaning, style = MaterialTheme.typography.titleMedium)
                    }
                    ArabicText(lemma.text, size = 34.sp)
                }
            }
        }
        if (intro.verse != null) AppCard {
            Text("In its verse", style = MaterialTheme.typography.titleMedium)
            ExcerptView(intro.verse, translation, showWord = !written)
            if (word != null && !written && word.partList.isNotEmpty()) PartsRow(word)
        }
        if (intro.others.isNotEmpty()) AppCard {
            val root = intro.lemma?.root.orEmpty()
            if (root.isEmpty()) Text("In other verses", style = MaterialTheme.typography.titleMedium) else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Same root letters", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    ArabicText(root, size = 28.sp, color = MaterialTheme.colorScheme.primary)
                }
                Text("Often a shared idea, but not always.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            intro.others.forEachIndexed { i, other ->
                if (i > 0) Hairline(0.dp)
                ExcerptView(other, translation, showWord = true)
            }
        }
    }
}

/** A verse with one word in green. A long verse is cut to the words around it, each with its own meaning. */
@Composable
private fun ExcerptView(e: Excerpt, translation: Translation, showWord: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val colour = MaterialTheme.colorScheme.primary
        val text = remember(e, colour) {
            buildAnnotatedString {
                if (e.words.first().position > 1) append("… ")
                e.words.forEachIndexed { i, w ->
                    if (i > 0) append(" ")
                    if (w.id == e.word.id) withStyle(SpanStyle(color = colour)) { append(w.text) } else append(w.text)
                    append(w.afterMark)
                }
                if (!e.whole && e.words.last().position < e.ayah.wordCount) append(" …")
            }
        }
        Text(text, Modifier.fillMaxWidth(), style = arabicStyle(30.sp))
        if (showWord) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
            ArabicText(e.word.text, size = 26.sp, color = colour)
            Text(e.word.meaning, style = MaterialTheme.typography.titleMedium, color = colour)
        }
        if (e.whole) TranslatedVerse(Verse(e.ayah, e.words), translation)
        else Text(e.words.joinToString(" · ") { it.meaning }, style = MaterialTheme.typography.bodyMedium)
        Text(e.reference, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
