package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.DetailRoute
import io.github.abrammaged.rustify.EqConstants
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.Track
import io.github.abrammaged.rustify.UiState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 1:1 Desktop Rustify Equalizer sheet:
 * - Header: Equalizer + Selected output | Basic / Pro + toggle
 * - Row 2: Compact Preset dropdown (all 22 presets) + Reset pill
 * - Graph: +6 / 0 / -6 dB left axis, vertical gridlines, live 60/30-bar reactive FFT capsule
 *   spectrum behind flat-edged smooth curve with solid white nodes (double-tap band to reset)
 * - Footer: Response / Spectrum toggle, Auto preamp + Limiter on, Effect dropdown + hint
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val audio = ui.audioSettings
    val spectrum by vm.eqSpectrum.collectAsState()
    var showSpectrum by remember { mutableStateOf(true) }
    var presetMenuOpen by remember { mutableStateOf(false) }
    var effectMenuOpen by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF23222B),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar: Equalizer + Selected output | Basic/Pro + Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        "Equalizer",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Icon(
                        Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = Color(0x99FFFFFF),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        "Selected output",
                        fontSize = 12.sp,
                        color = Color(0x99FFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SegmentedPills(
                        options = listOf("basic" to "Basic", "pro" to "Pro"),
                        selectedKey = if (audio.eqPro) "pro" else "basic",
                        onSelect = { mode -> vm.updateEqualizer(pro = mode == "pro") },
                    )
                    Switch(
                        checked = audio.eqEnabled,
                        onCheckedChange = { vm.updateEqualizer(enabled = it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = theme.accent,
                            uncheckedThumbColor = Color(0xCCFFFFFF),
                            uncheckedTrackColor = Color(0xFF3A3846),
                        ),
                    )
                }
            }

            // Row 2: Compact Preset Dropdown + Reset pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box {
                    Surface(
                        color = Color(0xFF2E2C38),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0x1CFFFFFF)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { presetMenuOpen = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                audio.eqPreset,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Icon(
                                Icons.Rounded.UnfoldMore,
                                contentDescription = "Choose preset",
                                tint = Color(0xAAFFFFFF),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = presetMenuOpen,
                        onDismissRequest = { presetMenuOpen = false },
                        containerColor = Color(0xFF2A2835),
                    ) {
                        EqConstants.PRESETS.forEach { (name, basic6) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        name,
                                        color = if (audio.eqPreset == name) theme.accent else Color.White,
                                        fontWeight = if (audio.eqPreset == name) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    presetMenuOpen = false
                                    vm.updateEqualizer(
                                        enabled = true,
                                        gains = EqConstants.expandBasicTo12(basic6),
                                        preset = name,
                                    )
                                },
                            )
                        }
                    }
                }

                Surface(
                    color = Color(0xFF33313E),
                    shape = CircleShape,
                    modifier = Modifier
                        .pressScale(0.95f)
                        .clip(CircleShape)
                        .clickable {
                            vm.updateEqualizer(
                                gains = List(12) { 0f },
                                preset = "Flat",
                                effect = "none",
                            )
                        },
                ) {
                    Text(
                        "Reset",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            // Desktop-exact EQ Graph with left dB/Hz axis, vertical gridlines, and live 60/30-bar spectrum
            DesktopEqGraph(
                gains12 = audio.eqGains,
                pro = audio.eqPro,
                enabled = audio.eqEnabled,
                accent = theme.accent,
                spectrum = if (showSpectrum && player.isPlaying) spectrum else emptyList(),
                onChange = { next12, persist ->
                    vm.updateEqualizer(
                        enabled = true,
                        gains = next12,
                        preset = "Custom",
                        persist = persist,
                    )
                },
            )

            // Hint + Response / Spectrum pill toggles (matching desktop bottom-right pills)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (showSpectrum && !player.isPlaying) {
                        "Play on Rustify to see the spectrum"
                    } else {
                        "${if (audio.eqPro) 12 else 6} bands · Drag · Double-tap to reset"
                    },
                    fontSize = 11.5.sp,
                    color = Color(0x99FFFFFF),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EqModeChip(
                        label = "Response",
                        active = !showSpectrum,
                        onClick = { showSpectrum = false },
                    )
                    EqModeChip(
                        label = "Spectrum",
                        active = showSpectrum,
                        onClick = { showSpectrum = true },
                    )
                }
            }

            // Auto preamp + Limiter row (matching desktop Screenshot)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Switch(
                            checked = audio.eqAutoPreamp,
                            onCheckedChange = { vm.updateEqualizer(autoPreamp = it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = theme.accent,
                                uncheckedThumbColor = Color(0xCCFFFFFF),
                                uncheckedTrackColor = Color(0xFF3A3846),
                            ),
                        )
                        Text(
                            "Auto preamp",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Text(
                            "${if (abs(audio.eqPreampDb) < 0.05f) "0" else "%.1f".format(audio.eqPreampDb)} dB",
                            fontSize = 13.sp,
                            color = Color(0x99FFFFFF),
                        )
                    }
                    Text("Limiter on", fontSize = 12.sp, color = Color(0x99FFFFFF))
                }
                if (!audio.eqAutoPreamp) {
                    SpotifySeekBar(
                        value = audio.eqPreampDb,
                        valueRange = -18f..6f,
                        onValueChange = { vm.updateEqualizer(preampDb = it, persist = false) },
                        onValueChangeFinished = { vm.updateEqualizer(persist = true) },
                        activeColor = theme.accent,
                        inactiveColor = Color(0x33FFFFFF),
                    )
                }
            }

            // Effect dropdown row (matching desktop Screenshot)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Effect", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                val effectLabel = EqConstants.EFFECTS.firstOrNull { it.first == audio.eqEffect }?.second ?: "None"
                Box {
                    Surface(
                        color = Color(0xFF2E2C38),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0x1CFFFFFF)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { effectMenuOpen = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(effectLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Icon(
                                Icons.Rounded.UnfoldMore,
                                contentDescription = "Choose sound effect",
                                tint = Color(0xAAFFFFFF),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = effectMenuOpen,
                        onDismissRequest = { effectMenuOpen = false },
                        containerColor = Color(0xFF2A2835),
                    ) {
                        EqConstants.EFFECTS.forEach { (key, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        color = if (audio.eqEffect == key) theme.accent else Color.White,
                                        fontWeight = if (audio.eqEffect == key) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    effectMenuOpen = false
                                    vm.updateEqualizer(enabled = true, effect = key)
                                },
                            )
                        }
                    }
                }
                Text(
                    "Optional sound effect",
                    fontSize = 12.sp,
                    color = Color(0x88FFFFFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun EqModeChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (active) Color(0xFFE7E2F7) else Color(0xFF33313E),
        shape = CircleShape,
        modifier = Modifier
            .pressScale(0.95f)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) Color(0xFF1A1822) else Color(0xCCFFFFFF),
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DesktopEqGraph(
    gains12: List<Float>,
    pro: Boolean,
    enabled: Boolean,
    accent: Color,
    spectrum: List<Float>,
    onChange: (List<Float>, Boolean) -> Unit,
) {
    val indices = if (pro) (0 until 12).toList() else EqConstants.BASIC_INDICES
    val labels = if (pro) {
        listOf("30", "60", "95", "150", "250", "400", "630", "1k", "2.4k", "4.8k", "8k", "15k")
    } else {
        listOf("60", "150", "400", "1k", "2.4k", "15k")
    }
    var activeBand by remember { mutableIntStateOf(-1) }
    val axisW = 24.dp

    fun bandIndexAt(x: Float, width: Float): Int {
        val step = width / indices.size.toFloat()
        return ((x / step - 0.5f).roundToInt()).coerceIn(0, indices.lastIndex)
    }

    fun updateAt(offset: Offset, width: Float, height: Float, persist: Boolean) {
        if (width <= 1f || height <= 1f) return
        val localIdx = if (activeBand in indices.indices) activeBand else bandIndexAt(offset.x, width).also { activeBand = it }
        val padY = 10f
        val usableH = (height - padY * 2f).coerceAtLeast(1f)
        val frac = ((offset.y - padY) / usableH).coerceIn(0f, 1f)
        val db = ((0.5f - frac) * 2f * EqConstants.MAX_DB).coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB)
        val next = gains12.toMutableList()
        next[indices[localIdx]] = (db * 2f).roundToInt() / 2f
        onChange(next, persist)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Top dB readout row
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("dB", fontSize = 10.sp, color = Color(0x88FFFFFF), modifier = Modifier.width(axisW))
            Row(modifier = Modifier.weight(1f)) {
                indices.forEach { bandIdx ->
                    val v = gains12.getOrElse(bandIdx) { 0f }
                    val txt = when {
                        abs(v) < 0.25f -> "0"
                        v > 0f -> "+${v.roundToInt()}"
                        else -> "${v.roundToInt()}"
                    }
                    Text(
                        text = txt,
                        fontSize = if (pro) 9.5.sp else 11.5.sp,
                        fontWeight = if (abs(v) >= 0.5f) FontWeight.Bold else FontWeight.Medium,
                        color = if (abs(v) >= 0.5f) Color.White else Color(0xAAFFFFFF),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Left +6/0/-6 axis + interactive Canvas
        Row(modifier = Modifier.fillMaxWidth().height(168.dp)) {
            Column(
                modifier = Modifier.width(axisW).fillMaxHeight().padding(vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("+6", fontSize = 10.sp, color = Color(0x88FFFFFF))
                Text("0", fontSize = 10.sp, color = Color(0x88FFFFFF))
                Text("-6", fontSize = 10.sp, color = Color(0x88FFFFFF))
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(indices, gains12) {
                        detectTapGestures(
                            onTap = { offset ->
                                activeBand = -1
                                updateAt(offset, size.width.toFloat(), size.height.toFloat(), persist = true)
                                activeBand = -1
                            },
                            onDoubleTap = { offset ->
                                val idx = bandIndexAt(offset.x, size.width.toFloat())
                                val next = gains12.toMutableList()
                                next[indices[idx]] = 0f
                                onChange(next, true)
                            },
                        )
                    }
                    .pointerInput(indices, gains12) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                activeBand = -1
                                updateAt(offset, size.width.toFloat(), size.height.toFloat(), persist = false)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                updateAt(change.position, size.width.toFloat(), size.height.toFloat(), persist = false)
                            },
                            onDragEnd = {
                                activeBand = -1
                                onChange(gains12, true)
                            },
                            onDragCancel = { activeBand = -1 },
                        )
                    },
            ) {
                val w = size.width
                val h = size.height
                val padY = 10f
                val usableH = (h - padY * 2f).coerceAtLeast(1f)
                val midY = h / 2f
                val stepX = w / indices.size.toFloat()

                // Horizontal gridlines matching desktop (`equalizer.rs::grid`: -6, -3, 0, +3, +6)
                for (i in -2..2) {
                    val y = midY - (i / 2f) * (usableH * 0.5f)
                    val alpha = when (i) {
                        -2 -> 0.22f
                        0 -> 0.16f
                        else -> 0.06f
                    }
                    drawLine(
                        color = Color.White.copy(alpha = alpha),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f,
                    )
                }

                // Vertical faint band gridlines
                indices.indices.forEach { i ->
                    val x = (i + 0.5f) * stepX
                    drawLine(
                        color = Color.White.copy(alpha = 0.055f),
                        start = Offset(x, padY),
                        end = Offset(x, h - padY),
                        strokeWidth = 1f,
                    )
                }

                // Exact desktop live capsule spectrum bars behind the curve (`equalizer.rs::live_bars`)
                if (spectrum.isNotEmpty()) {
                    val pitch = w / spectrum.size.toFloat()
                    val barW = (pitch * 0.62f).coerceAtMost(10.dp.toPx())
                    val floor = h - padY
                    val range = usableH
                    spectrum.forEachIndexed { i, rawLevel ->
                        val level = rawLevel.coerceIn(0f, 1f)
                        val barH = (level * range).coerceAtLeast(2f)
                        val cx = (i + 0.5f) * pitch
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.05f + 0.22f * level),
                                    Color.White.copy(alpha = 0.035f),
                                ),
                                startY = floor - barH,
                                endY = floor,
                            ),
                            topLeft = Offset(cx - barW * 0.5f, floor - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f),
                        )
                    }
                }

                // Band node coordinates
                val pts = indices.mapIndexed { i, bandIdx ->
                    val x = (i + 0.5f) * stepX
                    val db = gains12.getOrElse(bandIdx) { 0f }.coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB)
                    val y = midY - (db / EqConstants.MAX_DB) * (usableH * 0.5f)
                    Offset(x, y)
                }

                if (pts.size >= 2) {
                    val strokePath = Path().apply {
                        // Flat horizontal lead-in from left edge to first band (matches desktop screenshot)
                        moveTo(0f, pts.first().y)
                        lineTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val cx = (p0.x + p1.x) * 0.5f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                        // Flat horizontal lead-out from last band to right edge
                        lineTo(w, pts.last().y)
                    }
                    val fillPath = Path().apply {
                        addPath(strokePath)
                        lineTo(w, h - padY)
                        lineTo(0f, h - padY)
                        close()
                    }
                    val curveColor = if (enabled) accent else Color(0xFF8A8796)
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(curveColor.copy(alpha = 0.34f), curveColor.copy(alpha = 0.05f)),
                            startY = padY,
                            endY = h - padY,
                        ),
                    )
                    drawPath(
                        path = strokePath,
                        color = curveColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )

                    val nodeR = if (pro) 5.5.dp.toPx() else 6.5.dp.toPx()
                    pts.forEachIndexed { i, pt ->
                        if (i == activeBand) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.25f),
                                radius = nodeR * 1.75f,
                                center = pt,
                            )
                        }
                        drawCircle(
                            color = if (enabled) Color.White else Color(0xFFB5B2C2),
                            radius = nodeR,
                            center = pt,
                        )
                    }
                }
            }
        }

        // Bottom Hz axis row
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Hz", fontSize = 10.sp, color = Color(0x88FFFFFF), modifier = Modifier.width(axisW))
            Row(modifier = Modifier.weight(1f)) {
                labels.forEach { hz ->
                    Text(
                        text = hz,
                        fontSize = if (pro) 9.sp else 11.sp,
                        color = Color(0x99FFFFFF),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * 1:1 Desktop Piano Key / Scale Transpose popup + Tempo / Vinyl + A-B Repeat + Podcast Speed sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransposeTempoSheet(
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val extras = ui.playbackExtras
    val track = player.nowPlaying
    val tempo = ui.currentTempo
    val isEpisode = track?.uri?.startsWith("spotify:episode:") == true
    var transposeForAll by remember { mutableStateOf(extras.transposeAll != 0 && extras.transposeSong == 0) }
    var tempoForAll by remember { mutableStateOf(extras.paceAll != 1f || extras.paceAllBpm != null) }

    val activeSemitones = if (transposeForAll) extras.transposeAll else extras.transposeSong
    val (keyTitle, camelot) = remember(tempo?.key, activeSemitones) {
        KeyTheory.format(tempo?.key.orEmpty(), activeSemitones)
    }
    val basePitchClass = remember(tempo?.key) { KeyTheory.parse(tempo?.key.orEmpty())?.pitchClass ?: 0 }
    val activePitchClass = remember(basePitchClass, activeSemitones) {
        ((basePitchClass + activeSemitones) % 12 + 12) % 12
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF23222B),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (isEpisode) {
                Text("Podcast Speed", style = MaterialTheme.typography.titleLarge, color = Color.White)
                ThemeCard {
                    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(speeds) { sp ->
                            SpotifyPill(
                                label = "${"%.2f".format(sp).trimEnd('0').trimEnd('.')}×",
                                selected = abs(extras.podcastPace - sp) < 0.03f,
                                onClick = { vm.setPodcastPace(sp) },
                            )
                        }
                    }
                }
            } else {
                // Exact desktop Piano Key / Scale card (matching user's `A minor · 8A` screenshot!)
                Surface(
                    color = Color(0xFF34323F),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0x1EFFFFFF)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    keyTitle,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                )
                                Text(
                                    when {
                                        activeSemitones == 0 -> "As recorded"
                                        activeSemitones > 0 -> "+$activeSemitones semitones"
                                        else -> "$activeSemitones semitones"
                                    },
                                    fontSize = 13.5.sp,
                                    color = Color(0x99FFFFFF),
                                )
                            }
                            if (camelot.isNotEmpty()) {
                                Surface(
                                    color = theme.accent,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        camelot,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = theme.ink,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        DesktopSplitOctavePiano(
                            activePitchClass = activePitchClass,
                            accent = theme.accent,
                            onSelectPitchClass = { targetPc ->
                                val delta = KeyTheory.shortestDelta(basePitchClass, targetPc)
                                if (transposeForAll) {
                                    vm.setTranspose(all = delta)
                                } else {
                                    vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = delta)
                                }
                            },
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Surface(
                                color = if (activeSemitones == 0) Color(0xFFEAE5F7) else Color(0xFF474456),
                                shape = CircleShape,
                                modifier = Modifier
                                    .pressScale(0.95f)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (transposeForAll) vm.setTranspose(all = 0)
                                        else vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = 0)
                                    },
                            ) {
                                Text(
                                    "Auto",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeSemitones == 0) Color(0xFF181620) else Color.White,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val next = (activeSemitones - 1).coerceAtLeast(-12)
                                        if (transposeForAll) vm.setTranspose(all = next)
                                        else vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = next)
                                    },
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Down semitone", tint = Color(0xCCFFFFFF))
                                }
                                Text(
                                    text = if (activeSemitones > 0) "+$activeSemitones" else "$activeSemitones",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                )
                                IconButton(
                                    onClick = {
                                        val next = (activeSemitones + 1).coerceAtMost(12)
                                        if (transposeForAll) vm.setTranspose(all = next)
                                        else vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = next)
                                    },
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Up semitone", tint = Color(0xCCFFFFFF))
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { transposeForAll = !transposeForAll },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("For all songs", fontSize = 15.sp, color = Color(0xE6FFFFFF))
                            Switch(
                                checked = transposeForAll,
                                onCheckedChange = { transposeForAll = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = theme.accent,
                                    uncheckedThumbColor = Color(0xFF8C899A),
                                    uncheckedTrackColor = Color(0xFF474556),
                                ),
                            )
                        }
                    }
                }

                // Tempo & Vinyl card
                ThemeCard {
                    val baseBpm = tempo?.bpm?.takeIf { it > 0f } ?: 120f
                    val currentPace = if (tempoForAll) extras.paceAll else extras.paceSong
                    val displayBpm = (extras.paceAllBpm?.takeIf { tempoForAll } ?: (baseBpm * currentPace)).roundToInt()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Tempo", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                if (extras.paceUnit == "bpm") "$displayBpm BPM" else "${(currentPace * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.accent,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SegmentedPills(
                                options = listOf("bpm" to "BPM", "percent" to "%"),
                                selectedKey = extras.paceUnit,
                                onSelect = { unit -> vm.setTempo(unit = unit) },
                            )
                            SpotifyPill(
                                label = "100%",
                                selected = abs(currentPace - 1f) < 0.01f && (!tempoForAll || extras.paceAllBpm == null),
                                onClick = {
                                    if (tempoForAll) vm.setTempo(all = 1f, clearAllBpm = true)
                                    else vm.setTempo(trackUri = track?.uri, songPace = 1f)
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SpotifySeekBar(
                        value = currentPace.coerceIn(0.5f, 2.0f),
                        valueRange = 0.5f..2.0f,
                        onValueChange = { v ->
                            val snapped = (v * 20f).roundToInt() / 20f
                            if (tempoForAll) vm.setTempo(all = snapped, clearAllBpm = true)
                            else vm.setTempo(trackUri = track?.uri, songPace = snapped)
                        },
                        onValueChangeFinished = {},
                        activeColor = theme.accent,
                        inactiveColor = Color(0x33FFFFFF),
                    )
                    SettingToggleRow(
                        title = "For all songs",
                        checked = tempoForAll,
                        onCheckedChange = { tempoForAll = it },
                    )
                    SettingToggleRow(
                        title = "Vinyl",
                        subtitle = "Pitch follows speed like a turntable",
                        checked = extras.vinyl,
                        onCheckedChange = { vm.setTempo(vinyl = it) },
                    )
                }
            }

            // A-B Repeat card
            ThemeCard {
                Text("A–B Repeat", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpotifyPill(
                        label = player.abAMs?.let { "A · ${formatDuration(it)}" } ?: "Set A",
                        selected = player.abAMs != null,
                        onClick = { vm.setAbRepeat("a") },
                        modifier = Modifier.weight(1f),
                    )
                    SpotifyPill(
                        label = player.abBMs?.let { "B · ${formatDuration(it)}" } ?: "Set B",
                        selected = player.abBMs != null,
                        onClick = { vm.setAbRepeat("b") },
                        modifier = Modifier.weight(1f),
                    )
                    SpotifyPill(
                        label = "Clear",
                        selected = false,
                        onClick = { vm.setAbRepeat("clear") },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

/**
 * Exact 1:1 desktop split-group 1-octave Piano keyboard (`C-D-E` + split gap + `F-G-A-B`),
 * rounded keys on all 4 corners, elevated black keys, active highlight + bottom dot.
 */
@Composable
private fun DesktopSplitOctavePiano(
    activePitchClass: Int,
    accent: Color,
    onSelectPitchClass: (Int) -> Unit,
) {
    val leftGroup = listOf(0, 2, 4) // C, D, E
    val rightGroup = listOf(5, 7, 9, 11) // F, G, A, B
    val keyGap = 2.dp
    val groupGap = 6.dp
    val activeFill = Color(0xFFF3B7B2).let { soft ->
        // Blend softly with theme accent so it always harmonizes with the chosen color theme
        androidx.compose.ui.graphics.lerp(soft, accent, 0.55f)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp),
    ) {
        val totalGaps = keyGap * 5 + groupGap
        val whiteW = (maxWidth - totalGaps) / 7f
        val blackW = whiteW * 0.64f
        val blackH = 74.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left group: C, D, E
            Row(horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                leftGroup.forEach { pc ->
                    WhitePianoKey(
                        width = whiteW,
                        active = activePitchClass == pc,
                        activeFill = activeFill,
                        onClick = { onSelectPitchClass(pc) },
                    )
                }
            }
            Spacer(Modifier.width(groupGap))
            // Right group: F, G, A, B
            Row(horizontalArrangement = Arrangement.spacedBy(keyGap)) {
                rightGroup.forEach { pc ->
                    WhitePianoKey(
                        width = whiteW,
                        active = activePitchClass == pc,
                        activeFill = activeFill,
                        onClick = { onSelectPitchClass(pc) },
                    )
                }
            }
        }

        // 5 black keys centered over boundaries within each group
        val blackOffsets = listOf(
            1 to (whiteW + keyGap * 0.5f - blackW * 0.5f),
            3 to (whiteW * 2f + keyGap * 1.5f - blackW * 0.5f),
            6 to (whiteW * 3f + keyGap * 2f + groupGap + whiteW + keyGap * 0.5f - blackW * 0.5f),
            8 to (whiteW * 3f + keyGap * 2f + groupGap + whiteW * 2f + keyGap * 1.5f - blackW * 0.5f),
            10 to (whiteW * 3f + keyGap * 2f + groupGap + whiteW * 3f + keyGap * 2.5f - blackW * 0.5f),
        )
        blackOffsets.forEach { (pc, xOff) ->
            val active = activePitchClass == pc
            Box(
                modifier = Modifier
                    .offset(x = xOff)
                    .width(blackW)
                    .height(blackH)
                    .shadow(4.dp, RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                    .background(if (active) activeFill else Color(0xFF17161C))
                    .border(
                        1.dp,
                        Color(0x55000000),
                        RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
                    )
                    .clickable { onSelectPitchClass(pc) }
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (active) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141418)),
                    )
                }
            }
        }
    }
}

@Composable
private fun WhitePianoKey(
    width: androidx.compose.ui.unit.Dp,
    active: Boolean,
    activeFill: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeFill else Color(0xFFF3EFF6))
            .clickable(onClick = onClick)
            .padding(bottom = 11.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (active) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF15141A)),
            )
        }
    }
}

