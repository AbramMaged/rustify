package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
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
    Box(
        modifier = modifier
            .clip(shape)
            .background(theme.surfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (request == null) {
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
                modifier = Modifier.fillMaxSize(),
            )
        }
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
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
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
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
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
 * Musical key + Camelot notation helper matching desktop Rustify's Transpose piano popup.
 * Handles strings like "Am", "A minor", "C", "C major", "F#m", "Bb".
 */
object KeyTheory {
    private val NOTE_NAMES = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")
    // Camelot index for major (B) and minor (A) by pitch class 0..11 (C=0..B=11).
    private val CAMELOT_MAJOR = listOf("8B", "3B", "10B", "5B", "12B", "7B", "2B", "9B", "4B", "11B", "6B", "1B")
    private val CAMELOT_MINOR = listOf("5A", "12A", "7A", "2A", "9A", "4A", "11A", "6A", "1A", "8A", "3A", "10A")

    data class ParsedKey(val pitchClass: Int, val minor: Boolean)

    fun parse(raw: String): ParsedKey? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val minor = s.endsWith("m") || s.contains("minor", ignoreCase = true) || s.contains("min", ignoreCase = true)
        val head = s.replace("minor", "", true)
            .replace("major", "", true)
            .replace("min", "", true)
            .replace("maj", "", true)
            .trim()
            .removeSuffix("m")
            .trim()
        val pc = when (head.uppercase()) {
            "C", "B#" -> 0
            "C#", "DB", "C♯", "D♭" -> 1
            "D" -> 2
            "D#", "EB", "D♯", "E♭" -> 3
            "E", "FB" -> 4
            "F", "E#" -> 5
            "F#", "GB", "F♯", "G♭" -> 6
            "G" -> 7
            "G#", "AB", "G♯", "A♭" -> 8
            "A" -> 9
            "A#", "BB", "A♯", "B♭" -> 10
            "B", "CB" -> 11
            else -> return null
        }
        return ParsedKey(pc, minor)
    }

    fun format(raw: String, semitones: Int): Pair<String, String> {
        val parsed = parse(raw) ?: return (if (semitones == 0) "Key" else "%+d st".format(semitones)) to ""
        val shifted = ((parsed.pitchClass + semitones) % 12 + 12) % 12
        val name = "${NOTE_NAMES[shifted]} ${if (parsed.minor) "minor" else "major"}"
        val camelot = if (parsed.minor) CAMELOT_MINOR[shifted] else CAMELOT_MAJOR[shifted]
        return name to camelot
    }

    fun pitchClassFor(raw: String, semitones: Int): Int {
        val base = parse(raw)?.pitchClass ?: 0
        return ((base + semitones) % 12 + 12) % 12
    }

    fun shortestDelta(basePitchClass: Int, targetPitchClass: Int): Int {
        val diff = ((targetPitchClass - basePitchClass) % 12 + 12) % 12
        return if (diff > 6) diff - 12 else diff
    }
}
