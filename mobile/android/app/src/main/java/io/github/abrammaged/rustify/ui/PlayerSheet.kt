package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.ActiveSheet
import io.github.abrammaged.rustify.ConnectDevice
import io.github.abrammaged.rustify.ConnectState
import io.github.abrammaged.rustify.LyricHighlightMode
import io.github.abrammaged.rustify.LyricLine
import io.github.abrammaged.rustify.PlayerSnapshot
import io.github.abrammaged.rustify.RustifySkin
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Exact 1:1 Android Spotify floating Mini Player (adapts to Liquid Glass frosted pill
 * and Apple Music capsule when those skins are chosen). Supports horizontal swipe to skip.
 */
@Composable
fun MiniPlayerBar(
    playbackFlow: StateFlow<PlayerSnapshot>,
    positionFlow: StateFlow<Long>,
    connectFlow: StateFlow<ConnectState>,
    onExpand: () -> Unit,
    onOpenDevices: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val player by playbackFlow.collectAsState()
    val connect by connectFlow.collectAsState()
    val track = player.nowPlaying ?: return
    val coverStrength = theme.appearance.coverColorStrength

    val surfaceColor = remember(track.color, theme, coverStrength) {
        when (theme.skin) {
            RustifySkin.LiquidGlass -> theme.surfaceHigh
            RustifySkin.AppleMusic -> if (theme.isLight) Color(0xF5FFFFFF) else Color(0xF2262629)
            RustifySkin.Spotify -> {
                val base = Color(0xFF282828)
                val raw = track.color?.let { Color(it or 0xFF000000.toInt()) }
                if (raw != null && coverStrength > 0.01f) {
                    lerp(base, lerp(raw, Color(0xFF141414), 0.56f), coverStrength)
                } else base
            }
        }
    }
    val shape = when (theme.skin) {
        RustifySkin.AppleMusic -> RoundedCornerShape(28.dp)
        RustifySkin.LiquidGlass -> RoundedCornerShape(16.dp)
        RustifySkin.Spotify -> RoundedCornerShape(8.dp)
    }
    val primaryText = if (theme.isLight) theme.textPrimary else Color.White
    val secondaryText = if (theme.isLight) theme.textSecondary else Color(0xCCFFFFFF)
    val externalDevice = connect.devices.firstOrNull { it.isActive && !it.isSelf }

    var dragAccum by remember { mutableFloatStateOf(0f) }

    Surface(
        color = surfaceColor,
        shape = shape,
        border = if (theme.isGlass || theme.isApple) BorderStroke(1.dp, theme.surfaceBorder) else null,
        shadowElevation = if (theme.isApple) 8.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (theme.isApple) 12.dp else 8.dp, vertical = 4.dp)
            .pointerInput(track.uri) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                    onDragEnd = {
                        if (dragAccum < -70f) onNext()
                        else if (dragAccum > 70f) onPrevious()
                        dragAccum = 0f
                    },
                )
            }
            .clickable(onClick = onExpand),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    url = track.artUrl,
                    round = false,
                    sizeHintDp = 44,
                    radiusOverride = if (theme.isApple) 10.dp else 4.dp,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        externalDevice?.name ?: track.artists,
                        fontSize = 12.sp,
                        color = if (externalDevice != null) theme.accent else secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenDevices, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SpeakerGroup,
                        contentDescription = "Connect to a device",
                        tint = if (connect.connected) theme.accent else secondaryText,
                        modifier = Modifier.size(21.dp),
                    )
                }
                if (player.audioLoading) {
                    CircularProgressIndicator(
                        color = primaryText,
                        strokeWidth = 2.dp,
                        modifier = Modifier.padding(horizontal = 10.dp).size(20.dp),
                    )
                } else {
                    IconButton(onClick = onTogglePause, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (player.isOn) "Pause" else "Play",
                            tint = primaryText,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
            if (!theme.isApple) {
                MiniProgressHairline(
                    positionFlow = positionFlow,
                    durationMs = player.durationMs,
                    color = primaryText,
                )
            }
        }
    }
}

