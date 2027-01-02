package io.github.abrammaged.rustify.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.ColorThemeData
import io.github.abrammaged.rustify.R
import io.github.abrammaged.rustify.RustifySkin
import io.github.abrammaged.rustify.UiAppearancePrefs

@Immutable
data class ResolvedTheme(
    val skin: RustifySkin,
    val appearance: UiAppearancePrefs,
    val bgTop: Color,
    val bgBottom: Color,
    val bgGlow: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceBorder: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textFaint: Color,
    val ink: Color,
    val playBg: Color,
    val playColor: Color,
    val buttonBg: Color,
    val buttonActiveBg: Color,
    val buttonActiveColor: Color,
    val danger: Color,
    val cardRadius: Dp,
    val coverRadius: Dp,
    val isLight: Boolean,
) {
    val isGlass: Boolean get() = skin == RustifySkin.LiquidGlass
    val isApple: Boolean get() = skin == RustifySkin.AppleMusic
    val isSpotify: Boolean get() = skin == RustifySkin.Spotify
}

fun resolveRustifyTheme(
    appearance: UiAppearancePrefs,
    colorTheme: ColorThemeData?,
): ResolvedTheme {
    val ct = colorTheme ?: ColorThemeData.default()
    val useCustomColors = appearance.colorThemeId != "default" && colorTheme != null
    val isAppleLight = appearance.skin == RustifySkin.AppleMusic && appearance.appleLightMode && !useCustomColors

    if (isAppleLight) {
        return ResolvedTheme(
            skin = appearance.skin,
            appearance = appearance,
            bgTop = Color(0xFFF6F6F9),
            bgBottom = Color(0xFFEBEBF0),
            bgGlow = Color(0x1E0088FF),
            surface = Color(0xFFFFFFFF),
            surfaceHigh = Color(0xFFEFEFF4),
            surfaceBorder = Color(0x14000000),
            accent = Color(0xFFFA2D48),
            textPrimary = Color(0xFF111114),
            textSecondary = Color(0xFF63636A),
            textFaint = Color(0xFF8E8E95),
            ink = Color(0xFFFFFFFF),
            playBg = Color(0xFFFA2D48),
            playColor = Color(0xFFFFFFFF),
            buttonBg = Color(0xFFE5E5EA),
            buttonActiveBg = Color(0xFFFA2D48),
            buttonActiveColor = Color(0xFFFFFFFF),
            danger = Color(0xFFD32F2F),
            cardRadius = appearance.cornerRadiusDp.coerceAtLeast(14).dp,
            coverRadius = appearance.coverRadiusDp.coerceAtLeast(8).dp,
            isLight = true,
        )
    }

    val baseBgTop: Color
    val baseBgBottom: Color
    val baseAccent: Color
    val baseSurface: Color
    val baseSurfaceHigh: Color
    val basePlayBg: Color
    val basePlayColor: Color
    val baseText: Color
    val baseMuted: Color
    val baseFaint: Color
    val baseInk: Color
    val baseBorder: Color
    val baseBtn: Color
    val baseBtnActive: Color
    val baseBtnActiveText: Color
    val baseGlow: Color

    if (!useCustomColors && appearance.skin == RustifySkin.LiquidGlass) {
        baseBgTop = Color(0xFF211C38)
        baseBgBottom = Color(0xFF090911)
        baseGlow = Color(0x38C0ADFF)
        baseAccent = Color(0xFFC0ADFF)
        baseText = Color(0xFFFAF9FF)
        baseMuted = Color(0xFFB9B7CB)
        baseFaint = Color(0xFF9896AF)
        baseInk = Color(0xFF1B1033)
        baseSurface = Color(0x38FFFFFF)
        baseSurfaceHigh = Color(0x4DFFFFFF)
        baseBorder = Color(0x2EFFFFFF)
        basePlayBg = Color(0xFFC0ADFF)
        basePlayColor = Color(0xFF1B1033)
        baseBtn = Color(0x2AFFFFFF)
        baseBtnActive = Color(0xFFC0ADFF)
        baseBtnActiveText = Color(0xFF1B1033)
    } else if (!useCustomColors && appearance.skin == RustifySkin.AppleMusic) {
        baseBgTop = Color(0xFF1F1F1F)
        baseBgBottom = Color(0xFF121212)
        baseGlow = Color(0x24FA2D48)
        baseAccent = Color(0xFFFA2D48)
        baseText = Color(0xF5FFFFFF)
        baseMuted = Color(0x99FFFFFF)
        baseFaint = Color(0x66FFFFFF)
        baseInk = Color(0xFFFFFFFF)
        baseSurface = Color(0x16FFFFFF)
        baseSurfaceHigh = Color(0x24FFFFFF)
        baseBorder = Color(0x18FFFFFF)
        basePlayBg = Color(0xFFFA2D48)
        basePlayColor = Color(0xFFFFFFFF)
        baseBtn = Color(0x1FFFFFFF)
        baseBtnActive = Color(0xFFFA2D48)
        baseBtnActiveText = Color(0xFFFFFFFF)
    } else {
        baseBgTop = Color(ct.bgTop)
        baseBgBottom = Color(ct.bgBottom)
        baseGlow = Color(ct.bgGlow)
        baseAccent = Color(ct.accent)
        baseText = Color(ct.text)
        baseMuted = Color(ct.muted)
        baseFaint = Color(ct.faint)
        baseInk = Color(ct.ink)
        val rawSurface = Color(ct.surfaceBg)
        baseSurface = if (appearance.skin == RustifySkin.LiquidGlass) {
            rawSurface.copy(alpha = ct.glassTint.coerceIn(0.18f, 0.55f))
        } else {
            rawSurface
        }
        baseSurfaceHigh = lerp(baseSurface, Color.White, 0.08f)
        baseBorder = Color(ct.surfaceBorder)
        basePlayBg = Color(ct.playBg)
        basePlayColor = Color(ct.playColor)
        baseBtn = Color(ct.buttonBg)
        baseBtnActive = Color(ct.buttonActiveBg)
        baseBtnActiveText = Color(ct.buttonActiveColor)
    }

    val cardRadius = when (appearance.skin) {
        RustifySkin.LiquidGlass -> appearance.cornerRadiusDp.coerceAtLeast(16).dp
        RustifySkin.AppleMusic -> appearance.cornerRadiusDp.coerceAtLeast(14).dp
        RustifySkin.Spotify -> appearance.cornerRadiusDp.dp
    }
    val coverRadius = when (appearance.skin) {
        RustifySkin.LiquidGlass -> appearance.coverRadiusDp.coerceAtLeast(10).dp
        RustifySkin.AppleMusic -> appearance.coverRadiusDp.coerceAtLeast(8).dp
        RustifySkin.Spotify -> appearance.coverRadiusDp.dp
    }

    return ResolvedTheme(
        skin = appearance.skin,
        appearance = appearance,
        bgTop = baseBgTop,
        bgBottom = baseBgBottom,
        bgGlow = baseGlow,
        surface = baseSurface,
        surfaceHigh = baseSurfaceHigh,
        surfaceBorder = baseBorder,
        accent = baseAccent,
        textPrimary = baseText,
        textSecondary = baseMuted,
        textFaint = baseFaint,
        ink = baseInk,
        playBg = basePlayBg,
        playColor = basePlayColor,
        buttonBg = baseBtn,
        buttonActiveBg = baseBtnActive,
        buttonActiveColor = baseBtnActiveText,
        danger = Color(0xFFEF5350),
        cardRadius = cardRadius,
        coverRadius = coverRadius,
        isLight = false,
    )
}

