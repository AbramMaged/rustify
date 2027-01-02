package io.github.abrammaged.rustify.ui

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.abrammaged.rustify.EqConstants
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 1:1 Desktop Rustify Equalizer sheet (`crates/rustify/src/equalizer.rs`):
 * - Basic (6-band) / Pro (12-band), 22 built-in presets + Save/Delete custom profiles (`+`)
 * - Smooth 0.1 dB floating-point dragging (e.g. +5.5 dB) with grab-offset and zero drag-steal
 * - Live selected-band readout + fine-tune (-0.1 / +0.1 dB) + double-tap reset
 * - Live 60/30-bar reactive FFT spectrum + real cascaded biquad Response plot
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val lifecycleOwner = LocalLifecycleOwner.current

    var showResponse by remember { mutableStateOf(false) }
    var showSpectrum by remember { mutableStateOf(true) }
    var presetMenuOpen by remember { mutableStateOf(false) }
    var effectMenuOpen by remember { mutableStateOf(false) }
    var savingPreset by remember { mutableStateOf(false) }
    var presetDraft by remember { mutableStateOf("") }
    var selectedBand by remember { mutableIntStateOf(-1) }

    val activeSaved = remember(audio.eqPreset, audio.savedPresets) {
        audio.savedPresets.firstOrNull { it.name.equals(audio.eqPreset, ignoreCase = true) }
    }

    LaunchedEffect(showResponse) {
        if (showResponse) vm.loadEqResponse()
    }

    val wantSpectrum = showSpectrum && !showResponse && player.isPlaying && !player.isRemote
    LaunchedEffect(lifecycleOwner, wantSpectrum) {
        if (!wantSpectrum) {
            vm.setSpectrumPollingActive(false)
            return@LaunchedEffect
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                vm.setSpectrumPollingActive(true)
                awaitCancellation()
            } finally {
                vm.setSpectrumPollingActive(false)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                        onSelect = { mode ->
                            selectedBand = -1
                            vm.updateEqualizer(pro = mode == "pro")
                        },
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

            // Preset selector + Save (+) + Delete + Reset (exact desktop row!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    audio.eqPreset,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(Icons.Rounded.UnfoldMore, contentDescription = "Choose preset", tint = Color(0xAAFFFFFF), modifier = Modifier.size(16.dp))
                            }
                        }
                        DropdownMenu(
                            expanded = presetMenuOpen,
                            onDismissRequest = { presetMenuOpen = false },
                            containerColor = Color(0xFF2A2835),
                        ) {
                            if (audio.savedPresets.isNotEmpty()) {
                                audio.savedPresets.forEach { saved ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "★ ${saved.name}",
                                                color = if (audio.eqPreset.equals(saved.name, ignoreCase = true)) theme.accent else Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        },
                                        onClick = {
                                            presetMenuOpen = false
                                            vm.applySavedEqPreset(saved)
                                        },
                                    )
                                }
                                HorizontalDivider(color = Color(0x22FFFFFF))
                            }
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

                    // Desktop '+' Save as custom sound profile button
                    Surface(
                        color = if (savingPreset) theme.accent else Color(0xFF2E2C38),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                savingPreset = !savingPreset
                                presetDraft = ""
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "Save as preset",
                                tint = if (savingPreset) theme.ink else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (activeSaved != null) {
                        Surface(
                            color = Color(0xFF2E2C38),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { vm.deleteEqPreset(activeSaved.name) },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete saved preset",
                                    tint = Color(0xCCFFFFFF),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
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

            if (savingPreset) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = Color(0xFF2E2C38),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, theme.accent.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(1f).height(40.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (presetDraft.isEmpty()) {
                                Text("Preset name (e.g. Headphones)", color = Color(0x88FFFFFF), fontSize = 13.sp)
                            }
                            BasicTextField(
                                value = presetDraft,
                                onValueChange = { if (it.length <= 24) presetDraft = it },
                                singleLine = true,
                                cursorBrush = SolidColor(theme.accent),
                                textStyle = TextStyle(color = Color.White, fontSize = 13.5.sp, fontFamily = RustifySansFamily),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Surface(
                        color = if (presetDraft.isNotBlank()) theme.accent else Color(0xFF3A3846),
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = presetDraft.isNotBlank()) {
                                vm.saveEqPreset(presetDraft.trim())
                                savingPreset = false
                                presetDraft = ""
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = if (presetDraft.isNotBlank()) theme.ink else Color(0x88FFFFFF), modifier = Modifier.size(15.dp))
                            Text("Save", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (presetDraft.isNotBlank()) theme.ink else Color(0x88FFFFFF))
                        }
                    }
                    IconButton(onClick = { savingPreset = false }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color(0xAAFFFFFF), modifier = Modifier.size(18.dp))
                    }
                }
            }

            DesktopEqGraph(
                gains12 = audio.eqGains,
                pro = audio.eqPro,
                enabled = audio.eqEnabled,
                accent = theme.accent,
                showResponse = showResponse,
                responseDb = ui.eqResponse,
                spectrumFlow = vm.eqSpectrum,
                showSpectrumBars = wantSpectrum,
                selectedBand = selectedBand,
                onSelectBand = { selectedBand = it },
                onChange = { next12, persist ->
                    vm.updateEqualizer(enabled = true, gains = next12, preset = "Custom", persist = persist)
                },
            )

            // Precision fine-tune bar for the active band (allows exact 0.1 dB dialing like +5.5 dB!)
            val activeIndices = if (audio.eqPro) (0 until 12).toList() else EqConstants.BASIC_INDICES
            val activeLabels = if (audio.eqPro) EqConstants.PRO_LABELS else EqConstants.BASIC_LABELS
            if (!showResponse && selectedBand in activeIndices.indices) {
                val bandIdx = activeIndices[selectedBand]
                val curDb = audio.eqGains.getOrElse(bandIdx) { 0f }
                Surface(
                    color = Color(0xFF2D2B38),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "${activeLabels[selectedBand]}  ·  ${formatSignedDb(curDb)} dB",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FineTunePill("-0.1") {
                                val next = audio.eqGains.toMutableList()
                                next[bandIdx] = snapTenth((curDb - 0.1f).coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB))
                                vm.updateEqualizer(enabled = true, gains = next, preset = "Custom", persist = true)
                            }
                            FineTunePill("0") {
                                val next = audio.eqGains.toMutableList()
                                next[bandIdx] = 0f
                                vm.updateEqualizer(enabled = true, gains = next, preset = "Custom", persist = true)
                            }
                            FineTunePill("+0.1") {
                                val next = audio.eqGains.toMutableList()
                                next[bandIdx] = snapTenth((curDb + 0.1f).coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB))
                                vm.updateEqualizer(enabled = true, gains = next, preset = "Custom", persist = true)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = when {
                        showResponse -> "Frequency response · Includes preamp"
                        showSpectrum && (!player.isPlaying || player.isRemote) -> "Play on Rustify to see the spectrum"
                        else -> "${if (audio.eqPro) 12 else 6} bands · Drag in 0.1 dB steps · Double-tap to reset"
                    },
                    fontSize = 11.5.sp,
                    color = Color(0x99FFFFFF),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EqModeChip(
                        label = if (showResponse) "Edit bands" else "Response",
                        active = showResponse,
                        onClick = { showResponse = !showResponse },
                    )
                    EqModeChip(
                        label = "Spectrum",
                        active = showSpectrum,
                        onClick = { showSpectrum = !showSpectrum },
                    )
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
                            "${formatSignedDb(audio.eqPreampDb)} dB",
                            fontSize = 13.sp,
                            color = Color(0x99FFFFFF),
                        )
                    }
                    Text(if (audio.eqEnabled) "Limiter on" else "Equalizer off", fontSize = 12.sp, color = Color(0x99FFFFFF))
                }
                if (!audio.eqAutoPreamp) {
                    SpotifySeekBar(
                        value = audio.eqPreampDb,
                        valueRange = -18f..6f,
                        onValueChange = { vm.updateEqualizer(preampDb = (it * 2f).roundToInt() / 2f, persist = false) },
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

private fun snapTenth(v: Float): Float = (v * 10f).roundToInt() / 10f

/** Formats float dB exactly like desktop `equalizer.rs::signed` (`+5.5`, `-2.3`, `+4`, `0`). */
private fun formatSignedDb(raw: Float): String {
    val v = snapTenth(raw)
    if (abs(v) < 0.05f) return "0"
    val isWhole = abs(v - v.roundToInt()) < 0.05f
    val mag = if (isWhole) abs(v.roundToInt()).toString() else String.format(Locale.US, "%.1f", abs(v))
    return if (v > 0f) "+$mag" else "−$mag"
}

@Composable
private fun FineTunePill(label: String, onClick: () -> Unit) {
    Surface(
        color = Color(0xFF3E3B4E),
        shape = CircleShape,
        modifier = Modifier
            .pressScale(0.93f)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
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
    showResponse: Boolean,
    responseDb: List<Float>,
    spectrumFlow: StateFlow<List<Float>>,
    showSpectrumBars: Boolean,
    selectedBand: Int,
    onSelectBand: (Int) -> Unit,
    onChange: (List<Float>, Boolean) -> Unit,
) {
    val indices = remember(pro) { if (pro) (0 until 12).toList() else EqConstants.BASIC_INDICES }
    val labels = remember(pro) {
        if (pro) listOf("30", "60", "95", "150", "250", "400", "630", "1k", "2.4k", "4.8k", "8k", "15k")
        else listOf("60", "150", "400", "1k", "2.4k", "15k")
    }
    val latestGains by rememberUpdatedState(gains12)
    val latestOnChange by rememberUpdatedState(onChange)
    val latestOnSelect by rememberUpdatedState(onSelectBand)
    var draggingBand by remember { mutableIntStateOf(-1) }
    val axisW = 28.dp

    fun bandIndexAt(x: Float, width: Float): Int {
        val step = width / indices.size.toFloat()
        return ((x / step - 0.5f).roundToInt()).coerceIn(0, indices.lastIndex)
    }

    val spanDb = remember(showResponse, responseDb) {
        if (!showResponse || responseDb.isEmpty()) EqConstants.MAX_DB
        else {
            val peak = responseDb.maxOfOrNull { abs(it) } ?: EqConstants.MAX_DB
            (ceil(max(peak, 6f) / 6f) * 6f).coerceIn(6f, 24f)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Top dB readout row: exact float values (+5.5, -2.3, etc.) or active drag callout
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("dB", fontSize = 10.sp, color = Color(0x88FFFFFF), modifier = Modifier.width(axisW))
            if (showResponse) {
                Text(
                    "Cascaded EQ + Preamp Response",
                    fontSize = 11.sp,
                    color = Color(0x99FFFFFF),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            } else if (draggingBand in indices.indices) {
                val bIdx = indices[draggingBand]
                val v = gains12.getOrElse(bIdx) { 0f }
                Text(
                    "${labels[draggingBand]} Hz  ·  ${formatSignedDb(v)} dB",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Row(modifier = Modifier.weight(1f)) {
                    indices.forEachIndexed { localIdx, bandIdx ->
                        val v = gains12.getOrElse(bandIdx) { 0f }
                        val isSel = localIdx == selectedBand
                        Text(
                            text = formatSignedDb(v),
                            fontSize = if (pro) 8.5.sp else 11.sp,
                            fontWeight = if (abs(v) >= 0.05f || isSel) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSel) accent else if (abs(v) >= 0.05f) Color.White else Color(0xAAFFFFFF),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().height(192.dp)) {
            Column(
                modifier = Modifier.width(axisW).fillMaxHeight().padding(vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("+${spanDb.roundToInt()}", fontSize = 10.sp, color = Color(0x88FFFFFF))
                Text("0", fontSize = 10.sp, color = Color(0x88FFFFFF))
                Text("−${spanDb.roundToInt()}", fontSize = 10.sp, color = Color(0x88FFFFFF))
            }

            // Keyed ONLY on (indices, showResponse) — NEVER on gains12 so drags never cancel mid-gesture!
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (showSpectrumBars) {
                    EqSpectrumOverlay(spectrumFlow = spectrumFlow, modifier = Modifier.fillMaxSize())
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(indices, showResponse) {
                            if (showResponse) return@pointerInput
                            var lastTapTimeMs = 0L
                            var lastTapBand = -1
                            val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val padY = 12f
                                val usableH = (h - padY * 2f).coerceAtLeast(1f)
                                val midY = h * 0.5f
                                val scale = (usableH * 0.5f) / EqConstants.MAX_DB

                                val localIdx = bandIndexAt(down.position.x, w)
                                val bandIdx = indices[localIdx]
                                draggingBand = localIdx
                                latestOnSelect(localIdx)

                                // Desktop grab-offset: touching near the dot holds it cleanly without jumping.
                                val currentDb = latestGains.getOrElse(bandIdx) { 0f }
                                val dotY = midY - currentDb * scale
                                val grabOff = if (abs(down.position.y - dotY) <= 36f) down.position.y - dotY else 0f

                                fun applyPointerY(py: Float, persist: Boolean) {
                                    var db = (midY - (py - grabOff)) / scale
                                    if (abs(db) < 0.14f) db = 0f
                                    db = snapTenth(db.coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB))
                                    val cur = latestGains
                                    if (persist || abs(cur.getOrElse(bandIdx) { 0f } - db) >= 0.05f) {
                                        val next = cur.toMutableList()
                                        next[bandIdx] = db
                                        latestOnChange(next, persist)
                                    }
                                }

                                if (grabOff == 0f) {
                                    applyPointerY(down.position.y, persist = false)
                                }
                                down.consume()

                                var lastY = down.position.y
                                var totalMove = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        val now = SystemClock.uptimeMillis()
                                        if (totalMove < touchSlop &&
                                            localIdx == lastTapBand &&
                                            (now - lastTapTimeMs) <= doubleTapTimeout
                                        ) {
                                            lastTapTimeMs = 0L
                                            lastTapBand = -1
                                            val next = latestGains.toMutableList()
                                            next[bandIdx] = 0f
                                            latestOnChange(next, true)
                                        } else {
                                            if (totalMove < touchSlop) {
                                                lastTapTimeMs = now
                                                lastTapBand = localIdx
                                            } else {
                                                lastTapTimeMs = 0L
                                                lastTapBand = -1
                                            }
                                            applyPointerY(lastY, persist = true)
                                        }
                                        break
                                    }
                                    val delta = change.positionChange()
                                    if (delta != Offset.Zero) {
                                        totalMove += delta.getDistance()
                                        lastY = change.position.y
                                        change.consume()
                                        applyPointerY(lastY, persist = false)
                                    }
                                }
                                draggingBand = -1
                            }
                        },
                ) {
                val w = size.width
                val h = size.height
                val padY = 12f
                val usableH = (h - padY * 2f).coerceAtLeast(1f)
                val midY = h * 0.5f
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

                if (!showResponse) {
                    indices.indices.forEach { i ->
                        val x = (i + 0.5f) * stepX
                        val hot = i == draggingBand || i == selectedBand
                        drawLine(
                            color = Color.White.copy(alpha = if (hot) 0.18f else 0.055f),
                            start = Offset(x, padY),
                            end = Offset(x, h - padY),
                            strokeWidth = if (hot) 1.5f else 1f,
                        )
                    }
                }

                val curveColor = if (enabled) accent else Color(0xFF8A8796)
                if (showResponse && responseDb.size >= 2) {
                    val strokePath = Path()
                    val last = (responseDb.size - 1).toFloat()
                    responseDb.forEachIndexed { i, db ->
                        val x = (i / last) * w
                        val y = (midY - (db / spanDb) * (usableH * 0.5f)).coerceIn(padY, h - padY)
                        if (i == 0) strokePath.moveTo(x, y) else strokePath.lineTo(x, y)
                    }
                    val fillPath = Path().apply {
                        addPath(strokePath)
                        lineTo(w, h - padY)
                        lineTo(0f, h - padY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(curveColor.copy(alpha = 0.34f), curveColor.copy(alpha = 0.04f)),
                            startY = padY,
                            endY = h - padY,
                        ),
                    )
                    drawPath(
                        path = strokePath,
                        color = curveColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                } else {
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

                        val baseR = if (pro) 6.dp.toPx() else 7.dp.toPx()
                        pts.forEachIndexed { i, pt ->
                            val isHot = i == draggingBand || i == selectedBand
                            val r = if (i == draggingBand) baseR * 1.25f else baseR
                            if (isHot) {
                                drawCircle(color = curveColor.copy(alpha = 0.32f), radius = r * 1.9f, center = pt)
                            }
                            drawCircle(color = if (enabled) Color.White else Color(0xFFB5B2C2), radius = r, center = pt)
                        }
                    }
                }
            }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Hz", fontSize = 10.sp, color = Color(0x88FFFFFF), modifier = Modifier.width(axisW))
            Row(modifier = Modifier.weight(1f)) {
                val freqLabels = if (showResponse) listOf("20", "100", "500", "2k", "10k", "20k") else labels
                freqLabels.forEachIndexed { idx, hz ->
                    Text(
                        text = hz,
                        fontSize = if (pro && !showResponse) 9.sp else 11.sp,
                        color = if (!showResponse && (idx == draggingBand || idx == selectedBand)) Color.White else Color(0x99FFFFFF),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Isolated leaf composable collecting 30 FPS FFT spectrum updates so the rest of [EqualizerSheet]
 * never recomposes on spectrum ticks.
 */
@Composable
private fun EqSpectrumOverlay(
    spectrumFlow: StateFlow<List<Float>>,
    modifier: Modifier = Modifier,
) {
    val spectrum by spectrumFlow.collectAsState()
    Canvas(modifier = modifier) {
        if (spectrum.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val padY = 12f
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val pitch = w / spectrum.size.toFloat()
        val barW = (pitch * 0.62f).coerceAtMost(10.dp.toPx())
        val floor = h - padY
        spectrum.forEachIndexed { i, rawLevel ->
            val level = rawLevel.coerceIn(0f, 1f)
            val barH = (level * usableH).coerceAtLeast(2f)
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
}
