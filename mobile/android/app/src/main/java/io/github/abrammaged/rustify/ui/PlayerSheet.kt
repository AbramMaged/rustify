package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.ConnectDevice
import io.github.abrammaged.rustify.ConnectState
import io.github.abrammaged.rustify.PlayerSnapshot
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState
import kotlinx.coroutines.flow.StateFlow

@Composable
fun MiniPlayerBar(
    playbackFlow: StateFlow<PlayerSnapshot>,
    positionFlow: StateFlow<Long>,
    connectFlow: StateFlow<ConnectState>,
    onExpand: () -> Unit,
    onOpenDevices: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
) {
    val player by playbackFlow.collectAsState()
    val connect by connectFlow.collectAsState()
    val track = player.nowPlaying ?: return
    val surfaceColor = remember(track.color) {
        track.color?.let {
            lerp(Color(it or 0xFF000000.toInt()), Color(0xFF181818), 0.62f)
        } ?: Color(0xFF282828)
    }

    Surface(
        color = surfaceColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clickable(onClick = onExpand),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(url = track.artUrl, round = false, sizeHintDp = 44, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = RustifyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artists,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xCCFFFFFF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenDevices) {
                    Icon(
                        imageVector = Icons.Rounded.SpeakerGroup,
                        contentDescription = "Connect to a device",
                        tint = if (connect.connected) RustifyColors.Accent else Color(0xCCFFFFFF),
                        modifier = Modifier.size(21.dp),
                    )
                }
                if (player.audioLoading) {
                    CircularProgressIndicator(
                        color = RustifyColors.TextPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp).padding(end = 6.dp),
                    )
                } else {
                    IconButton(onClick = onTogglePause) {
                        Icon(
                            imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (player.isOn) "Pause" else "Play",
                            tint = RustifyColors.TextPrimary,
                        )
                    }
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = RustifyColors.TextPrimary)
                }
            }
            MiniProgressHairline(positionFlow = positionFlow, durationMs = player.durationMs)
        }
    }
}

@Composable
private fun MiniProgressHairline(positionFlow: StateFlow<Long>, durationMs: Long) {
    val pos by positionFlow.collectAsState()
    val progress = if (durationMs > 0) (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(2.dp),
        color = Color.White,
        trackColor = Color(0x38FFFFFF),
    )
}

private enum class PlayerPanel { Cover, Lyrics, Queue }

