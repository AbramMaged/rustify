package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.PlayerSnapshot
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState

@Composable
fun MiniPlayerBar(
    player: PlayerSnapshot,
    onExpand: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
) {
    val track = player.nowPlaying ?: return
    val progress = if (player.durationMs > 0) {
        (player.positionMs.toFloat() / player.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = RustifyColors.SurfaceHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, RustifyColors.GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clickable(onClick = onExpand),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(url = track.artUrl, round = false, modifier = Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = RustifyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artists,
                        style = MaterialTheme.typography.labelMedium,
                        color = RustifyColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (player.audioLoading) {
                    CircularProgressIndicator(
                        color = RustifyColors.Accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp).padding(end = 4.dp),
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
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = RustifyColors.Accent,
                trackColor = Color(0x22FFFFFF),
            )
        }
    }
}

private enum class PlayerPanel { Cover, Lyrics, Queue }

@Composable
fun FullPlayerOverlay(ui: UiState, vm: RustifyViewModel) {
    val player = ui.player
    val track = player.nowPlaying ?: return
    var panel by remember { mutableStateOf(PlayerPanel.Cover) }
    var draggingPos by remember(track.uri) { mutableStateOf<Float?>(null) }

    val tintColor = track.color?.let { Color(it or 0xFF000000.toInt()).copy(alpha = 0.32f) }
        ?: Color(0xFF1A2538)

    val bg = Brush.verticalGradient(
        colors = listOf(tintColor, RustifyColors.Background, RustifyColors.Background),
    )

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
                    color = RustifyColors.TextSecondary,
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
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .aspectRatio(1f),
                    )
                }
                PlayerPanel.Lyrics -> LyricsView(ui = ui, vm = vm)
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

        val duration = player.durationMs.coerceAtLeast(1L).toFloat()
        val displayPos = draggingPos ?: player.positionMs.toFloat().coerceIn(0f, duration)

        Slider(
            value = displayPos,
            onValueChange = { draggingPos = it },
            onValueChangeFinished = {
                draggingPos?.let { vm.seekMs(it.toLong()) }
                draggingPos = null
            },
            valueRange = 0f..duration,
            colors = SliderDefaults.colors(
                thumbColor = RustifyColors.TextPrimary,
                activeTrackColor = RustifyColors.Accent,
                inactiveTrackColor = Color(0x33FFFFFF),
            ),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(displayPos.toLong()), style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
            Text(formatDuration(player.durationMs), style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
        }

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
                    CircularProgressIndicator(color = RustifyColors.Background, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                } else {
                    Icon(
                        imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (player.isOn) "Pause" else "Play",
                        tint = RustifyColors.Background,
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
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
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
private fun LyricsView(ui: UiState, vm: RustifyViewModel) {
    when {
        ui.lyricsLoading -> CircularProgressIndicator(color = RustifyColors.Accent)
        ui.lyricsError != null -> Text(ui.lyricsError, color = RustifyColors.TextSecondary)
        ui.lyrics == null || ui.lyrics.lines.isEmpty() -> Text("No lyrics found for this song.", color = RustifyColors.TextSecondary)
        else -> {
            val pos = ui.player.positionMs
            val lines = ui.lyrics.lines
            val activeIdx = lines.indexOfLast { it.startMs <= pos }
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
                itemsIndexed(lines) { idx, line ->
                    val active = idx == activeIdx
                    Text(
                        text = line.words.ifBlank { "♪" },
                        fontSize = if (active) 21.sp else 18.sp,
                        lineHeight = 28.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) RustifyColors.TextPrimary else RustifyColors.TextSecondary.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (line.startMs > 0) vm.seekMs(line.startMs)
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
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { vm.playUpcoming(idx) }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(url = item.track.artUrl, round = false, modifier = Modifier.size(44.dp))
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

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%d:%02d".format(mins, secs)
}
