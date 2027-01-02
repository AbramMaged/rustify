package io.github.abrammaged.rustify

import android.content.Context
import androidx.compose.runtime.Immutable

enum class RustifySkin(
    val id: String,
    val label: String,
    val author: String,
    val official: Boolean,
    val description: String,
) {
    Spotify(
        id = "spotify",
        label = "Spotify",
        author = "Davidonchik",
        official = true,
        description = "Exact Android Spotify layout, pills, 2×4 shortcuts, cover gradients, and floating mini-player.",
    ),
    LiquidGlass(
        id = "liquid-glass",
        label = "Liquid Glass",
        author = "Davidonchik",
        official = true,
        description = "Clear frosted glass surfaces over the blurred cover of the playing song.",
    ),
    AppleMusic(
        id = "apple-music",
        label = "Apple Music",
        author = "Glongq",
        official = false,
        description = "Large rounded covers, album-tinted pages, capsule mini-player, and dark or light mode.",
    );

    companion object {
        fun fromId(id: String?): RustifySkin =
            entries.firstOrNull { it.id == id } ?: Spotify
    }
}

enum class LyricHighlightMode(val id: String, val label: String) {
    Word("word", "By word"),
    Line("line", "By line"),
    Fill("fill", "Fill");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Fill
    }
}

enum class LyricTextSize(val id: String, val label: String, val sp: Int) {
    Small("small", "Small", 18),
    Normal("normal", "Normal", 22),
    Large("large", "Large", 26);

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Normal
    }
}

enum class DensityPreset(val id: String, val label: String, val scale: Float) {
    Dense("dense", "Dense", 0.90f),
    Default("default", "Default", 1.00f),
    Spacious("spacious", "Spacious", 1.12f);

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Default
    }
}

enum class ArtworkQuality(val id: String, val label: String, val maxPx: Int) {
    Low("low", "Low", 180),
    Default("default", "Default", 360),
    Highest("highest", "Highest", 640);

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: Default
    }
}

@Immutable
data class UiAppearancePrefs(
    val skin: RustifySkin = RustifySkin.Spotify,
    val colorThemeId: String = "default",
    val appleLightMode: Boolean = false,
    val coverColorStrength: Float = 1.0f,
    val cornerRadiusDp: Int = 8,
    val coverRadiusDp: Int = 6,
    val density: DensityPreset = DensityPreset.Default,
    val uiScale: Float = 1.0f,
    val snow: Boolean = false,
    val libraryGrid: Boolean = false,
    val artworkQuality: ArtworkQuality = ArtworkQuality.Default,
    val reduceMotion: Boolean = false,
    val canvasEnabled: Boolean = true,
    val lyricSize: LyricTextSize = LyricTextSize.Normal,
    val lyricMode: LyricHighlightMode = LyricHighlightMode.Fill,
    val lyricFurigana: Boolean = true,
    val lyricRoman: Boolean = false,
    val lyricOffsetMs: Int = 0,
)

object ThemePreferences {
    private const val PREFS = "rustify_ui_prefs"

    fun load(context: Context): UiAppearancePrefs {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return UiAppearancePrefs(
            skin = RustifySkin.fromId(p.getString("skin", "spotify")),
            colorThemeId = p.getString("color_theme", "default") ?: "default",
            appleLightMode = p.getBoolean("apple_light", false),
            coverColorStrength = p.getFloat("cover_color", 1.0f).coerceIn(0f, 1f),
            cornerRadiusDp = p.getInt("corner_radius", 8).coerceIn(0, 24),
            coverRadiusDp = p.getInt("cover_radius", 6).coerceIn(0, 20),
            density = DensityPreset.fromId(p.getString("density", "default")),
            uiScale = p.getFloat("ui_scale", 1.0f).coerceIn(0.70f, 1.30f),
            snow = p.getBoolean("snow", false),
            libraryGrid = p.getBoolean("library_grid", false),
            artworkQuality = ArtworkQuality.fromId(p.getString("artwork_quality", "default")),
            reduceMotion = p.getBoolean("reduce_motion", false),
            canvasEnabled = p.getBoolean("canvas", true),
            lyricSize = LyricTextSize.fromId(p.getString("lyric_size", "normal")),
            lyricMode = LyricHighlightMode.fromId(p.getString("lyric_mode", "fill")),
            lyricFurigana = p.getBoolean("lyric_furigana", true),
            lyricRoman = p.getBoolean("lyric_roman", false),
            lyricOffsetMs = p.getInt("lyric_offset_ms", 0).coerceIn(-5000, 5000),
        )
    }

    fun save(context: Context, prefs: UiAppearancePrefs) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("skin", prefs.skin.id)
            .putString("color_theme", prefs.colorThemeId)
            .putBoolean("apple_light", prefs.appleLightMode)
            .putFloat("cover_color", prefs.coverColorStrength)
            .putInt("corner_radius", prefs.cornerRadiusDp)
            .putInt("cover_radius", prefs.coverRadiusDp)
            .putString("density", prefs.density.id)
            .putFloat("ui_scale", prefs.uiScale)
            .putBoolean("snow", prefs.snow)
            .putBoolean("library_grid", prefs.libraryGrid)
            .putString("artwork_quality", prefs.artworkQuality.id)
            .putBoolean("reduce_motion", prefs.reduceMotion)
            .putBoolean("canvas", prefs.canvasEnabled)
            .putString("lyric_size", prefs.lyricSize.id)
            .putString("lyric_mode", prefs.lyricMode.id)
            .putBoolean("lyric_furigana", prefs.lyricFurigana)
            .putBoolean("lyric_roman", prefs.lyricRoman)
            .putInt("lyric_offset_ms", prefs.lyricOffsetMs)
            .apply()
    }
}
