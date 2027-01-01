package store.jaranation.quranwordmemorizer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import store.jaranation.quranwordmemorizer.R

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) = TextStyle(
    fontFamily = Inter, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp
)

val Typography = Typography(
    displayLarge = style(56, 62, FontWeight.Bold, -1.6),
    displayMedium = style(46, 52, FontWeight.Bold, -1.2),
    displaySmall = style(38, 44, FontWeight.Bold, -1.0),
    headlineLarge = style(33, 40, FontWeight.Bold, -0.8),
    headlineMedium = style(27, 34, FontWeight.Bold, -0.5),
    headlineSmall = style(23, 30, FontWeight.SemiBold, -0.4),
    titleLarge = style(20, 26, FontWeight.SemiBold, -0.3),
    titleMedium = style(17, 23, FontWeight.SemiBold, -0.2),
    titleSmall = style(15, 20, FontWeight.SemiBold, -0.1),
    bodyLarge = style(17, 25, FontWeight.Normal, -0.2),
    bodyMedium = style(15, 21, FontWeight.Normal, -0.1),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(15, 20, FontWeight.SemiBold, -0.1),
    labelMedium = style(13, 17, FontWeight.Medium),
    labelSmall = style(12, 15, FontWeight.Medium)
)