@Composable
private fun MiniProgressHairline(
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    color: Color,
) {
    val pos by positionFlow.collectAsState()
    val progress = if (durationMs > 0) (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(2.dp),
        color = color,
        trackColor = color.copy(alpha = 0.22f),
    )
}

private enum class PlayerMode { Main, Lyrics, Queue }

/**
 * Exact 1:1 Android Spotify Now Playing overlay with:
 * - Dynamic cover-color gradient + drag-down to dismiss
 * - Swipeable cover art
 * - Codec, BPM / Camelot Key (`8A`), and Mix interactive pills
 * - 64 dp white Play/Pause circle
 * - Scrollable inline Lyrics preview card expanding into full-screen synced Lyrics
 *   (Word / Line / Fill + Furigana + Romaji/Pinyin + Timing offset)
 * - Queue view with reorder and Clear Queue
 */
@Composable
fun FullPlayerOverlay(ui: UiState, vm: RustifyViewModel) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val connect by vm.connect.collectAsState()
    val appearance by vm.appearance.collectAsState()
    val track = player.nowPlaying ?: return
    var mode by remember { mutableStateOf(PlayerMode.Main) }

    val baseCoverColor = remember(track.color, theme, appearance.coverColorStrength) {
        val raw = track.color?.let { Color(it or 0xFF000000.toInt()) }
        if (raw != null && appearance.coverColorStrength > 0.01f) {
            lerp(theme.bgTop, lerp(raw, Color(0xFF121212), 0.30f), appearance.coverColorStrength)
        } else {
            lerp(theme.bgTop, theme.accent, 0.16f)
        }
    }
    val lyricsCardColor = remember(track.color, theme) {
        val raw = track.color?.let { Color(it or 0xFF000000.toInt()) }
        if (raw != null) lerp(raw, Color(0xFF121212), 0.25f) else Color(0xFF2E5A4C)
    }

    val bg = remember(baseCoverColor, mode, lyricsCardColor, theme) {
        if (mode == PlayerMode.Lyrics) {
            Brush.verticalGradient(listOf(lyricsCardColor, lerp(lyricsCardColor, Color.Black, 0.32f)))
        } else {
            Brush.verticalGradient(listOf(baseCoverColor, theme.bgTop, Color(0xFF0D0D0D)))
        }
    }

    var vertDrag by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header bar (supports drag down to dismiss)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { vertDrag = 0f },
                        onVerticalDrag = { _, dragAmount -> vertDrag += dragAmount },
                        onDragEnd = {
                            if (vertDrag > 90f) {
                                if (mode != PlayerMode.Main) mode = PlayerMode.Main
                                else vm.setPlayerExpanded(false)
                            }
                            vertDrag = 0f
                        },
                    )
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    if (mode != PlayerMode.Main) {
                        mode = PlayerMode.Main
                        vm.setLyricsVisible(false)
                    } else {
                        vm.setPlayerExpanded(false)
                    }
                },
            ) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = when (mode) {
                        PlayerMode.Lyrics -> "LYRICS"
                        PlayerMode.Queue -> "QUEUE"
                        PlayerMode.Main -> "PLAYING FROM"
                    },
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xB3FFFFFF),
                )
                Text(
                    text = if (mode == PlayerMode.Main) {
                        player.contextLabel.ifBlank { track.albumName ?: "Now Playing" }
                    } else {
                        track.title
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { vm.openSheet(ActiveSheet.TrackMenu(track)) }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Track options", tint = Color.White)
            }
        }

        when (mode) {
            PlayerMode.Lyrics -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp)) {
                    FullLyricsView(
                        ui = ui,
                        positionFlow = vm.positionMs,
                        onSeek = vm::seekMs,
                    )
                }
                CompactLyricsControls(
                    player = player,
                    positionFlow = vm.positionMs,
                    onSeek = vm::seekMs,
                    onTogglePause = vm::togglePause,
                )
            }

            PlayerMode.Queue -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                    QueueView(player = player, vm = vm)
                }
                CompactLyricsControls(
                    player = player,
                    positionFlow = vm.positionMs,
                    onSeek = vm::seekMs,
                    onTogglePause = vm::togglePause,
                )
            }

            PlayerMode.Main -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Spacer(Modifier.height(4.dp))

                    // Swipeable square album artwork (12 dp radius in Spotify, 16 dp in Apple/Glass)
                    var artDrag by remember { mutableFloatStateOf(0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(track.uri) {
                                detectHorizontalDragGestures(
                                    onDragStart = { artDrag = 0f },
                                    onHorizontalDrag = { _, d -> artDrag += d },
                                    onDragEnd = {
                                        if (artDrag < -80f) vm.next()
                                        else if (artDrag > 80f) vm.previous()
                                        artDrag = 0f
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        CoverArt(
                            url = track.artUrl,
                            round = false,
                            sizeHintDp = 500,
                            radiusOverride = if (theme.isSpotify) 10.dp else 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    // Track title + artist + Save (+) circle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artists,
                                fontSize = 15.sp,
                                color = Color(0xB8FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val liked = ui.likedTracks[track.uri] == true
                        IconButton(onClick = vm::toggleLikeCurrent) {
                            Icon(
                                imageVector = if (liked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                contentDescription = if (liked) "Saved to Liked Songs" else "Save to Liked Songs",
                                tint = if (liked) theme.accent else Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    // Live Codec + BPM / Camelot Key (8A) + Mix pills (matches desktop Rustify bar!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (player.formatLabel.isNotBlank()) {
                            Surface(color = Color(0x28FFFFFF), shape = CircleShape) {
                                val rate = if (player.sampleRate > 0) " · ${player.sampleRate / 1000}k" else ""
                                Text(
                                    "${player.formatLabel}$rate",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        val extras = ui.playbackExtras
                        val tempo = ui.currentTempo
                        val effSemitones = if (extras.transposeSong != 0) extras.transposeSong else extras.transposeAll
                        val (_, camelot) = KeyTheory.format(tempo?.key.orEmpty(), effSemitones)
                        val bpmText = tempo?.bpm?.takeIf { it > 0f }?.let { "${(it * player.pace).roundToInt()} BPM" }
                        val keyChipLabel = listOfNotNull(
                            bpmText,
                            camelot.takeIf { it.isNotEmpty() },
                        ).joinToString(" · ").ifBlank {
                            if (track.uri.startsWith("spotify:episode:")) "${"%.1f".format(player.pace)}×" else "Key / BPM"
                        }
                        Surface(
                            color = if (effSemitones != 0 || kotlin.math.abs(player.pace - 1f) > 0.02f) {
                                theme.accent
                            } else {
                                Color(0x28FFFFFF)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.openSheet(ActiveSheet.TransposeTempo) },
                        ) {
                            Text(
                                keyChipLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (effSemitones != 0 || kotlin.math.abs(player.pace - 1f) > 0.02f) theme.ink else Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Surface(
                            color = if (extras.mixEnabled) theme.accent else Color(0x28FFFFFF),
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.openSheet(ActiveSheet.Mix) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = if (extras.mixEnabled) theme.ink else Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    "Mix",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (extras.mixEnabled) theme.ink else Color.White,
                                )
                            }
                        }
                    }

                    // Seek bar & timestamps
                    SeekBarSection(
                        trackUri = track.uri,
                        durationMs = player.durationMs,
                        positionFlow = vm.positionMs,
                        abAMs = player.abAMs,
                        abBMs = player.abBMs,
                        onSeek = vm::seekMs,
                    )

                    // 5-button transport row (exact Spotify 64 dp white circle)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = vm::toggleShuffle) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (player.shuffle) theme.accent else Color(0xCCFFFFFF),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(onClick = vm::previous, modifier = Modifier.size(50.dp)) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(if (theme.isSpotify) Color.White else theme.playBg)
                                .clickable(onClick = vm::togglePause),
                            contentAlignment = Alignment.Center,
                        ) {
                            val iconTint = if (theme.isSpotify) Color.Black else theme.playColor
                            if (player.audioLoading) {
                                CircularProgressIndicator(color = iconTint, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                            } else {
                                Icon(
                                    imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (player.isOn) "Pause" else "Play",
                                    tint = iconTint,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        IconButton(onClick = vm::next, modifier = Modifier.size(50.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = vm::cycleRepeat) {
                            val icon = if (player.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                            val tint = if (player.repeat != "off") theme.accent else Color(0xCCFFFFFF)
                            Icon(icon, contentDescription = "Repeat", tint = tint, modifier = Modifier.size(24.dp))
                        }
                    }

                    // Bottom action bar: Connect, EQ, Sleep Timer, Lyrics, Queue
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val activeExt = connect.devices.firstOrNull { it.isActive && !it.isSelf }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.openSheet(ActiveSheet.Devices) }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.SpeakerGroup,
                                contentDescription = "Devices",
                                tint = if (connect.connected) theme.accent else Color(0xCCFFFFFF),
                                modifier = Modifier.size(21.dp),
                            )
                            if (activeExt != null) {
                                Text(
                                    activeExt.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = theme.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { vm.openSheet(ActiveSheet.Equalizer) }) {
                                Icon(
                                    Icons.Rounded.Equalizer,
                                    contentDescription = "Equalizer",
                                    tint = if (ui.audioSettings.eqEnabled) theme.accent else Color(0xCCFFFFFF),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(onClick = { vm.openSheet(ActiveSheet.SleepTimer) }) {
                                Icon(
                                    Icons.Rounded.Bedtime,
                                    contentDescription = "Sleep timer",
                                    tint = if (ui.sleepTimerEndMs != null || ui.sleepAtTrackEnd) theme.accent else Color(0xCCFFFFFF),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    mode = PlayerMode.Lyrics
                                    vm.setLyricsVisible(true)
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.Lyrics,
                                    contentDescription = "Lyrics",
                                    tint = Color(0xCCFFFFFF),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    mode = PlayerMode.Queue
                                    vm.setLyricsVisible(false)
                                },
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Queue",
                                    tint = Color(0xCCFFFFFF),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    player.error?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelMedium, color = theme.danger)
                    }

                    // Exact Android Spotify scrollable inline Lyrics preview card!
                    InlineLyricsCard(
                        ui = ui,
                        positionFlow = vm.positionMs,
                        cardColor = lyricsCardColor,
                        onExpand = {
                            mode = PlayerMode.Lyrics
                            vm.setLyricsVisible(true)
                        },
                    )

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun InlineLyricsCard(
    ui: UiState,
    positionFlow: StateFlow<Long>,
    cardColor: Color,
    onExpand: () -> Unit,
) {
    val lines = ui.lyrics?.lines.orEmpty()
    val pos by positionFlow.collectAsState()
    val offsetMs = LocalRustifyTheme.current.appearance.lyricOffsetMs
    val effectivePos = (pos + offsetMs).coerceAtLeast(0L)
    val activeIdx = remember(effectivePos, lines) { lines.indexOfLast { it.startMs <= effectivePos }.coerceAtLeast(0) }

    Surface(
        color = cardColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Lyrics", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Surface(color = Color(0x33000000), shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("MORE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
            when {
                ui.lyricsLoading -> Text("Loading lyrics…", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xB3FFFFFF))
                lines.isEmpty() -> Text("Tap to view synced lyrics when available.", fontSize = 15.sp, color = Color(0xB3FFFFFF))
                else -> {
                    val start = activeIdx.coerceAtMost((lines.size - 1).coerceAtLeast(0))
                    val slice = lines.subList(start, (start + 4).coerceAtMost(lines.size))
                    slice.forEachIndexed { idx, line ->
                        Text(
                            text = line.words.ifBlank { "♪" },
                            fontSize = 18.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (idx == 0) Color.White else Color(0x99FFFFFF),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekBarSection(
    trackUri: String,
    durationMs: Long,
    positionFlow: StateFlow<Long>,
    abAMs: Long?,
    abBMs: Long?,
    onSeek: (Long) -> Unit,
) {
    val pos by positionFlow.collectAsState()
    var draggingPos by remember(trackUri) { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(1L).toFloat()
    val displayPos = draggingPos ?: pos.toFloat().coerceIn(0f, duration)

    Column {
        Slider(
            value = displayPos,
            onValueChange = { draggingPos = it },
            onValueChangeFinished = {
                draggingPos?.let { onSeek(it.toLong()) }
                draggingPos = null
            },
            valueRange = 0f..duration,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color(0x40FFFFFF),
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(formatDuration(displayPos.toLong()), fontSize = 11.sp, color = Color(0xB3FFFFFF))
            if (abAMs != null) {
                val loopText = if (abBMs != null) {
                    "Loop ${formatDuration(abAMs)}–${formatDuration(abBMs)}"
                } else {
                    "A ${formatDuration(abAMs)}"
                }
                Text(loopText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LocalRustifyTheme.current.accent)
            }
            Text(formatDuration(durationMs), fontSize = 11.sp, color = Color(0xB3FFFFFF))
        }
    }
}

@Composable
private fun CompactLyricsControls(
    player: PlayerSnapshot,
    positionFlow: StateFlow<Long>,
    onSeek: (Long) -> Unit,
    onTogglePause: () -> Unit,
) {
    val track = player.nowPlaying ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SeekBarSection(
            trackUri = track.uri,
            durationMs = player.durationMs,
            positionFlow = positionFlow,
            abAMs = player.abAMs,
            abBMs = player.abBMs,
            onSeek = onSeek,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onTogglePause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (player.isOn) "Pause" else "Play",
                tint = Color.Black,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
private fun FullLyricsView(
    ui: UiState,
    positionFlow: StateFlow<Long>,
    onSeek: (Long) -> Unit,
) {
    val appearance = LocalRustifyTheme.current.appearance
    when {
        ui.lyricsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
        ui.lyricsError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(ui.lyricsError, color = Color(0xCCFFFFFF))
        }
        ui.lyrics == null || ui.lyrics.lines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No lyrics found for this song.", color = Color(0xCCFFFFFF))
        }
        else -> {
            val pos by positionFlow.collectAsState()
            val effectivePos = (pos + appearance.lyricOffsetMs).coerceAtLeast(0L)
            val lines = ui.lyrics.lines
            val activeIdx = remember(effectivePos, lines) { lines.indexOfLast { it.startMs <= effectivePos } }
            val listState = rememberLazyListState()
            LaunchedEffect(activeIdx) {
                if (activeIdx >= 0) {
                    listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.startMs}" }) { idx, line ->
                    val state = when {
                        idx < activeIdx -> -1
                        idx == activeIdx -> 0
                        else -> 1
                    }
                    LyricLineItem(
                        line = line,
                        state = state,
                        effectivePos = effectivePos,
                        baseSp = appearance.lyricSize.sp,
                        mode = appearance.lyricMode,
                        showFurigana = appearance.lyricFurigana,
                        showRoman = appearance.lyricRoman,
                        onClick = { if (line.startMs > 0) onSeek(line.startMs) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    line: LyricLine,
    state: Int, // -1 past, 0 active, 1 upcoming
    effectivePos: Long,
    baseSp: Int,
    mode: LyricHighlightMode,
    showFurigana: Boolean,
    showRoman: Boolean,
    onClick: () -> Unit,
) {
    val active = state == 0
    val past = state < 0
    val words = line.words.ifBlank { "♪" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (showFurigana && line.ruby.isNotEmpty()) {
            val furi = remember(line.ruby) { line.ruby.joinToString(" · ") { it.text } }
            Text(
                text = furi,
                fontSize = (baseSp - 10).coerceAtLeast(10).sp,
                color = if (active) Color(0xE6FFFFFF) else Color(0x88FFFFFF),
            )
        }

        if (active && line.syllables.isNotEmpty() && mode != LyricHighlightMode.Line) {
            val annotated = buildAnnotatedString {
                val syls = line.syllables
                for (i in syls.indices) {
                    val s = syls[i]
                    val startChar = s.start.coerceIn(0, words.length)
                    val endChar = (if (i + 1 < syls.size) syls[i + 1].start else words.length).coerceIn(startChar, words.length)
                    if (endChar <= startChar) continue
                    val chunk = words.substring(startChar, endChar)
                    val sung = when (mode) {
                        LyricHighlightMode.Fill -> effectivePos >= s.startMs
                        LyricHighlightMode.Word -> {
                            val endMs = s.endMs ?: syls.getOrNull(i + 1)?.startMs ?: Long.MAX_VALUE
                            effectivePos in s.startMs..endMs
                        }
                        LyricHighlightMode.Line -> true
                    }
                    withStyle(SpanStyle(color = if (sung) Color.White else Color(0x75FFFFFF))) {
                        append(chunk)
                    }
                }
            }
            Text(
                text = annotated,
                fontSize = (baseSp + 2).sp,
                lineHeight = (baseSp + 10).sp,
                fontWeight = FontWeight.ExtraBold,
            )
        } else {
            val color = when {
                active -> Color.White
                past -> Color(0xB3FFFFFF)
                else -> Color(0x6EFFFFFF)
            }
            Text(
                text = words,
                fontSize = (if (active) baseSp + 2 else baseSp).sp,
                lineHeight = (baseSp + 10).sp,
                fontWeight = FontWeight.ExtraBold,
                color = color,
            )
        }

        if (showRoman && line.roman.isNotBlank()) {
            Text(
                text = line.roman,
                fontSize = (baseSp - 7).coerceAtLeast(12).sp,
                color = if (active) Color(0xD9FFFFFF) else Color(0x7AFFFFFF),
            )
        }
    }
}

@Composable
private fun QueueView(player: PlayerSnapshot, vm: RustifyViewModel) {
    val theme = LocalRustifyTheme.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Next in queue (${player.upcoming.size})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            if (player.upcoming.any { it.source == "queue" }) {
                SpotifyPill(
                    label = "Clear queue",
                    selected = false,
                    onClick = vm::clearQueue,
                )
            }
        }
        if (player.upcoming.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Queue is empty", color = Color(0xAAFFFFFF))
            }
            return
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(player.upcoming, key = { idx, item -> "${item.track.uri}_$idx" }) { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { vm.playUpcoming(idx) }
                        .padding(vertical = 7.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(url = item.track.artUrl, round = false, sizeHintDp = 48, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.track.title, color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${item.track.artists} · ${item.source}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xAAFFFFFF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (item.source == "queue") {
                        if (idx > 0) {
                            IconButton(onClick = { vm.moveUpcoming(idx, idx - 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", tint = Color(0xCCFFFFFF), modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx + 1 < player.upcoming.size) {
                            IconButton(onClick = { vm.moveUpcoming(idx, idx + 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", tint = Color(0xCCFFFFFF), modifier = Modifier.size(18.dp))
                            }
                        }
                        IconButton(onClick = { vm.removeUpcoming(idx) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectDevicesSheet(
    connectFlow: StateFlow<ConnectState>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDevice: (ConnectDevice) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val connect by connectFlow.collectAsState()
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Connect to a device", style = MaterialTheme.typography.titleLarge, color = theme.textPrimary)
                    Text(
                        connect.status.ifBlank { if (connect.connected) "Connected" else "Offline" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (connect.connected) theme.accent else theme.textSecondary,
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh devices", tint = theme.textSecondary)
                }
            }

            if (!connect.enabled) {
                Text(
                    "Spotify Connect is turned off. Enable it to sync playback and control Rustify from Spotify.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.textSecondary,
                )
                Button(
                    onClick = { onToggleEnabled(true) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                ) {
                    Text("Enable Spotify Connect", color = theme.ink, fontWeight = FontWeight.Bold)
                }
            } else if (connect.devices.isEmpty()) {
                Text(
                    "Looking for devices on your Spotify account…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                connect.devices.forEach { dev ->
                    val icon = when (dev.kind) {
                        "computer", "chromebook" -> Icons.Rounded.Computer
                        "smartphone", "tablet" -> Icons.Rounded.Smartphone
                        "tv", "cast_video", "stb" -> Icons.Rounded.Tv
                        else -> Icons.Rounded.Speaker
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (dev.isActive) theme.accent.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(enabled = dev.canTransfer && !dev.isActive) {
                                onSelectDevice(dev)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (dev.isActive) theme.accent else theme.textPrimary,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (dev.isSelf) "${dev.name} (This phone)" else dev.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dev.isActive) theme.accent else theme.textPrimary,
                            )
                            Text(
                                when {
                                    dev.isActive -> "Active device"
                                    dev.canTransfer -> "Tap to transfer playback"
                                    else -> "Available"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
