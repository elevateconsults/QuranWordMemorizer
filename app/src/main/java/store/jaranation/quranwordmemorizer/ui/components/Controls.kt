package store.jaranation.quranwordmemorizer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.jaranation.quranwordmemorizer.ui.theme.HeroGradient
import store.jaranation.quranwordmemorizer.ui.theme.OnHero

private val CardShape = RoundedCornerShape(26.dp)
private val ButtonShape = RoundedCornerShape(18.dp)

/** Anything that can be tapped sinks slightly under the finger. Put the background after this. */
@Composable
fun Modifier.pressable(
    shape: Shape, enabled: Boolean = true, role: Role? = Role.Button, label: String? = null, onClick: () -> Unit
): Modifier {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.965f else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
        .clickable(touches, rememberRipple(), enabled, label, role, onClick)
}

/** A card. One that can be tapped always shows an arrow or a button inside it. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surface, onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tap = if (onClick == null) Modifier.clip(CardShape) else Modifier.pressable(CardShape, onClick = onClick)
    Column(
        modifier.fillMaxWidth().then(tap).background(color).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content
    )
}

/** The green card for the main thing on a page, with a large eight-pointed star in its corner. */
@Composable
fun HeroCard(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().clip(CardShape).background(HeroGradient)) {
        Canvas(Modifier.matchParentSize()) {
            val centre = Offset(size.width * 0.94f, size.height * 0.12f)
            for ((side, alpha) in listOf(150.dp to 0.10f, 106.dp to 0.12f, 62.dp to 0.14f)) {
                val s = side.toPx()
                for (turn in listOf(0f, 45f)) rotate(turn, centre) {
                    drawRect(Color.White.copy(alpha = alpha), centre - Offset(s / 2, s / 2), Size(s, s), style = Stroke(1.5.dp.toPx()))
                }
            }
        }
        CompositionLocalProvider(LocalContentColor provides OnHero) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
        }
    }
}

@Composable
private fun ButtonFace(
    text: String, modifier: Modifier, icon: ImageVector?, color: Color, ink: Color, enabled: Boolean, height: Dp, onClick: () -> Unit
) {
    Row(
        modifier.pressable(ButtonShape, enabled, onClick = onClick)
            .background(if (enabled) color else MaterialTheme.colorScheme.surfaceVariant)
            .defaultMinSize(minHeight = height).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val inkNow = if (enabled) ink else MaterialTheme.colorScheme.onSurfaceVariant
        if (icon != null) Icon(icon, null, Modifier.size(21.dp), tint = inkNow)
        Text(text, style = MaterialTheme.typography.titleMedium, color = inkNow, textAlign = TextAlign.Center)
    }
}

/** The one main action of a card or page. */
@Composable
fun PrimaryButton(
    text: String, modifier: Modifier = Modifier.fillMaxWidth(), icon: ImageVector? = null, enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary, ink: Color = MaterialTheme.colorScheme.onPrimary, onClick: () -> Unit
) = ButtonFace(text, modifier, icon, color, ink, enabled, 56.dp, onClick)

/** Any other action. */
@Composable
fun SoftButton(
    text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primaryContainer, ink: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onClick: () -> Unit
) = ButtonFace(text, modifier, icon, color, ink, enabled, 50.dp, onClick)

@Composable
fun RoundButton(
    icon: ImageVector, description: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface,
    color: Color = MaterialTheme.colorScheme.surface, onClick: () -> Unit
) {
    Box(
        modifier.size(44.dp).pressable(CircleShape, onClick = onClick).background(color),
        contentAlignment = Alignment.Center
    ) { Icon(icon, description, Modifier.size(22.dp), tint = tint) }
}

/** A small coloured square with an icon, so each thing is recognised by colour before it is read. */
@Composable
fun IconTile(icon: ImageVector, accent: Accent, size: Dp = 42.dp) {
    val (back, ink) = accent.colors()
    Box(Modifier.size(size).background(back, RoundedCornerShape(size * 0.3f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.54f), tint = ink)
    }
}

enum class Accent {
    GREEN, GOLD, CORAL;

    @Composable fun colors(): Pair<Color, Color> = with(MaterialTheme.colorScheme) {
        when (this@Accent) {
            GREEN -> primaryContainer to primary
            GOLD -> secondaryContainer to secondary
            CORAL -> tertiaryContainer to tertiary
        }
    }
}

