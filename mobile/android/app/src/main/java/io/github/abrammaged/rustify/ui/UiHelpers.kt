package io.github.abrammaged.rustify.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CoverArt(
    url: String?,
    round: Boolean,
    modifier: Modifier = Modifier,
    sizeHintDp: Int = 180,
    radiusOverride: Dp? = null,
) {
    val theme = LocalRustifyTheme.current
    val shape = if (round) CircleShape else RoundedCornerShape(radiusOverride ?: theme.coverRadius)
    val context = LocalContext.current
    val density = LocalDensity.current
    val qualityCap = theme.appearance.artworkQuality.maxPx
    val request = remember(url, sizeHintDp, qualityCap, density.density) {
        if (url.isNullOrBlank()) null
        else {
            val targetPx = (sizeHintDp * density.density).roundToInt().coerceIn(96, qualityCap)
            ImageRequest.Builder(context)
                .data(url)
                .size(targetPx, targetPx)
                .precision(Precision.INEXACT)
                .crossfade(!theme.appearance.reduceMotion)
                .build()
        }
    }
    var failed by remember(url) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(theme.surfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (request == null || failed) {
            Icon(
                imageVector = if (round) Icons.Rounded.Person else Icons.Rounded.Album,
                contentDescription = null,
                tint = theme.textSecondary,
                modifier = Modifier.size(28.dp),
            )
        } else {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Tactile Spotify-style spring press feedback (`0.96f` scale on press).
 * Automatically disabled when Reduce motion is enabled.
 */
fun Modifier.pressScale(scaleDown: Float = 0.96f): Modifier = composed {
    val reduce = LocalRustifyTheme.current.appearance.reduceMotion
    if (reduce) return@composed this
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.75f),
        label = "pressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                waitForUpOrCancellation()
                pressed = false
            }
        }
}

/**
 * Native Android Spotify animated 3-bar green playing indicator.
 * Bars smoothly bounce when [playing] is true and rest at a calm level when paused.
 */
@Composable
fun PlayingEqBars(
    playing: Boolean,
    color: Color = LocalRustifyTheme.current.accent,
    modifier: Modifier = Modifier.size(width = 14.dp, height = 13.dp),
) {
    val reduce = LocalRustifyTheme.current.appearance.reduceMotion
    val h1: Float
    val h2: Float
    val h3: Float
    if (playing && !reduce) {
        val inf = rememberInfiniteTransition(label = "eqBars")
        h1 = inf.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "b1",
        ).value
        h2 = inf.animateFloat(
            initialValue = 0.85f,
            targetValue = 0.22f,
            animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
            label = "b2",
        ).value
        h3 = inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
            label = "b3",
        ).value
    } else {
        h1 = 0.40f
        h2 = 0.75f
        h3 = 0.55f
    }
    Canvas(modifier = modifier) {
        val gap = size.width * 0.14f
        val bw = (size.width - gap * 2f) / 3f
        val heights = floatArrayOf(h1, h2, h3)
        for (i in 0..2) {
            val bh = (size.height * heights[i]).coerceAtLeast(2f)
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (bw + gap), size.height - bh),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2f, bw / 2f),
            )
        }
    }
}

/**
 * Exact 1:1 Android Spotify music scrub bar:
 * - Continuous thin `3 dp` rounded track with ZERO Material 3 track gaps
 * - Crisp `10 dp` white circular dot growing smoothly to `14 dp` while dragging
 * - Generous `34 dp` vertical touch target for effortless thumb scrubbing
 */
