package io.github.abrammaged.rustify.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.R

object RustifyColors {
    val Background = Color(0xFF121212)
    val Surface = Color(0xFF181818)
    val SurfaceHigh = Color(0xFF282828)
    val GlassBorder = Color(0x18FFFFFF)
    val Accent = Color(0xFF1ED760)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3B3B3)
    val Danger = Color(0xFFEF5350)
}

val RustifySansFamily = FontFamily(
    Font(R.font.rustify_sans_regular, FontWeight.Normal),
    Font(R.font.rustify_sans_regular, FontWeight.Medium),
    Font(R.font.rustify_sans_bold, FontWeight.SemiBold),
    Font(R.font.rustify_sans_bold, FontWeight.Bold),
)

val RustifyDisplayFamily = FontFamily(
    Font(R.font.rustify_sans_display_bold, FontWeight.Bold),
    Font(R.font.rustify_sans_display_extrabold, FontWeight.ExtraBold),
)

private val DarkPalette = darkColorScheme(
    primary = RustifyColors.Accent,
    onPrimary = Color(0xFF000000),
    background = RustifyColors.Background,
    onBackground = RustifyColors.TextPrimary,
    surface = RustifyColors.Surface,
    onSurface = RustifyColors.TextPrimary,
    surfaceVariant = RustifyColors.SurfaceHigh,
    onSurfaceVariant = RustifyColors.TextSecondary,
    outline = RustifyColors.GlassBorder,
    error = RustifyColors.Danger,
)

private val RustifyTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
    ),
    bodyMedium = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun RustifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        typography = RustifyTypography,
        content = content,
    )
}