val LocalRustifyTheme = staticCompositionLocalOf {
    resolveRustifyTheme(UiAppearancePrefs(), ColorThemeData.default())
}

val RustifySansFamily = FontFamily(
    Font(R.font.rustify_sans_regular, FontWeight.Normal),
    Font(R.font.rustify_sans_regular, FontWeight.Medium),
    Font(R.font.rustify_sans_bold, FontWeight.SemiBold),
    Font(R.font.rustify_sans_bold, FontWeight.Bold),
    Font(R.font.rustify_sans_display_extrabold, FontWeight.ExtraBold),
    Font(R.font.rustify_sans_display_extrabold, FontWeight.Black),
)

val RustifyDisplayFamily = FontFamily(
    Font(R.font.rustify_sans_regular, FontWeight.Normal),
    Font(R.font.rustify_sans_regular, FontWeight.Medium),
    Font(R.font.rustify_sans_display_bold, FontWeight.SemiBold),
    Font(R.font.rustify_sans_display_bold, FontWeight.Bold),
    Font(R.font.rustify_sans_display_extrabold, FontWeight.ExtraBold),
    Font(R.font.rustify_sans_display_extrabold, FontWeight.Black),
)

private fun buildTypography(scale: Float) = Typography(
    displayLarge = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (36f * scale).sp,
        lineHeight = (42f * scale).sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.8).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (30f * scale).sp,
        lineHeight = (36f * scale).sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.6).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (26f * scale).sp,
        lineHeight = (32f * scale).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (28f * scale).sp,
        lineHeight = (34f * scale).sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (24f * scale).sp,
        lineHeight = (30f * scale).sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (20f * scale).sp,
        lineHeight = (26f * scale).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = RustifyDisplayFamily,
        fontSize = (20f * scale).sp,
        lineHeight = (26f * scale).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (16f * scale).sp,
        lineHeight = (22f * scale).sp,
        fontWeight = FontWeight.Bold,
    ),
    titleSmall = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (14f * scale).sp,
        lineHeight = (20f * scale).sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (15f * scale).sp,
        lineHeight = (21f * scale).sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (14f * scale).sp,
        lineHeight = (20f * scale).sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (12.5f * scale).sp,
        lineHeight = (18f * scale).sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (14f * scale).sp,
        lineHeight = (18f * scale).sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (12f * scale).sp,
        lineHeight = (16f * scale).sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontFamily = RustifySansFamily,
        fontSize = (11f * scale).sp,
        lineHeight = (14f * scale).sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun RustifyTheme(
    appearance: UiAppearancePrefs = UiAppearancePrefs(),
    colorTheme: ColorThemeData? = null,
    content: @Composable () -> Unit,
) {
    val resolved = remember(appearance, colorTheme) {
        resolveRustifyTheme(appearance, colorTheme)
    }
    val typography = remember(appearance.density, appearance.uiScale) {
        buildTypography((appearance.density.scale * appearance.uiScale).coerceIn(0.70f, 1.35f))
    }
    val scheme = remember(resolved) {
        if (resolved.isLight) {
            lightColorScheme(
                primary = resolved.accent,
                onPrimary = resolved.ink,
                background = resolved.bgTop,
                onBackground = resolved.textPrimary,
                surface = resolved.surface,
                onSurface = resolved.textPrimary,
                surfaceVariant = resolved.surfaceHigh,
                onSurfaceVariant = resolved.textSecondary,
                outline = resolved.surfaceBorder,
                error = resolved.danger,
            )
        } else {
            darkColorScheme(
                primary = resolved.accent,
                onPrimary = resolved.ink,
                background = resolved.bgTop,
                onBackground = resolved.textPrimary,
                surface = resolved.surface,
                onSurface = resolved.textPrimary,
                surfaceVariant = resolved.surfaceHigh,
                onSurfaceVariant = resolved.textSecondary,
                outline = resolved.surfaceBorder,
                error = resolved.danger,
            )
        }
    }
    CompositionLocalProvider(LocalRustifyTheme provides resolved) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides typography.bodyLarge,
                content = content,
            )
        }
    }
}