@Composable
fun FullPlayerOverlay(ui: UiState, vm: RustifyViewModel) {
    val player by vm.playback.collectAsState()
    val track = player.nowPlaying ?: return
    var panel by remember { mutableStateOf(PlayerPanel.Cover) }

    val bg = remember(track.color) {
        val tintColor = track.color?.let {
            lerp(Color(it or 0xFF000000.toInt()), Color(0xFF121212), 0.35f)
        } ?: Color(0xFF282828)
        Brush.verticalGradient(
            colors = listOf(tintColor, Color(0xFF121212), Color(0xFF121212)),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = { vm.setPlayerExpanded(false) }) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = RustifyColors.TextPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    text = player.contextLabel.ifBlank { "Now Playing" },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xCCFFFFFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (player.formatLabel.isNotBlank()) {
                    val rate = if (player.sampleRate > 0) " · ${player.sampleRate / 1000} kHz" else ""
                    Text(
                        text = "${player.formatLabel}$rate",
                        style = MaterialTheme.typography.labelMedium,
                        color = RustifyColors.Accent,
                    )
                }
            }
            Spacer(Modifier.size(48.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            when (panel) {
                PlayerPanel.Cover -> {
                    CoverArt(
                        url = track.artUrl,
                        round = false,
                        sizeHintDp = 420,
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .aspectRatio(1f),
                    )
                }
                PlayerPanel.Lyrics -> LyricsView(ui = ui, positionFlow = vm.positionMs, onSeek = vm::seekMs)
                PlayerPanel.Queue -> QueueView(player = player, vm = vm)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = RustifyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artists,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RustifyColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val liked = ui.likedTracks[track.uri] == true
            IconButton(onClick = vm::toggleLikeCurrent) {
                Icon(
                    imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (liked) "Remove from Liked Songs" else "Save to Liked Songs",
                    tint = if (liked) RustifyColors.Accent else RustifyColors.TextSecondary,
                )
            }
        }

        SeekBarSection(
            trackUri = track.uri,
            durationMs = player.durationMs,
            positionFlow = vm.positionMs,
            onSeek = vm::seekMs,
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = vm::toggleShuffle) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (player.shuffle) RustifyColors.Accent else RustifyColors.TextSecondary,
                )
            }
            IconButton(onClick = vm::previous, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = RustifyColors.TextPrimary, modifier = Modifier.size(34.dp))
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(RustifyColors.TextPrimary)
                    .clickable(onClick = vm::togglePause),
                contentAlignment = Alignment.Center,
            ) {
                if (player.audioLoading) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                } else {
                    Icon(
                        imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (player.isOn) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            IconButton(onClick = vm::next, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = RustifyColors.TextPrimary, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = vm::cycleRepeat) {
                val icon = if (player.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                val tint = if (player.repeat != "off") RustifyColors.Accent else RustifyColors.TextSecondary
                Icon(icon, contentDescription = "Repeat", tint = tint)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val connect by vm.connect.collectAsState()
            IconButton(onClick = { vm.setDevicesSheetOpen(true) }) {
                Icon(
                    Icons.Rounded.SpeakerGroup,
                    contentDescription = "Devices",
                    tint = if (connect.connected) RustifyColors.Accent else RustifyColors.TextSecondary,
                )
            }
            IconButton(onClick = {
                val next = if (panel == PlayerPanel.Lyrics) PlayerPanel.Cover else PlayerPanel.Lyrics
                panel = next
                vm.setLyricsVisible(next == PlayerPanel.Lyrics)
            }) {
                Icon(
                    Icons.Rounded.Lyrics,
                    contentDescription = "Lyrics",
                    tint = if (panel == PlayerPanel.Lyrics) RustifyColors.Accent else RustifyColors.TextSecondary,
                )
            }
            IconButton(onClick = {
                val next = if (panel == PlayerPanel.Queue) PlayerPanel.Cover else PlayerPanel.Queue
                panel = next
                vm.setLyricsVisible(false)
            }) {
                Icon(
                    Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    tint = if (panel == PlayerPanel.Queue) RustifyColors.Accent else RustifyColors.TextSecondary,
                )
            }
        }

        player.error?.let { err ->
            Text(
                err,
                style = MaterialTheme.typography.labelMedium,
                color = RustifyColors.Danger,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun SeekBarSection(
    trackUri: String,
    durationMs: Long,
    positionFlow: StateFlow<Long>,
    onSeek: (Long) -> Unit,
) {
    val pos by positionFlow.collectAsState()
    var draggingPos by remember(trackUri) { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(1L).toFloat()
    val displayPos = draggingPos ?: pos.toFloat().coerceIn(0f, duration)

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
            inactiveTrackColor = Color(0x38FFFFFF),
        ),
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatDuration(displayPos.toLong()), style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
        Text(formatDuration(durationMs), style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
    }
}

@Composable
private fun LyricsView(
    ui: UiState,
    positionFlow: StateFlow<Long>,
    onSeek: (Long) -> Unit,
) {
    when {
        ui.lyricsLoading -> CircularProgressIndicator(color = RustifyColors.Accent)
        ui.lyricsError != null -> Text(ui.lyricsError, color = RustifyColors.TextSecondary)
        ui.lyrics == null || ui.lyrics.lines.isEmpty() -> Text("No lyrics found for this song.", color = RustifyColors.TextSecondary)
        else -> {
            val pos by positionFlow.collectAsState()
            val lines = ui.lyrics.lines
            val activeIdx = remember(pos, lines) { lines.indexOfLast { it.startMs <= pos } }
            val listState = rememberLazyListState()
            LaunchedEffect(activeIdx) {
                if (activeIdx >= 0) {
                    listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.startMs}" }) { idx, line ->
                    val active = idx == activeIdx
                    Text(
                        text = line.words.ifBlank { "♪" },
                        fontSize = if (active) 22.sp else 19.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else Color(0x70FFFFFF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (line.startMs > 0) onSeek(line.startMs)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueView(player: PlayerSnapshot, vm: RustifyViewModel) {
    if (player.upcoming.isEmpty()) {
        Text("Queue is empty", color = RustifyColors.TextSecondary)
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
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(url = item.track.artUrl, round = false, sizeHintDp = 48, modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.track.title, color = RustifyColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${item.track.artists} · ${item.source}",
                        style = MaterialTheme.typography.labelMedium,
                        color = RustifyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.source == "queue") {
                    IconButton(onClick = { vm.removeUpcoming(idx) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = RustifyColors.TextSecondary)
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
    val connect by connectFlow.collectAsState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RustifyColors.Surface,
        contentColor = RustifyColors.TextPrimary,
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
                    Text("Connect to a device", style = MaterialTheme.typography.titleLarge, color = RustifyColors.TextPrimary)
                    Text(
                        connect.status.ifBlank { if (connect.connected) "Connected" else "Offline" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (connect.connected) RustifyColors.Accent else RustifyColors.TextSecondary,
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh devices", tint = RustifyColors.TextSecondary)
                }
            }

            if (!connect.enabled) {
                Text(
                    "Spotify Connect is turned off. Enable it to sync playback and control Rustify from Spotify.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RustifyColors.TextSecondary,
                )
                Button(
                    onClick = { onToggleEnabled(true) },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RustifyColors.Accent),
                ) {
                    Text("Enable Spotify Connect", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            } else if (connect.devices.isEmpty()) {
                Text(
                    "Looking for devices on your Spotify account…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = RustifyColors.TextSecondary,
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
                            .background(if (dev.isActive) Color(0x1E1ED760) else Color.Transparent)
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
                            tint = if (dev.isActive) RustifyColors.Accent else RustifyColors.TextPrimary,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (dev.isSelf) "${dev.name} (This phone)" else dev.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dev.isActive) RustifyColors.Accent else RustifyColors.TextPrimary,
                            )
                            Text(
                                when {
                                    dev.isActive -> "Active device"
                                    dev.canTransfer -> "Tap to transfer playback"
                                    else -> "Available"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = RustifyColors.TextSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}