/**
 * Mix & Transitions bottom sheet wired to `rustify_core::mix::plan` & `PlayerCommand::SetMix`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MixSheet(
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val extras = ui.playbackExtras
    val presets = remember {
        listOf("Blend", "Fade", "Rise", "Wave", "Melt", "Slam", "Dissolve", "Surge", "Afterglow", "No Transition")
    }
    val barsOptions = remember { listOf(2, 4, 8, 16) }
    val fxOptions = remember {
        listOf("none" to "None", "reverb_center" to "Reverb center", "reverb_cut" to "Reverb cut")
    }
    val loopOptions = remember {
        listOf("none" to "None", "beat1" to "1 beat loop", "beat2" to "2 beat loop")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgTop,
        contentColor = theme.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Mix & Transitions", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
                    Text(
                        "Beatmatched DJ transitions with EQ crossover and BPM alignment.",
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.textSecondary,
                    )
                }
                Switch(
                    checked = extras.mixEnabled,
                    onCheckedChange = { vm.setMix(enabled = it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = theme.ink, checkedTrackColor = theme.accent),
                )
            }

            ThemeCard {
                Text("Transition preset", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets) { p ->
                        SpotifyPill(
                            label = p,
                            selected = extras.mixPreset == p,
                            onClick = { vm.setMix(enabled = true, preset = p) },
                        )
                    }
                }
            }

            ThemeCard {
                Text("Overlap length", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    barsOptions.forEach { b ->
                        SpotifyPill(
                            label = "$b bars",
                            selected = extras.mixBars == b,
                            onClick = { vm.setMix(enabled = true, bars = b) },
                        )
                    }
                }
            }

            ThemeCard {
                Text("Transition FX", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(fxOptions) { (key, label) ->
                        SpotifyPill(
                            label = label,
                            selected = extras.mixFx == key,
                            onClick = { vm.setMix(enabled = true, fx = key) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Exit loop", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(loopOptions) { (key, label) ->
                        SpotifyPill(
                            label = label,
                            selected = extras.mixLoop == key,
                            onClick = { vm.setMix(enabled = true, loopStyle = key) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val options = remember { listOf(5, 10, 15, 30, 45, 60) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgTop,
        contentColor = theme.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Sleep timer", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
            Spacer(Modifier.height(6.dp))
            options.forEach { mins ->
                SheetActionRow(
                    icon = Icons.Rounded.Bedtime,
                    label = "$mins minutes",
                    onClick = {
                        vm.setSleepTimerMinutes(mins)
                        onDismiss()
                    },
                )
            }
            SheetActionRow(
                icon = Icons.Rounded.Bedtime,
                label = "End of track",
                highlight = ui.sleepAtTrackEnd,
                onClick = {
                    vm.setSleepAtTrackEnd(true)
                    onDismiss()
                },
            )
            if (ui.sleepTimerEndMs != null || ui.sleepAtTrackEnd) {
                HorizontalDivider(color = theme.surfaceBorder, modifier = Modifier.padding(vertical = 4.dp))
                SheetActionRow(
                    icon = Icons.Rounded.Bedtime,
                    label = "Turn off timer",
                    onClick = {
                        vm.setSleepTimerMinutes(null)
                        onDismiss()
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenuSheet(
    track: Track,
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val liked = ui.likedTracks[track.uri] == true

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgTop,
        contentColor = theme.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CoverArt(url = track.artUrl, round = false, sizeHintDp = 56, modifier = Modifier.size(50.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleMedium, color = theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artists, style = MaterialTheme.typography.bodyMedium, color = theme.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(color = theme.surfaceBorder)
            SheetActionRow(
                icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (liked) "Remove from Liked Songs" else "Save to Liked Songs",
                highlight = liked,
                onClick = {
                    vm.toggleLikeTrack(track)
                    onDismiss()
                },
            )
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                label = "Add to playlist",
                onClick = { vm.openSheet(io.github.abrammaged.rustify.ActiveSheet.AddToPlaylist(track)) },
            )
            if (!track.uri.startsWith("spotify:local:")) {
                SheetActionRow(
                    icon = Icons.Rounded.Download,
                    label = "Download to device (OGG / FLAC)",
                    onClick = {
                        vm.exportTrackToDevice(track)
                        onDismiss()
                    },
                )
            }
            SheetActionRow(
                icon = Icons.Rounded.QueuePlayNext,
                label = "Play next",
                onClick = {
                    vm.playNext(track)
                    onDismiss()
                },
            )
            SheetActionRow(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                label = "Add to queue",
                onClick = {
                    vm.addToQueue(track)
                    onDismiss()
                },
            )
            if (!track.uri.startsWith("spotify:local:")) {
                SheetActionRow(
                    icon = Icons.Rounded.Radio,
                    label = "Go to song radio",
                    onClick = {
                        onDismiss()
                        vm.setPlayerExpanded(false)
                        vm.openRadio(track.uri, track.title)
                    },
                )
            }
            track.albumUri?.let { albumUri ->
                SheetActionRow(
                    icon = Icons.Rounded.Album,
                    label = "View album",
                    onClick = {
                        onDismiss()
                        vm.setPlayerExpanded(false)
                        vm.pushDetail(DetailRoute.Album(albumUri, track.albumName ?: track.title))
                    },
                )
            }
            track.artistUri?.let { artistUri ->
                SheetActionRow(
                    icon = Icons.Rounded.Person,
                    label = "View artist",
                    onClick = {
                        onDismiss()
                        vm.setPlayerExpanded(false)
                        vm.pushDetail(DetailRoute.Artist(artistUri, track.artists))
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePlaylistSheet(
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    var name by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgTop,
        contentColor = theme.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Give your playlist a name", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("My playlist", color = theme.textSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = theme.accent,
                    unfocusedBorderColor = theme.surfaceBorder,
                    focusedTextColor = theme.textPrimary,
                    unfocusedTextColor = theme.textPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                OutlinedButton(onClick = onDismiss, shape = CircleShape) {
                    Text("Cancel", color = theme.textSecondary)
                }
                Button(
                    onClick = { vm.createPlaylist(name) },
                    enabled = name.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                ) {
                    Text("Create", color = theme.ink, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val playlists = remember(ui.library) {
        ui.library.filter { it.kind == "playlist" && it.uri.startsWith("spotify:playlist:") }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.bgTop,
        contentColor = theme.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Add to playlist", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(playlists, key = { it.uri }) { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.addTrackToPlaylist(pl.uri, pl.name, track) }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CoverArt(url = pl.artUrl, round = false, sizeHintDp = 48, modifier = Modifier.size(46.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pl.subtitle.ifBlank { "Playlist" }, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (highlight) theme.accent else theme.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (highlight) theme.accent else theme.textPrimary,
        )
    }
}
