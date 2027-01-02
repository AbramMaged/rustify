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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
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
 * Interactive Equalizer bottom sheet matching desktop Rustify's EQ card:
 * Basic (6-band) / Pro (12-band), draggable Bezier curve, live 24-bar FFT Spectrum overlay,
 * 22 presets, Auto preamp + Limiter indicator, and 8 sound effects.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val audio = ui.audioSettings
    val spectrum by vm.eqSpectrum.collectAsState()
    var showSpectrum by remember { mutableStateOf(true) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Equalizer", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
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
                            checkedThumbColor = theme.ink,
                            checkedTrackColor = theme.accent,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Preset · ${audio.eqPreset}",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentedPills(
                        options = listOf("curve" to "Response", "spectrum" to "Spectrum"),
                        selectedKey = if (showSpectrum) "spectrum" else "curve",
                        onSelect = { showSpectrum = it == "spectrum" },
                    )
                    SpotifyPill(
                        label = "Reset",
                        selected = false,
                        onClick = {
                            vm.updateEqualizer(
                                gains = List(12) { 0f },
                                preset = "Flat",
                                effect = "none",
                            )
                        },
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EqConstants.PRESETS, key = { it.first }) { (name, basic6) ->
                    SpotifyPill(
                        label = name,
                        selected = audio.eqPreset == name,
                        onClick = {
                            vm.updateEqualizer(
                                enabled = true,
                                gains = EqConstants.expandBasicTo12(basic6),
                                preset = name,
                            )
                        },
                    )
                }
            }

            InteractiveEqCurve(
                gains12 = audio.eqGains,
                pro = audio.eqPro,
                enabled = audio.eqEnabled,
                spectrum = if (showSpectrum) spectrum else emptyList(),
                onChange = { next12, persist ->
                    vm.updateEqualizer(
                        enabled = true,
                        gains = next12,
                        preset = "Custom",
                        persist = persist,
                    )
                },
            )

            ThemeCard {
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
                                checkedThumbColor = theme.ink,
                                checkedTrackColor = theme.accent,
                            ),
                        )
                        Text(
                            "Auto preamp  ${"%.1f".format(audio.eqPreampDb)} dB",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.textPrimary,
                        )
                    }
                    Text("Limiter on", style = MaterialTheme.typography.labelMedium, color = theme.accent)
                }
                if (!audio.eqAutoPreamp) {
                    Slider(
                        value = audio.eqPreampDb,
                        onValueChange = { vm.updateEqualizer(preampDb = it, persist = false) },
                        onValueChangeFinished = { vm.updateEqualizer(persist = true) },
                        valueRange = -18f..6f,
                        colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent),
                    )
                }
            }

            Text("Sound Effect", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EqConstants.EFFECTS, key = { it.first }) { (key, label) ->
                    SpotifyPill(
                        label = label,
                        selected = audio.eqEffect == key,
                        onClick = { vm.updateEqualizer(enabled = true, effect = key) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun InteractiveEqCurve(
    gains12: List<Float>,
    pro: Boolean,
    enabled: Boolean,
    spectrum: List<Float>,
    onChange: (List<Float>, Boolean) -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val indices = if (pro) (0 until 12).toList() else EqConstants.BASIC_INDICES
    val labels = if (pro) {
        listOf("30", "60", "95", "150", "250", "400", "630", "1k", "2.4k", "4.8k", "8k", "15k")
    } else {
        listOf("60", "150", "400", "1k", "2.4k", "15k")
    }
    var activeBand by remember { mutableIntStateOf(-1) }

    fun updateAt(offset: Offset, width: Float, height: Float, persist: Boolean) {
        if (width <= 1f || height <= 1f) return
        val padX = 24f
        val usableW = (width - padX * 2f).coerceAtLeast(1f)
        val step = if (indices.size > 1) usableW / (indices.size - 1) else usableW
        val localIdx = if (activeBand in indices.indices) {
            activeBand
        } else {
            ((offset.x - padX) / step).roundToInt().coerceIn(0, indices.lastIndex).also {
                activeBand = it
            }
        }
        val frac = (offset.y / height).coerceIn(0f, 1f)
        val db = ((0.5f - frac) * 2f * EqConstants.MAX_DB).coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB)
        val next = gains12.toMutableList()
        next[indices[localIdx]] = (db * 2f).roundToInt() / 2f
        onChange(next, persist)
    }

    ThemeCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            indices.forEach { bandIdx ->
                val v = gains12.getOrElse(bandIdx) { 0f }
                val txt = when {
                    abs(v) < 0.25f -> "0"
                    v > 0f -> "+${v.roundToInt()}"
                    else -> "${v.roundToInt()}"
                }
                Text(
                    text = txt,
                    fontSize = if (pro) 9.sp else 11.sp,
                    fontWeight = if (abs(v) >= 0.5f) FontWeight.Bold else FontWeight.Normal,
                    color = if (abs(v) >= 0.5f) theme.accent else theme.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x22000000))
                .pointerInput(indices, gains12) {
                    detectTapGestures { offset ->
                        activeBand = -1
                        updateAt(offset, size.width.toFloat(), size.height.toFloat(), persist = true)
                        activeBand = -1
                    }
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
            val padX = 24f
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val midY = h / 2f

            // Horizontal dB guide lines (+6, +3, 0, -3, -6)
            for (step in 1..3) {
                val y = h * (step / 4f)
                drawLine(
                    color = Color.White.copy(alpha = if (step == 2) 0.22f else 0.08f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (step == 2) 1.5f else 1f,
                )
            }

            // Live 24-bar FFT spectrum behind the curve
            if (spectrum.isNotEmpty()) {
                val barW = (w / spectrum.size) * 0.65f
                val gap = w / spectrum.size
                spectrum.forEachIndexed { idx, level ->
                    val clamped = level.coerceIn(0f, 1f)
                    val barH = clamped * h * 0.88f
                    if (barH > 1f) {
                        drawRoundRect(
                            color = theme.accent.copy(alpha = 0.26f),
                            topLeft = Offset(idx * gap + (gap - barW) / 2f, h - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                }
            }

            // Compute band control points
            val pts = indices.mapIndexed { i, bandIdx ->
                val x = if (indices.size > 1) padX + usableW * (i.toFloat() / (indices.size - 1)) else w / 2f
                val db = gains12.getOrElse(bandIdx) { 0f }.coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB)
                val y = midY - (db / EqConstants.MAX_DB) * (h * 0.44f)
                Offset(x, y)
            }

            if (pts.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.lastIndex) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(pts.last().x, h)
                    lineTo(pts.first().x, h)
                    close()
                }
                val curveColor = if (enabled) theme.accent else theme.textSecondary
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(curveColor.copy(alpha = 0.32f), Color.Transparent),
                    ),
                )
                drawPath(
                    path = strokePath,
                    color = curveColor,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round),
                )
                pts.forEachIndexed { i, pt ->
                    drawCircle(
                        color = if (i == activeBand) Color.White else curveColor,
                        radius = if (pro) 9f else 11f,
                        center = pt,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = if (pro) 5f else 6f,
                        center = pt,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            labels.forEach { hz ->
                Text(hz, fontSize = if (pro) 9.sp else 11.sp, color = theme.textSecondary)
            }
        }
    }
}

/**
 * Transpose (with 1-octave Piano Keyboard & Camelot key badge), Tempo (BPM / % + Vinyl),
 * A-B Repeat, and Podcast Speed sheet matching desktop Rustify Screenshots 1 & 4.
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
            if (isEpisode) {
                Text("Podcast Speed", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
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
                // Transpose Piano card (desktop Screenshot 4)
                ThemeCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(keyTitle, style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
                            Text(
                                when {
                                    activeSemitones == 0 -> "As recorded"
                                    activeSemitones > 0 -> "+$activeSemitones semitones"
                                    else -> "$activeSemitones semitones"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textSecondary,
                            )
                        }
                        if (camelot.isNotEmpty()) {
                            Surface(
                                color = theme.accent,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    camelot,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = theme.ink,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OneOctavePiano(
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
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SpotifyPill(
                            label = "Auto",
                            selected = activeSemitones == 0,
                            onClick = {
                                if (transposeForAll) vm.setTranspose(all = 0)
                                else vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = 0)
                            },
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val next = (activeSemitones - 1).coerceAtLeast(-12)
                                    if (transposeForAll) vm.setTranspose(all = next)
                                    else vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = next)
                                },
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Down semitone", tint = theme.textPrimary)
                            }
                            Text(
                                text = if (activeSemitones > 0) "+$activeSemitones" else "$activeSemitones",
                                style = MaterialTheme.typography.titleMedium,
                                color = theme.textPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            IconButton(
                                onClick = {
                                    val next = (activeSemitones + 1).coerceAtMost(12)
                                    if (transposeForAll) vm.setTranspose(all = next)
                                    else vm.setTranspose(all = extras.transposeAll, trackUri = track?.uri, songSemitones = next)
                                },
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Up semitone", tint = theme.textPrimary)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SettingToggleRow(
                        title = "For all songs",
                        checked = transposeForAll,
                        onCheckedChange = { transposeForAll = it },
                    )
                }

                // Tempo & Vinyl card (desktop Screenshot 1)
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
                            Text("Tempo", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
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
                    Slider(
                        value = currentPace.coerceIn(0.5f, 2.0f),
                        onValueChange = { v ->
                            val snapped = (v * 20f).roundToInt() / 20f
                            if (tempoForAll) vm.setTempo(all = snapped, clearAllBpm = true)
                            else vm.setTempo(trackUri = track?.uri, songPace = snapped)
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent),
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
                Text("A–B Repeat", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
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

@Composable
private fun OneOctavePiano(
    activePitchClass: Int,
    accent: Color,
    onSelectPitchClass: (Int) -> Unit,
) {
    // 7 white keys: C(0), D(2), E(4), F(5), G(7), A(9), B(11)
    val whitePcs = listOf(0, 2, 4, 5, 7, 9, 11)
    // 5 black keys placed between white key boundaries (fractions of 7 white keys)
    val blackKeys = listOf(
        1 to 0.72f, // C#
        3 to 1.78f, // D#
        6 to 3.72f, // F#
        8 to 4.75f, // G#
        10 to 5.78f, // A#
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp),
    ) {
        val keyW = maxWidth / 7f
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            whitePcs.forEach { pc ->
                val active = activePitchClass == pc
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp, topStart = 4.dp, topEnd = 4.dp))
                        .background(if (active) accent.copy(alpha = 0.85f) else Color(0xFFF2EFF6))
                        .clickable { onSelectPitchClass(pc) }
                        .padding(bottom = 10.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (active) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF141418)),
                        )
                    }
                }
            }
        }
        blackKeys.forEach { (pc, posSlot) ->
            val active = activePitchClass == pc
            val bw = keyW * 0.62f
            Box(
                modifier = Modifier
                    .offset(x = keyW * posSlot - bw / 2f)
                    .width(bw)
                    .height(66.dp)
                    .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp, topStart = 2.dp, topEnd = 2.dp))
                    .background(if (active) accent else Color(0xFF1A191F))
                    .border(1.dp, Color(0x40000000), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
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
            SheetActionRow(
                icon = Icons.Rounded.Radio,
                label = "Go to song radio",
                onClick = {
                    onDismiss()
                    vm.setPlayerExpanded(false)
                    vm.openRadio(track.uri, track.title)
                },
            )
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
