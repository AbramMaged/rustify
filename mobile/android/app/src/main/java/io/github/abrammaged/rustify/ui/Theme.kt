package io.github.abrammaged.rustify.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object RustifyColors {
    val Background = Color(0xFF0B0D12)
    val Surface = Color(0xFF131722)
    val SurfaceHigh = Color(0xFF1B2130)
    val GlassBorder = Color(0x1EFFFFFF)
    val Accent = Color(0xFF1ED760)
    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFF9AA3B5)
    val Danger = Color(0xFFEF5350)
}

private val DarkPalette = darkColorScheme(
    primary = RustifyColors.Accent,
    onPrimary = Color(0xFF06160B),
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
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelMedium = TextStyle(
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
