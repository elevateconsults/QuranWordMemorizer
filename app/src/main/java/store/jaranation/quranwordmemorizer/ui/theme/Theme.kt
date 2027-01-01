package store.jaranation.quranwordmemorizer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import store.jaranation.quranwordmemorizer.R
import store.jaranation.quranwordmemorizer.data.preferences.ThemeMode

/** The King Fahd Complex font. The Quran text uses letters other fonts may not draw. */
val QuranFont = FontFamily(Font(R.font.uthmanic_hafs))

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun QuranWordMemorizerTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDark(mode)) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
