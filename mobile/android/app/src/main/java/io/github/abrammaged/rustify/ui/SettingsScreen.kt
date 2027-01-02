package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.ActiveSheet
import io.github.abrammaged.rustify.AuthUiState
import io.github.abrammaged.rustify.DetailRoute
import io.github.abrammaged.rustify.LyricHighlightMode
import io.github.abrammaged.rustify.LyricTextSize
import io.github.abrammaged.rustify.ProxyConfig
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState

@Composable
fun SettingsScreen(
    ui: UiState,
    formatLabel: String,
    sampleRate: Int,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onScanLocal: () -> Unit = vm::scanLocalFiles,
) {
    val theme = LocalRustifyTheme.current
    val connect by vm.connect.collectAsState()
    val appearance by vm.appearance.collectAsState()
    val audio = ui.audioSettings
    val extras = ui.playbackExtras

    val qualities = remember {
        listOf(
            Triple("auto", "Automatic", "Adjusts quality to your connection"),
            Triple("lossless", "Lossless", "Up to 24-bit FLAC · up to 1 GB/hr"),
            Triple("very_high", "Very High", "320 kbps · 0.14 GB/hr"),
            Triple("high", "High", "160 kbps · 0.07 GB/hr"),
            Triple("normal", "Normal", "96 kbps · 0.04 GB/hr"),
            Triple("low", "Low", "24 kbps · 0.01 GB/hr"),
        )
    }
    val volumeLevels = remember { listOf("loud" to "Loud", "normal" to "Normal", "quiet" to "Quiet") }
    val cacheLimits = remember { listOf(128L to "128", 256L to "256", 512L to "512", 1024L to "1G", 2048L to "2G") }
    val proxyModes = remember {
        listOf("auto" to "Auto", "off" to "Off", "http" to "HTTP", "socks4" to "SOCKS4", "socks5" to "SOCKS5")
    }

    var proxyMode by remember(ui.proxyConfig.mode) { mutableStateOf(ui.proxyConfig.mode) }
    var proxyHost by remember(ui.proxyConfig.host) { mutableStateOf(ui.proxyConfig.host) }
    var proxyPort by remember(ui.proxyConfig.port) { mutableStateOf(if (ui.proxyConfig.port > 0) ui.proxyConfig.port.toString() else "") }
    var proxyUser by remember(ui.proxyConfig.username) { mutableStateOf(ui.proxyConfig.username) }
    var proxyPass by remember(ui.proxyConfig.password) { mutableStateOf(ui.proxyConfig.password) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Account card
        item {
            ThemeCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CoverArt(url = ui.profile?.avatarUrl, round = true, sizeHintDp = 56, modifier = Modifier.size(52.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            ui.profile?.name?.ifBlank { null }
                                ?: (ui.auth as? AuthUiState.SignedIn)?.username
                                ?: "Spotify Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                        )
                        ui.profile?.username?.takeIf(String::isNotBlank)?.let {
                            Text("@$it", style = MaterialTheme.typography.bodyMedium, color = theme.textSecondary)
                        }
                    }
                    OutlinedButton(onClick = vm::logout, shape = CircleShape) {
                        Text("Sign out", color = theme.danger)
                    }
                }
            }
        }

        // Playback section (desktop Screenshots 1, 2, 3)
        item { SettingsSectionTitle("Playback") }
        item {
            ThemeCard {
                SettingToggleRow(
                    title = "Normalize volume",
                    subtitle = "All songs play equally loud",
                    checked = audio.normalize,
                    onCheckedChange = { vm.setNormalize(it, audio.volumeLevel) },
                )
                if (audio.normalize) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Volume level", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                        SegmentedPills(
                            options = volumeLevels,
                            selectedKey = audio.volumeLevel,
                            onSelect = { lvl -> vm.setNormalize(true, lvl) },
                        )
                    }
                }
                HorizontalDivider(color = theme.surfaceBorder, modifier = Modifier.padding(vertical = 10.dp))

                Text("Streaming quality", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                if (formatLabel.isNotBlank()) {
                    val rate = if (sampleRate > 0) " · ${sampleRate / 1000} kHz" else ""
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Currently playing:", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
                        Surface(color = theme.accent.copy(alpha = 0.22f), shape = CircleShape) {
                            Text(
                                "$formatLabel$rate",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qualities, key = { it.first }) { (key, label, _) ->
                        SpotifyPill(
                            label = label,
                            selected = audio.quality == key,
                            onClick = { vm.setAudioQuality(key) },
                        )
                    }
                }
                qualities.firstOrNull { it.first == audio.quality }?.third?.let { desc ->
                    Spacer(Modifier.height(6.dp))
                    Text(desc, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
                }

                HorizontalDivider(color = theme.surfaceBorder, modifier = Modifier.padding(vertical = 10.dp))

                SettingsLinkRow(
                    icon = Icons.Rounded.Equalizer,
                    title = "Equalizer & Sound Effects",
                    subtitle = if (audio.eqEnabled) {
                        "${if (audio.eqPro) "12-band Pro" else "6-band Basic"} · ${audio.eqPreset}"
                    } else "Off · 6-band / 12-band Pro + live Spectrum",
                    onClick = { vm.openSheet(ActiveSheet.Equalizer) },
                )
                SettingsLinkRow(
                    icon = Icons.Rounded.Speed,
                    title = "Transpose, Tempo & Vinyl",
                    subtitle = "Pitch ${if (extras.transposeAll >= 0) "+${extras.transposeAll}" else "${extras.transposeAll}"} st · Tempo ${(extras.paceAll * 100).toInt()}%${if (extras.vinyl) " · Vinyl" else ""}",
                    onClick = { vm.openSheet(ActiveSheet.TransposeTempo) },
                )
                SettingsLinkRow(
                    icon = Icons.Rounded.Tune,
                    title = "Mix & Transitions",
                    subtitle = if (extras.mixEnabled) "${extras.mixPreset} · ${extras.mixBars} bars" else "Off · Beatmatched DJ transitions",
                    onClick = { vm.openSheet(ActiveSheet.Mix) },
                )
                SettingsLinkRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep timer",
                    subtitle = when {
                        ui.sleepAtTrackEnd -> "Pausing at end of track"
                        ui.sleepTimerEndMs != null -> "Active"
                        else -> "Off"
                    },
                    onClick = { vm.openSheet(ActiveSheet.SleepTimer) },
                )

                HorizontalDivider(color = theme.surfaceBorder, modifier = Modifier.padding(vertical = 8.dp))

                SettingToggleRow(
                    title = "Smart Shuffle",
                    subtitle = "Weaves recommendations into shuffled playlists",
                    checked = extras.smartShuffle,
                    onCheckedChange = { vm.setPlaybackToggles(smartShuffle = it) },
                )
                SettingToggleRow(
                    title = "Auto-advance",
                    subtitle = "Continue automatically to the next track",
                    checked = extras.autoAdvance,
                    onCheckedChange = { vm.setPlaybackToggles(autoAdvance = it) },
                )
                SettingToggleRow(
                    title = "Autoplay",
                    subtitle = "Keep playing similar songs when your queue ends",
                    checked = extras.autoplay,
                    onCheckedChange = { vm.setPlaybackToggles(autoplay = it) },
                )
            }
        }

        // Downloads section
        item { SettingsSectionTitle("Downloads") }
        item {
            ThemeCard {
                Text("Download quality", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                Text(
                    "${ui.storageInfo.downloadedUris.size} offline collections (${ui.storageInfo.downloadedCount} tracks) saved on this phone",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textSecondary,
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qualities, key = { "dl_${it.first}" }) { (key, label, _) ->
                        SpotifyPill(
                            label = label,
                            selected = extras.downloadQuality == key,
                            onClick = { vm.setDownloadQuality(key) },
                        )
                    }
                }
                HorizontalDivider(color = theme.surfaceBorder, modifier = Modifier.padding(vertical = 10.dp))
                SettingsLinkRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Local music & exported songs",
                    subtitle = "${ui.localTracks.size} local files · Open & scan device audio",
                    onClick = { vm.pushDetail(DetailRoute.LocalFiles) },
                )
                Text(
                    "Exports to Music/Rustify (survives uninstall on Android 10+)",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textSecondary,
                )
            }
        }

        // Spotify Connect & Sync
        item { SettingsSectionTitle("Spotify Connect & Sync") }
        item {
            ThemeCard {
                SettingToggleRow(
                    title = "Spotify Connect",
                    subtitle = connect.status.ifBlank { if (connect.connected) "Connected · Syncing with Spotify" else "Off" },
                    checked = connect.enabled,
                    onCheckedChange = { vm.setConnect(it, connect.privateSession) },
                )
                if (connect.enabled) {
                    SettingToggleRow(
                        title = "Private session",
                        subtitle = "Turn off to show listening activity in Spotify & Discord",
                        checked = connect.privateSession,
                        onCheckedChange = { vm.setConnect(true, it) },
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingsLinkRow(
                        icon = Icons.Rounded.SpeakerGroup,
                        title = "Available devices",
                        subtitle = "${connect.devices.size} devices on your Spotify account",
                        onClick = { vm.openSheet(ActiveSheet.Devices) },
                    )
                }
            }
        }

        // Appearance shortcuts (desktop Screenshot 3)
        item { SettingsSectionTitle("Appearance") }
        item {
            ThemeCard {
                SettingsLinkRow(
                    icon = Icons.Rounded.Palette,
                    title = "Themes",
                    subtitle = "${appearance.skin.label} · Color palette: ${appearance.colorThemeId.replace('_', ' ').replaceFirstChar(Char::uppercase)}",
                    onClick = { vm.pushDetail(DetailRoute.Themes(initialTab = 0)) },
                )
                SettingsLinkRow(
                    icon = Icons.Rounded.Tune,
                    title = "Appearance, icons & Snow",
                    subtitle = "Corners, density, 6 app icons, Snow, artwork quality",
                    onClick = { vm.pushDetail(DetailRoute.Themes(initialTab = 1)) },
                )
            }
        }

        // Lyrics section (desktop Screenshot 5)
        item { SettingsSectionTitle("Lyrics") }
        item {
            ThemeCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Text size", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                    SegmentedPills(
                        options = LyricTextSize.entries.map { it.id to it.label },
                        selectedKey = appearance.lyricSize.id,
                        onSelect = { id -> vm.updateAppearance { it.copy(lyricSize = LyricTextSize.fromId(id)) } },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Highlight", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                    SegmentedPills(
                        options = LyricHighlightMode.entries.map { it.id to it.label },
                        selectedKey = appearance.lyricMode.id,
                        onSelect = { id -> vm.updateAppearance { it.copy(lyricMode = LyricHighlightMode.fromId(id)) } },
                    )
                }
                Spacer(Modifier.height(10.dp))
                SettingToggleRow(
                    title = "Furigana above kanji",
                    checked = appearance.lyricFurigana,
                    onCheckedChange = { on -> vm.updateAppearance { it.copy(lyricFurigana = on) } },
                )
                SettingToggleRow(
                    title = "Japanese, Korean and Chinese in Latin letters",
                    checked = appearance.lyricRoman,
                    onCheckedChange = { on -> vm.updateAppearance { it.copy(lyricRoman = on) } },
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Timing adjustment", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            vm.updateAppearance { it.copy(lyricOffsetMs = (it.lyricOffsetMs - 100).coerceAtLeast(-5000)) }
                        }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "-100 ms", tint = theme.textPrimary)
                        }
                        Surface(color = theme.buttonBg, shape = CircleShape) {
                            Text(
                                "${if (appearance.lyricOffsetMs >= 0) "+" else ""}${appearance.lyricOffsetMs} ms",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        IconButton(onClick = {
                            vm.updateAppearance { it.copy(lyricOffsetMs = (it.lyricOffsetMs + 100).coerceAtMost(5000)) }
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = "+100 ms", tint = theme.textPrimary)
                        }
                    }
                }
            }
        }

        // Storage section (desktop Screenshot 5)
        item { SettingsSectionTitle("Storage") }
        item {
            ThemeCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Cache limit", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                    SegmentedPills(
                        options = cacheLimits.map { it.first.toString() to it.second },
                        selectedKey = ui.storageInfo.cacheLimitMb.toString(),
                        onSelect = { mb -> vm.setCacheLimit(mb.toLongOrNull() ?: 512L) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = vm::clearCache,
                    shape = CircleShape,
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = theme.textPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Clear cache, ${formatBytes(ui.storageInfo.cacheBytes)}", color = theme.textPrimary)
                }
            }
        }

        // Proxy section (desktop Screenshot 5)
        item { SettingsSectionTitle("Proxy") }
        item {
            ThemeCard {
                Text("Proxy type", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = theme.textPrimary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(proxyModes, key = { it.first }) { (mode, label) ->
                        SpotifyPill(
                            label = label,
                            selected = proxyMode == mode,
                            onClick = {
                                proxyMode = mode
                                if (mode == "auto" || mode == "off") {
                                    vm.setProxy(ui.proxyConfig.copy(mode = mode))
                                }
                            },
                        )
                    }
                }
                if (proxyMode != "auto" && proxyMode != "off") {
                    val parsedPort = proxyPort.toIntOrNull()
                    val proxyValid = proxyHost.trim().isNotEmpty() && parsedPort != null && parsedPort in 1..65535
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proxyHost,
                            onValueChange = { proxyHost = it },
                            label = { Text("Host") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder,
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                            ),
                            modifier = Modifier.weight(2f),
                        )
                        OutlinedTextField(
                            value = proxyPort,
                            onValueChange = { proxyPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder,
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proxyUser,
                            onValueChange = { proxyUser = it },
                            label = { Text("Username") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder,
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = proxyPass,
                            onValueChange = { proxyPass = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false,
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.surfaceBorder,
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        enabled = proxyValid,
                        onClick = {
                            val portNum = parsedPort ?: return@Button
                            vm.setProxy(
                                ProxyConfig(
                                    mode = proxyMode,
                                    host = proxyHost.trim(),
                                    port = portNum,
                                    username = proxyUser.trim(),
                                    password = proxyPass,
                                )
                            )
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                    ) {
                        Text("Save proxy", color = theme.ink, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (ui.proxyConfig.mode == "auto") "Uses the proxy set in your system, if there is one."
                        else "Direct connection without a proxy.",
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    val theme = LocalRustifyTheme.current
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = theme.textPrimary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = theme.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = theme.textSecondary)
    }
}
