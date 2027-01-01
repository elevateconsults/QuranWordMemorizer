package store.jaranation.quranwordmemorizer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.jaranation.quranwordmemorizer.ui.theme.QuranFont

/** A tab's scrolling page with a large heading. */
@Composable
fun TabPage(
    title: String, overline: String? = null, trailing: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeading(title, overline, trailing)
        content()
    }
}

@Composable
fun PageHeading(title: String, overline: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (overline != null) Text(overline, style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.headlineLarge)
        }
        trailing()
    }
}

@Composable
fun SubPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1) },
                navigationIcon = { RoundButton(Icons.Rounded.ArrowBack, "Back", Modifier.padding(horizontal = 10.dp), onClick = onBack) },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
        content = content
    )
}

/** The scrolling body of a [SubPage]. */
@Composable
fun SubPageBody(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    content = content
)

/** A small heading above a card. */
@Composable
fun GroupLabel(text: String) = Text(
    text, Modifier.fillMaxWidth().padding(start = 8.dp, top = 10.dp),
    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant
)

fun arabicStyle(size: TextUnit, align: TextAlign = TextAlign.Center) = TextStyle(
    fontFamily = QuranFont, fontSize = size, lineHeight = size * 1.9f,
    textAlign = align, textDirection = TextDirection.Rtl
)

@Composable
fun ArabicText(
    text: String, modifier: Modifier = Modifier, size: TextUnit = 40.sp, color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE
) {
    Text(text, modifier, style = arabicStyle(size), color = color, maxLines = maxLines,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}

/**
 * The verse marker: a ring with the number inside. The font joins them only when Android shapes them as
 * right-to-left Arabic, so the invisible Arabic letter mark and the direction marks are needed.
 */
fun verseMarker(n: Int): String =
    "\u202E\u061C\u06DD" + n.toString().map { '\u0660' + (it - '0') }.joinToString("") + "\u202C"

fun plural(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"