@Composable
fun SpotifySeekBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color(0x45FFFFFF),
    thumbColor: Color = Color.White,
) {
    val haptic = LocalHapticFeedback.current
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinish by rememberUpdatedState(onValueChangeFinished)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-4f)
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var dragging by remember { mutableStateOf(false) }
    val thumbRadius by animateDpAsState(
        targetValue = if (dragging) 7.dp else 5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.7f),
        label = "thumbRadius",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val nextFrac = (offset.x / w).coerceIn(0f, 1f)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnChange(valueRange.start + nextFrac * span)
                    currentOnFinish()
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val nextFrac = (offset.x / w).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnChange(valueRange.start + nextFrac * span)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val nextFrac = (change.position.x / w).coerceIn(0f, 1f)
                        currentOnChange(valueRange.start + nextFrac * span)
                    },
                    onDragEnd = {
                        dragging = false
                        currentOnFinish()
                    },
                    onDragCancel = {
                        dragging = false
                        currentOnFinish()
                    },
                )
            },
    ) {
        val cy = size.height / 2f
        val trackH = 3.2.dp.toPx()
        val r = trackH / 2f
        val thumbR = thumbRadius.toPx()
        val usableW = (size.width - thumbR * 2f).coerceAtLeast(1f)
        val thumbX = thumbR + frac * usableW

        // Continuous full-width inactive track (zero gaps!)
        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(0f, cy - r),
            size = Size(size.width, trackH),
            cornerRadius = CornerRadius(r, r),
        )
        // Continuous active progress track up to thumb center
        if (thumbX > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, cy - r),
                size = Size(thumbX.coerceAtMost(size.width), trackH),
                cornerRadius = CornerRadius(r, r),
            )
        }
        // Crisp circular white dot
        drawCircle(
            color = thumbColor,
            radius = thumbR,
            center = Offset(thumbX, cy),
        )
    }
}

