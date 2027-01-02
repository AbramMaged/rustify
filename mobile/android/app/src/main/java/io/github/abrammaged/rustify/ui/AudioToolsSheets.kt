package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.DetailRoute
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.Track
import io.github.abrammaged.rustify.UiState
import kotlin.math.abs
import kotlin.math.roundToInt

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
    var transposeForAll by remember {
        mutableStateOf(extras.transposeAll != 0 && extras.transposeSong == extras.transposeAll)
    }
    var tempoForAll by remember { mutableStateOf(extras.paceAll != 1f || extras.paceAllBpm != null) }

    val activeSemitones = if (transposeForAll) extras.transposeAll else extras.transposeSong
    val parsedOwnKey = remember(tempo?.key) { KeyTheory.parse(tempo?.key.orEmpty()) }
    val (keyTitle, camelot) = remember(tempo?.key, activeSemitones) {
        KeyTheory.format(tempo?.key.orEmpty(), activeSemitones)
    }
    val basePitchClass = parsedOwnKey?.pitchClass ?: 0
    val activePitchClass = remember(basePitchClass, activeSemitones) {
        ((basePitchClass + activeSemitones) % 12 + 12) % 12
    }
    val camelotBadgeColor = remember(camelot, tempo?.color, activeSemitones) {
        if (camelot.isEmpty()) theme.accent
        else KeyTheory.camelotColor(camelot, if (activeSemitones == 0) tempo?.color else null)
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
                                label = "${formatSpeedLabel(sp)}×",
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
                                        parsedOwnKey == null -> "The key of this song is not known"
                                        activeSemitones == 0 -> "As recorded"
                                        else -> "Recorded in ${KeyTheory.nameOf(parsedOwnKey)}"
                                    },
                                    fontSize = 13.5.sp,
                                    color = Color(0x99FFFFFF),
                                )
                            }
                            if (camelot.isNotEmpty()) {
                                Surface(
                                    color = camelotBadgeColor,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        camelot,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Black,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        if (parsedOwnKey != null) {
                            Spacer(Modifier.height(16.dp))

                            DesktopSplitOctavePiano(
                                ownPitchClass = basePitchClass,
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
                        }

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
                    var dragPace by remember(currentPace, tempoForAll, track?.uri) { mutableStateOf<Float?>(null) }
                    val displayPace = (dragPace ?: currentPace).coerceIn(0.5f, 1.5f)
                    SpotifySeekBar(
                        value = displayPace,
                        valueRange = 0.5f..1.5f,
                        onValueChange = { v ->
                            val snapped = (v * 20f).roundToInt() / 20f
                            if (dragPace != snapped) {
                                dragPace = snapped
                                if (tempoForAll) vm.setTempo(all = snapped, clearAllBpm = true, persist = false)
                                else vm.setTempo(trackUri = track?.uri, songPace = snapped, persist = false)
                            }
                        },
                        onValueChangeFinished = {
                            val finalPace = dragPace ?: displayPace
                            dragPace = null
                            if (tempoForAll) vm.setTempo(all = finalPace, clearAllBpm = true, persist = true)
                            else vm.setTempo(trackUri = track?.uri, songPace = finalPace, persist = true)
                        },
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
                        onClick = { vm.setAbRepeat("set_a") },
                        modifier = Modifier.weight(1f),
                    )
                    SpotifyPill(
                        label = player.abBMs?.let { "B · ${formatDuration(it)}" } ?: "Set B",
                        selected = player.abBMs != null,
                        onClick = { vm.setAbRepeat("set_b") },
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
    ownPitchClass: Int,
    activePitchClass: Int,
    accent: Color,
    onSelectPitchClass: (Int) -> Unit,
) {
    val leftGroup = listOf(0, 2, 4) // C, D, E
    val rightGroup = listOf(5, 7, 9, 11) // F, G, A, B
    val keyGap = 2.dp
    val groupGap = 6.dp
    val activeFill = Color(0xFFF3B7B2).let { soft ->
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
                        isOriginal = ownPitchClass == pc,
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
                        isOriginal = ownPitchClass == pc,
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
            val isOriginal = ownPitchClass == pc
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
                if (isOriginal) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (active) Color(0xFF141418) else Color.White),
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
    isOriginal: Boolean,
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
        if (isOriginal) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) Color(0xFF15141A) else Color(0xFF4B4957)),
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
        listOf("Auto", "Blend", "Fade", "Rise", "Wave", "Melt", "Slam", "Dissolve", "Surge", "Afterglow", "No Transition")
    }
    val isAuto = extras.mixPreset.equals("Auto", ignoreCase = true)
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
                        if (isAuto) "Auto picks beatmatched bar length & EQ bass swap for each song pair."
                        else "Beatmatched DJ transitions with EQ crossover and BPM alignment.",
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
                            selected = extras.mixPreset.equals(p, ignoreCase = true),
                            onClick = { vm.setMix(enabled = true, preset = p) },
                        )
                    }
                }
            }

            if (!isAuto && !extras.mixPreset.equals("No Transition", ignoreCase = true)) {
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
            if (!track.uri.startsWith("spotify:local:")) {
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