/** An icon, a title and a line of detail at the top of a card. */
@Composable
fun CardHeader(icon: ImageVector, accent: Accent, title: String, detail: String, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconTile(icon, accent)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
fun Chevron() = Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

/** Rows joined in one card with hairlines between them. */
@Composable
fun RowGroup(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surface), content = content)

@Composable
fun Hairline(inset: Dp = 20.dp) =
    Box(Modifier.fillMaxWidth().padding(start = inset).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))

/** A row that opens something. */
@Composable
fun NavRow(icon: ImageVector, accent: Accent, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(icon, accent)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Chevron()
    }
}

/** A row with a switch. Tapping anywhere on it works. */
@Composable
fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onChange, Modifier.semantics { contentDescription = title })
    }
}

/** Two to four choices side by side. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Row(
        modifier.fillMaxWidth().height(46.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(15.dp)).padding(4.dp)
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val back by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else Color.Transparent, label = "segment"
            )
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(11.dp)).background(back)
                    .selectable(on, role = Role.Tab) { onSelect(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Pills to pick one of several values. */
@Composable
fun <T> Choices(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { value ->
            val on = value == selected
            val back by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, label = "choice"
            )
            Box(
                Modifier.clip(RoundedCornerShape(14.dp)).background(back)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }
                    .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp).padding(horizontal = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label(value), style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun SearchField(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, textSize: TextUnit = 17.sp,
    trailing: @Composable () -> Unit = {}
) {
    val ink = MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value, onChange, modifier.fillMaxWidth(), singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink, fontSize = textSize),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
    ) { field ->
        Row(
            Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp))
                .defaultMinSize(minHeight = 54.dp).padding(start = 16.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
            if (value.isNotEmpty()) RoundButton(Icons.Rounded.Close, "Clear", color = Color.Transparent) { onChange("") }
            else trailing()
        }
    }
}

@Composable
fun Bar(
    progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant, height: Dp = 10.dp
) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessLow), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        if (shown > 0) Box(Modifier.fillMaxWidth(shown).fillMaxHeight().defaultMinSize(minWidth = height).clip(CircleShape).background(color))
    }
}

@Composable
fun Ring(
    progress: Float, size: Dp, color: Color, track: Color, width: Dp = 11.dp, content: @Composable BoxScope.() -> Unit
) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessVeryLow), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().padding(width / 2)) {
            drawCircle(track, style = Stroke(width.toPx()))
            if (shown > 0) drawArc(color, -90f, 360f * shown, false, style = Stroke(width.toPx(), cap = StrokeCap.Round))
        }
        content()
    }
}

/** A number inside the eight-pointed star used in the Quran to mark sections. */
@Composable
fun StarNumber(number: Int, size: Dp = 42.dp) {
    val back = MaterialTheme.colorScheme.primaryContainer
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        val side = Modifier.size(size * 0.76f)
        Box(side.background(back, RoundedCornerShape(5.dp)))
        Box(side.rotate(45f).background(back, RoundedCornerShape(5.dp)))
        Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

enum class OptionState { OPEN, RIGHT, WRONG, OTHER }

/** One answer of a multiple choice question. */
@Composable
fun OptionButton(text: String, arabic: Boolean, state: OptionState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(
        when (state) {
            OptionState.RIGHT -> colors.primaryContainer
            OptionState.WRONG -> colors.errorContainer
            else -> colors.surface
        }, label = "answer"
    )
    val edge = when (state) {
        OptionState.RIGHT -> colors.primary
        OptionState.WRONG -> colors.error
        else -> colors.outlineVariant
    }
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = if (state == OptionState.OTHER) 0.45f else 1f }
            .pressable(shape, enabled = state == OptionState.OPEN, onClick = onClick)
            .background(back).border(1.5.dp, edge, shape)
            .defaultMinSize(minHeight = if (arabic) 82.dp else 68.dp).padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(26.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (arabic) ArabicText(text, size = 36.sp)
            else Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
        Box(Modifier.size(26.dp)) {
            if (state == OptionState.RIGHT) Icon(Icons.Rounded.Check, "Correct answer", tint = colors.primary)
            if (state == OptionState.WRONG) Icon(Icons.Rounded.Close, "Your answer", tint = colors.error)
        }
    }
}

/** A plain statement with an optional action, for empty pages and finished sessions. */
@Composable
fun Message(icon: ImageVector, title: String, detail: String, content: @Composable ColumnScope.() -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        IconTile(icon, Accent.GREEN, 84.dp)
        Text(title, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}
