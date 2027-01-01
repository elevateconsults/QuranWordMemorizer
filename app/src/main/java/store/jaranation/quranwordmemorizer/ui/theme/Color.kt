package store.jaranation.quranwordmemorizer.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// "background" is the page, "surface" a card on it, and "surfaceVariant" something inset into a card.
internal val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A58), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F0E4), onPrimaryContainer = Color(0xFF05402E),
    secondary = Color(0xFF8A6208), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBEBC8), onSecondaryContainer = Color(0xFF4A3504),
    tertiary = Color(0xFFB2472F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE0D9), onTertiaryContainer = Color(0xFF5A1D10),
    error = Color(0xFFC0362C), onError = Color.White,
    errorContainer = Color(0xFFFBE1DE), onErrorContainer = Color(0xFF6B150E),
    background = Color(0xFFF4F2EA), onBackground = Color(0xFF161A17),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF161A17),
    surfaceVariant = Color(0xFFECEBE3), onSurfaceVariant = Color(0xFF5B625C),
    surfaceTint = Color(0xFFFFFFFF),
    outline = Color(0xFF8B8F86), outlineVariant = Color(0xFFE3E1D7)
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF6FE0B4), onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF123F31), onPrimaryContainer = Color(0xFFC4F5E0),
    secondary = Color(0xFFF0C76A), onSecondary = Color(0xFF3F2C04),
    secondaryContainer = Color(0xFF3D3013), onSecondaryContainer = Color(0xFFFBE7B8),
    tertiary = Color(0xFFFFA48D), onTertiary = Color(0xFF4F2117),
    tertiaryContainer = Color(0xFF46251D), onTertiaryContainer = Color(0xFFFFDAD0),
    error = Color(0xFFFF9488), onError = Color(0xFF5A0F09),
    errorContainer = Color(0xFF4A1F1B), onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF0B0F0D), onBackground = Color(0xFFF2F4EF),
    surface = Color(0xFF171D1A), onSurface = Color(0xFFF2F4EF),
    surfaceVariant = Color(0xFF252D29), onSurfaceVariant = Color(0xFFAEB7B0),
    surfaceTint = Color(0xFF171D1A),
    outline = Color(0xFF7E867E), outlineVariant = Color(0xFF29312D)
)

/** The green behind the most important card on a page. Text on it is white in both themes. */
val HeroGradient = Brush.linearGradient(listOf(Color(0xFF12875F), Color(0xFF064233)))
val OnHero = Color.White
val OnHeroSoft = Color(0xFFCDEBDD)
val HeroGold = Color(0xFFFFD98A)
val HeroInk = Color(0xFF064233)