@Composable
fun ThemeCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Surface(
        color = theme.surface,
        shape = RoundedCornerShape(theme.cardRadius.coerceAtLeast(10.dp)),
        border = BorderStroke(
            width = if (theme.isGlass) 1.dp else 0.75.dp,
            color = theme.surfaceBorder,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
fun SpotifyPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val theme = LocalRustifyTheme.current
    val bg = if (selected) theme.accent else theme.buttonBg
    val fg = if (selected) theme.ink else theme.textPrimary
    Surface(
        color = bg,
        shape = CircleShape,
        border = if (theme.isGlass && !selected) BorderStroke(1.dp, theme.surfaceBorder) else null,
        modifier = modifier
            .height(34.dp)
            .pressScale(0.95f)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SegmentedPills(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalRustifyTheme.current
    Surface(
        color = theme.buttonBg,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { (key, label) ->
                val active = key == selectedKey
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .background(if (active) theme.surfaceHigh else Color.Transparent)
                        .clickable { onSelect(key) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) theme.textPrimary else theme.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = theme.textPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = theme.ink,
                checkedTrackColor = theme.accent,
                uncheckedThumbColor = theme.textSecondary,
                uncheckedTrackColor = theme.buttonBg,
            ),
        )
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}

fun formatCount(n: Long): String = when {
    n >= 1_000_000 -> "%.0fM".format(n / 1_000_000.0)
    n >= 1_000 -> "%.1fK".format(n / 1_000.0)
    else -> n.toString()
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.0f MB".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/**
 * Fast cached dominant cover-art color extractor matching desktop Rustify's `cover_color`
 * (extracts a vivid accent directly from the album bitmap when Spotify's `track.color` is null).
 */
private val coverColorCache = LruCache<String, Int>(64)

@Composable
fun rememberCoverColor(artUrl: String?, fallbackRgb: Int?): Color? {
    val context = LocalContext.current
    val initial = remember(artUrl, fallbackRgb) {
        if (fallbackRgb != null) Color(fallbackRgb or 0xFF000000.toInt())
        else artUrl?.let { coverColorCache.get(it) }?.let { Color(it) }
    }
    var extracted by remember(artUrl, fallbackRgb) { mutableStateOf(initial) }

    LaunchedEffect(artUrl, fallbackRgb) {
        if (artUrl.isNullOrBlank()) {
            extracted = fallbackRgb?.let { Color(it or 0xFF000000.toInt()) }
            return@LaunchedEffect
        }
        val cached = coverColorCache.get(artUrl)
        if (cached != null) {
            extracted = Color(cached)
            return@LaunchedEffect
        }
        val sampled = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(artUrl)
                    .size(48, 48)
                    .allowHardware(false)
                    .build()
                val res = Coil.imageLoader(context).execute(req)
                val bmp = ((res as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                    ?: return@runCatching null
                extractDominantCoverArgb(bmp)
            }.getOrNull()
        }
        if (sampled != null) {
            coverColorCache.put(artUrl, sampled)
            extracted = Color(sampled)
        } else if (fallbackRgb != null) {
            extracted = Color(fallbackRgb or 0xFF000000.toInt())
        }
    }
    return extracted
}

/**
 * Computes a weighted dominant color from a small cover bitmap (favoring saturated mid-tone
 * pixels like Spotify's album palette, falling back to mean RGB for monochrome covers).
 */
private fun extractDominantCoverArgb(bmp: Bitmap): Int {
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return 0xFF535353.toInt()
    val pixels = IntArray(w * h)
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    var rW = 0.0
    var gW = 0.0
    var bW = 0.0
    var wSum = 0.0
    var rAll = 0.0
    var gAll = 0.0
    var bAll = 0.0
    var nAll = 0
    val hsv = FloatArray(3)
    for (i in pixels.indices step 2) {
        val px = pixels[i]
        if ((px ushr 24) < 128) continue
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        rAll += r
        gAll += g
        bAll += b
        nAll += 1
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        val sat = hsv[1]
        val v = hsv[2]
        if (v in 0.14f..0.94f && sat >= 0.18f) {
            val weight = (0.35 + sat * 2.2) * (1.0 - abs(v - 0.56f) * 0.7)
            rW += r * weight
            gW += g * weight
            bW += b * weight
            wSum += weight
        }
    }
    val (rf, gf, bf) = if (wSum > 0.5) {
        Triple((rW / wSum).toInt(), (gW / wSum).toInt(), (bW / wSum).toInt())
    } else if (nAll > 0) {
        Triple((rAll / nAll).toInt(), (gAll / nAll).toInt(), (bAll / nAll).toInt())
    } else {
        Triple(83, 83, 83)
    }
    return android.graphics.Color.rgb(rf.coerceIn(0, 255), gf.coerceIn(0, 255), bf.coerceIn(0, 255))
}

/**
 * Applies desktop Rustify's HSV value clamp (`spotify.rs::cover_color`) so white text stays readable.
 */
fun spotifyCoverTone(raw: Color, minV: Float = 0.25f, maxV: Float = 0.62f, satBoost: Float = 1.0f): Color {
    val hsv = FloatArray(3)
    val r = (raw.red * 255f).toInt().coerceIn(0, 255)
    val g = (raw.green * 255f).toInt().coerceIn(0, 255)
    val b = (raw.blue * 255f).toInt().coerceIn(0, 255)
    android.graphics.Color.RGBToHSV(r, g, b, hsv)
    hsv[1] = (hsv[1] * satBoost).coerceIn(0f, 0.92f)
    hsv[2] = hsv[2].coerceIn(minV, maxV)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * Musical key + Camelot notation helper matching desktop Rustify's `transpose.rs::MusicKey`.
 * Supports both Spotify Camelot codes (`"8A"`, `"5B"`) and note names (`"A minor"`, `"Eb major"`).
 */
object KeyTheory {
    private val MAJOR_NOTES = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "A♭", "A", "B♭", "B")
    private val MINOR_NOTES = listOf("C", "C♯", "D", "E♭", "E", "F", "F♯", "G", "G♯", "A", "B♭", "B")
    private val CAMELOT_MAJOR = listOf("8B", "3B", "10B", "5B", "12B", "7B", "2B", "9B", "4B", "11B", "6B", "1B")
    private val CAMELOT_MINOR = listOf("5A", "12A", "7A", "2A", "9A", "4A", "11A", "6A", "1A", "8A", "3A", "10A")

    data class ParsedKey(val pitchClass: Int, val minor: Boolean)

    fun parse(raw: String): ParsedKey? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val upper = s.uppercase()
        if (upper.length in 2..3 && (upper.endsWith("A") || upper.endsWith("B"))) {
            val minor = upper.endsWith("A")
            val num = upper.dropLast(1).toIntOrNull()
            if (num != null && num in 1..12) {
                val home = if (minor) 9 else 0
                val root = ((home + 7 * (num - 8)) % 12 + 12) % 12
                return ParsedKey(root, minor)
            }
        }
        val minor = s.endsWith("m") || s.contains("minor", ignoreCase = true) || s.contains("min", ignoreCase = true)
        val head = s.replace("minor", "", true)
            .replace("major", "", true)
            .replace("min", "", true)
            .replace("maj", "", true)
            .trim()
            .removeSuffix("m")
            .trim()
        val pc = when (head.uppercase()) {
            "C", "B#", "B♯" -> 0
            "C#", "DB", "C♯", "D♭" -> 1
            "D" -> 2
            "D#", "EB", "D♯", "E♭" -> 3
            "E", "FB", "F♭" -> 4
            "F", "E#", "E♯" -> 5
            "F#", "GB", "F♯", "G♭" -> 6
            "G" -> 7
            "G#", "AB", "G♯", "A♭" -> 8
            "A" -> 9
            "A#", "BB", "A♯", "B♭" -> 10
            "B", "CB", "C♭" -> 11
            else -> return null
        }
        return ParsedKey(pc, minor)
    }

    fun nameOf(parsed: ParsedKey): String {
        val notes = if (parsed.minor) MINOR_NOTES else MAJOR_NOTES
        return "${notes[parsed.pitchClass]} ${if (parsed.minor) "minor" else "major"}"
    }

    fun format(raw: String, semitones: Int): Pair<String, String> {
        val parsed = parse(raw) ?: return (if (semitones == 0) "Key" else "%+d st".format(semitones)) to ""
        val shifted = ((parsed.pitchClass + semitones) % 12 + 12) % 12
        val shiftedKey = ParsedKey(shifted, parsed.minor)
        val camelot = if (parsed.minor) CAMELOT_MINOR[shifted] else CAMELOT_MAJOR[shifted]
        return nameOf(shiftedKey) to camelot
    }

    /** Exact desktop Camelot wheel badge color (`mixer.rs::key_chip`): Spotify hex or HSV(place / 12, 0.45, 1.0). */
    fun camelotColor(camelot: String, spotifyRgb: Int?): Color {
        if (spotifyRgb != null) return Color(spotifyRgb or 0xFF000000.toInt())
        val place = camelot.trimEnd('A', 'B', 'a', 'b').toFloatOrNull() ?: 0f
        val hue = ((place / 12f) * 360f) % 360f
        return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.45f, 1.0f)))
    }

    fun shortestDelta(basePitchClass: Int, targetPitchClass: Int): Int {
        val diff = ((targetPitchClass - basePitchClass) % 12 + 12) % 12
        return if (diff > 6) diff - 12 else diff
    }
}

/**
 * Formats a playback speed like `1.0f -> "1"`, `1.25f -> "1.25"` using [java.util.Locale.US]
 * so comma-decimal locales never render `"1,×"`.
 */
fun formatSpeedLabel(speed: Float): String =
    String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')

/**
 * Slices a lyric line using Rust's UTF-8 byte offsets ([io.github.abrammaged.rustify.LyricSyllable.start])
 * instead of UTF-16 char indices, preserving leading prefixes and multibyte CJK/Arabic/curly quotes.
 */
fun sliceUtf8Syllables(
    words: String,
    syllables: List<io.github.abrammaged.rustify.LyricSyllable>,
): List<Pair<String, io.github.abrammaged.rustify.LyricSyllable?>> {
    if (words.isEmpty() || syllables.isEmpty()) return emptyList()
    val utf8 = words.toByteArray(Charsets.UTF_8)
    val len = utf8.size
    val out = ArrayList<Pair<String, io.github.abrammaged.rustify.LyricSyllable?>>(syllables.size + 1)
    val firstStart = syllables.first().start.coerceIn(0, len)
    if (firstStart > 0) {
        out.add(String(utf8, 0, firstStart, Charsets.UTF_8) to null)
    }
    for (i in syllables.indices) {
        val s = syllables[i]
        val startByte = s.start.coerceIn(0, len)
        val endByte = (if (i + 1 < syllables.size) syllables[i + 1].start else len).coerceIn(startByte, len)
        if (endByte <= startByte) continue
        out.add(String(utf8, startByte, endByte - startByte, Charsets.UTF_8) to s)
    }
    return out
}
