package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.ActiveSheet
import io.github.abrammaged.rustify.ConnectDevice
import io.github.abrammaged.rustify.ConnectState
import io.github.abrammaged.rustify.PlayerSnapshot
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/**
 * Exact 1:1 Android Spotify Queue bottom sheet:
 * Header ("Queue" + "Edit"), active row with live PlayingEqBars + white Pause circle,
 * upcoming tracks with drag/edit controls, and 3 bottom cards (Shuffle, Repeat, Timer).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyQueueSheet(
    player: PlayerSnapshot,
    connect: ConnectState,
    ui: UiState,
    vm: RustifyViewModel,
    onDismiss: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editMode by remember { mutableStateOf(false) }
    val activeDev = connect.devices.firstOrNull { it.isActive }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1E1E1E),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Queue", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                if (!player.isRemote) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (editMode && player.upcoming.any { it.source == "queue" }) {
                            Surface(
                                color = Color(0xFF333333),
                                shape = CircleShape,
                                modifier = Modifier.clip(CircleShape).clickable { vm.clearQueue() },
                            ) {
                                Text("Clear", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                            }
                        }
                        Surface(
                            color = if (editMode) theme.accent else Color(0xFF333333),
                            shape = CircleShape,
                            modifier = Modifier.clip(CircleShape).clickable { editMode = !editMode },
                        ) {
                            Text(
                                if (editMode) "Done" else "Edit",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (editMode) theme.ink else Color.White,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Playing ${player.contextLabel.ifBlank { "Now Playing" }}",
                fontSize = 13.5.sp,
                color = Color(0xD9FFFFFF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (connect.connected && activeDev != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 3.dp),
                ) {
                    Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = theme.accent, modifier = Modifier.size(14.dp))
                    Text(activeDev.name, fontSize = 12.5.sp, color = theme.accent)
                }
            }
            Spacer(Modifier.height(14.dp))

            player.nowPlaying?.let { now ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(url = now.artUrl, round = false, sizeHintDp = 52, radiusOverride = 4.dp, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlayingEqBars(playing = player.isPlaying, color = theme.accent)
                            Text(now.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = theme.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(now.artists, fontSize = 13.sp, color = Color(0xAAFFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .pressScale(0.92f)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = vm::togglePause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (player.isOn) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(300.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(player.upcoming, key = { idx, item -> "${item.track.uri}_$idx" }) { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !player.isRemote) { vm.playUpcoming(idx) }
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(url = item.track.artUrl, round = false, sizeHintDp = 52, radiusOverride = 4.dp, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.track.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.track.artists, fontSize = 13.sp, color = Color(0xAAFFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!player.isRemote && editMode && item.source == "queue") {
                            if (idx > 0) {
                                IconButton(onClick = { vm.moveUpcoming(idx, idx - 1) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Up", tint = Color(0xCCFFFFFF), modifier = Modifier.size(18.dp))
                                }
                            }
                            if (idx + 1 < player.upcoming.size) {
                                IconButton(onClick = { vm.moveUpcoming(idx, idx + 1) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Down", tint = Color(0xCCFFFFFF), modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { vm.removeUpcoming(idx) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color(0xAAFFFFFF), modifier = Modifier.size(18.dp))
                            }
                        } else if (!player.isRemote) {
                            Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = Color(0x88FFFFFF), modifier = Modifier.padding(horizontal = 6.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QueueActionCard(
                    icon = Icons.Rounded.Shuffle,
                    label = "Shuffle",
                    active = player.shuffle,
                    accent = theme.accent,
                    onClick = vm::toggleShuffle,
                    modifier = Modifier.weight(1f),
                )
                QueueActionCard(
                    icon = if (player.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    label = "Repeat",
                    active = player.repeat != "off",
                    accent = theme.accent,
                    onClick = vm::cycleRepeat,
                    modifier = Modifier.weight(1f),
                )
                QueueActionCard(
                    icon = Icons.Rounded.Timer,
                    label = "Timer",
                    active = ui.sleepTimerEndMs != null || ui.sleepAtTrackEnd,
                    accent = theme.accent,
                    onClick = {
                        onDismiss()
                        vm.openSheet(ActiveSheet.SleepTimer)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QueueActionCard(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xFF2B2B2B),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(66.dp)
            .pressScale(0.95f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = label, tint = if (active) accent else Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (active) accent else Color.White)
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
    onSetVolume: (String, Float) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val connect by connectFlow.collectAsState()
    val activeRemote = connect.devices.firstOrNull { it.isActive && !it.isSelf }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1E1E1E),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                    Text("Connect to a device", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        connect.status.ifBlank { if (connect.connected) "Connected" else "Offline" },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (connect.connected) theme.accent else Color(0xAAFFFFFF),
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh devices", tint = Color(0xCCFFFFFF))
                }
            }

            if (!connect.enabled) {
                Text(
                    "Spotify Connect is turned off. Enable it to sync playback and control Rustify from Spotify.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xAAFFFFFF),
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
                    color = Color(0xAAFFFFFF),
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
                        Icon(icon, contentDescription = null, tint = if (dev.isActive) theme.accent else Color.White)
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (dev.isSelf) "${dev.name} (This phone)" else dev.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dev.isActive) theme.accent else Color.White,
                            )
                            Text(
                                when {
                                    dev.isActive && !dev.isSelf -> "Listening on this device · Remote control active"
                                    dev.isActive -> "Active device"
                                    dev.canTransfer -> "Tap to transfer playback"
                                    else -> "Available"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xAAFFFFFF),
                            )
                        }
                    }
                }
                if (activeRemote != null) {
                    Surface(
                        color = Color(0xFF2A2A2A),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
                                    Text(
                                        "${activeRemote.name} volume",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                    )
                                }
                                Text(
                                    "${(activeRemote.volume * 100f).roundToInt()}%",
                                    fontSize = 12.sp,
                                    color = Color(0xB3FFFFFF),
                                )
                            }
                            SpotifySeekBar(
                                value = activeRemote.volume,
                                valueRange = 0f..1f,
                                onValueChange = { v -> onSetVolume(activeRemote.id, v) },
                                onValueChangeFinished = {},
                                activeColor = theme.accent,
                                inactiveColor = Color(0x33FFFFFF),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
