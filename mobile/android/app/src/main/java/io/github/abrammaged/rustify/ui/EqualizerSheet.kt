package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.EqConstants
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 1:1 Desktop Rustify Equalizer sheet:
 * Basic (6-band) / Pro (12-band), Preset & Effect dropdowns, live 60/30-bar reactive FFT
 * capsule spectrum behind flat-edged Bezier curve, Auto preamp + Limiter on.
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
                    Text("Equalizer", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Icon(Icons.Rounded.Devices, contentDescription = null, tint = Color(0x99FFFFFF), modifier = Modifier.size(14.dp))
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
                            Text(audio.eqPreset, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            Icon(Icons.Rounded.UnfoldMore, contentDescription = "Choose preset", tint = Color(0xAAFFFFFF), modifier = Modifier.size(16.dp))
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
                            vm.updateEqualizer(gains = List(12) { 0f }, preset = "Flat", effect = "none")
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

            DesktopEqGraph(
                gains12 = audio.eqGains,
                pro = audio.eqPro,
                enabled = audio.eqEnabled,
                accent = theme.accent,
                spectrum = if (showSpectrum && player.isPlaying) spectrum else emptyList(),
                onChange = { next12, persist ->
                    vm.updateEqualizer(enabled = true, gains = next12, preset = "Custom", persist = persist)
                },
            )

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
                    EqModeChip(label = "Response", active = !showSpectrum, onClick = { showSpectrum = false })
                    EqModeChip(label = "Spectrum", active = showSpectrum, onClick = { showSpectrum = true })
                }
            }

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
                        Text("Auto preamp", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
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
                            Icon(Icons.Rounded.UnfoldMore, contentDescription = "Choose sound effect", tint = Color(0xAAFFFFFF), modifier = Modifier.size(16.dp))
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

                indices.indices.forEach { i ->
                    val x = (i + 0.5f) * stepX
                    drawLine(
                        color = Color.White.copy(alpha = 0.055f),
                        start = Offset(x, padY),
                        end = Offset(x, h - padY),
                        strokeWidth = 1f,
                    )
                }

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

                val pts = indices.mapIndexed { i, bandIdx ->
                    val x = (i + 0.5f) * stepX
                    val db = gains12.getOrElse(bandIdx) { 0f }.coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB)
                    val y = midY - (db / EqConstants.MAX_DB) * (usableH * 0.5f)
                    Offset(x, y)
                }

                if (pts.size >= 2) {
                    val strokePath = Path().apply {
                        moveTo(0f, pts.first().y)
                        lineTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val cx = (p0.x + p1.x) * 0.5f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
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
                            drawCircle(color = Color.White.copy(alpha = 0.25f), radius = nodeR * 1.75f, center = pt)
                        }
                        drawCircle(color = if (enabled) Color.White else Color(0xFFB5B2C2), radius = nodeR, center = pt)
                    }
                }
            }
        }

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
