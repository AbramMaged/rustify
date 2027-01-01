package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.abrammaged.rustify.AuthUiState
import io.github.abrammaged.rustify.Card
import io.github.abrammaged.rustify.DetailContent
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.Track
import io.github.abrammaged.rustify.UiState
import kotlin.math.roundToInt

@Composable
fun LoginScreen(
    auth: AuthUiState,
    onStartLogin: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RustifyColors.Background)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(RustifyColors.Accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = "Rustify",
                    tint = Color(0xFF06160B),
                    modifier = Modifier.size(38.dp),
                )
            }
            Text("Rustify", style = MaterialTheme.typography.headlineMedium, color = RustifyColors.TextPrimary)
            Text(
                "Native Spotify playback powered by Rustify's Rust engine.",
                style = MaterialTheme.typography.bodyMedium,
                color = RustifyColors.TextSecondary,
            )

            Spacer(Modifier.height(8.dp))

            when (auth) {
                AuthUiState.Checking -> CircularProgressIndicator(color = RustifyColors.Accent)
                is AuthUiState.SignedOut -> {
                    auth.message?.let { msg ->
                        Text(msg, color = RustifyColors.Danger, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(
                        onClick = onStartLogin,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RustifyColors.Accent),
                    ) {
                        Text("Sign in with Spotify", fontWeight = FontWeight.SemiBold)
                    }
                }
                is AuthUiState.WaitingLogin -> {
                    Surface(
                        color = RustifyColors.Surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, RustifyColors.GlassBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Enter this code in Spotify", color = RustifyColors.TextSecondary)
                            Text(
                                text = auth.code.userCode,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 3.sp,
                                color = RustifyColors.TextPrimary,
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(auth.code.userCode))
                                },
                            )
                            Text(
                                "Tap code to copy · Waiting for approval…",
                                style = MaterialTheme.typography.labelMedium,
                                color = RustifyColors.TextSecondary,
                            )
                            Button(
                                onClick = { onOpenUrl(auth.code.verificationUriComplete) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RustifyColors.Accent),
                            ) {
                                Text("Open Spotify login page")
                            }
                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(24.dp),
                            ) {
                                Text("Cancel", color = RustifyColors.TextSecondary)
                            }
                        }
                    }
                }
                is AuthUiState.SignedIn -> Unit
            }
        }
    }
}

@Composable
fun HomeScreen(ui: UiState, vm: RustifyViewModel, bottomPadding: PaddingValues) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = ui.home?.greeting?.ifBlank { "Home" } ?: "Home",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RustifyColors.TextPrimary,
                )
                IconButton(onClick = { vm.loadHome() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = RustifyColors.TextSecondary)
                }
            }
        }

        val chips = ui.home?.chips.orEmpty()
        if (chips.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = ui.homeFacet.isEmpty(),
                            onClick = { vm.loadHome("") },
                            label = { Text("All") },
                            colors = chipColors(),
                        )
                    }
                    items(chips, key = { it.id }) { chip ->
                        FilterChip(
                            selected = ui.homeFacet == chip.id,
                            onClick = { vm.loadHome(chip.id) },
                            label = { Text(chip.label) },
                            colors = chipColors(),
                        )
                    }
                }
            }
        }

        if (ui.homeLoading && ui.home == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RustifyColors.Accent)
                }
            }
        } else if (ui.homeError != null && ui.home == null) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(ui.homeError, color = RustifyColors.TextSecondary)
                    OutlinedButton(onClick = { vm.loadHome() }) { Text("Retry") }
                }
            }
        } else {
            val sections = ui.home?.sections.orEmpty().filter { it.cards.isNotEmpty() }
            itemsIndexed(sections, key = { idx, s -> "${idx}_${s.uri}_${s.title}" }) { _, section ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (section.title.isNotBlank()) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = RustifyColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(section.cards, key = { cIdx, c -> "${cIdx}_${c.uri}" }) { _, card ->
                            MediaCard(card = card, onClick = { vm.openCard(card) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(ui: UiState, vm: RustifyViewModel, bottomPadding: PaddingValues) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = ui.searchQuery,
            onValueChange = vm::onSearchQueryChange,
            placeholder = { Text("Songs, artists, albums, playlists", color = RustifyColors.TextSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = RustifyColors.TextSecondary) },
            trailingIcon = {
                if (ui.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { vm.onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = RustifyColors.TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = RustifyColors.Surface,
                unfocusedContainerColor = RustifyColors.Surface,
                focusedBorderColor = RustifyColors.Accent,
                unfocusedBorderColor = RustifyColors.GlassBorder,
                focusedTextColor = RustifyColors.TextPrimary,
                unfocusedTextColor = RustifyColors.TextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )

        if (ui.searchLoading) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RustifyColors.Accent)
            }
        } else {
            val res = ui.searchResults
            if (res == null) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Search Spotify's catalog directly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = RustifyColors.TextSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
                ) {
                    if (res.tracks.isNotEmpty()) {
                        item { SectionHeader("Songs") }
                        itemsIndexed(res.tracks.take(15), key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                            TrackRow(
                                track = track,
                                active = ui.player.nowPlaying?.uri == track.uri,
                                onClick = { vm.playContext("Search: ${res.query}", "search:${res.query.trim()}", idx) },
                                onQueue = { vm.addToQueue(track) },
                            )
                        }
                    }
                    if (res.artists.isNotEmpty()) {
                        item { SectionHeader("Artists") }
                        item { CardRow(res.artists.take(12), vm::openCard) }
                    }
                    if (res.albums.isNotEmpty()) {
                        item { SectionHeader("Albums") }
                        item { CardRow(res.albums.take(12), vm::openCard) }
                    }
                    if (res.playlists.isNotEmpty()) {
                        item { SectionHeader("Playlists") }
                        item { CardRow(res.playlists.take(12), vm::openCard) }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(ui: UiState, vm: RustifyViewModel, bottomPadding: PaddingValues) {
    val filters = listOf("all" to "All", "playlist" to "Playlists", "album" to "Albums", "artist" to "Artists")
    val filtered = ui.library.filter { item ->
        ui.libraryFilter == "all" || item.kind == ui.libraryFilter
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp,
        ),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Your Library", style = MaterialTheme.typography.headlineMedium, color = RustifyColors.TextPrimary)
                IconButton(onClick = { vm.loadLibrary() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = RustifyColors.TextSecondary)
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = ui.libraryFilter == key,
                        onClick = { vm.setLibraryFilter(key) },
                        label = { Text(label) },
                        colors = chipColors(),
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.openLikedSongs() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF4C3AE3), Color(0xFF8BE2D6)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Liked Songs", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                    Text("Saved tracks", style = MaterialTheme.typography.bodyMedium, color = RustifyColors.TextSecondary)
                }
            }
        }

        if (ui.libraryLoading && ui.library.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = RustifyColors.Accent)
                }
            }
        } else {
            itemsIndexed(filtered.filter { it.kind != "liked_songs" }, key = { idx, item -> "${idx}_${item.uri}" }) { _, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.openLibraryItem(item) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        url = item.artUrl,
                        round = item.kind == "artist",
                        modifier = Modifier.size(54.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = RustifyColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = item.subtitle.ifBlank { item.kind.replace('_', ' ').replaceFirstChar(Char::uppercase) }
                        Text(
                            sub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RustifyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DetailScreen(ui: UiState, vm: RustifyViewModel, bottomPadding: PaddingValues) {
    val content = ui.detailContent ?: return
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.popDetail() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = RustifyColors.TextPrimary)
            }
            Text(
                text = ui.detailStack.lastOrNull()?.let {
                    when (it) {
                        is io.github.abrammaged.rustify.DetailRoute.Playlist -> it.title
                        is io.github.abrammaged.rustify.DetailRoute.Album -> it.title
                        is io.github.abrammaged.rustify.DetailRoute.Artist -> it.title
                    }
                }.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = RustifyColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when (content) {
            DetailContent.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RustifyColors.Accent)
            }
            is DetailContent.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(content.message, color = RustifyColors.Danger)
            }
            is DetailContent.Playlist -> {
                val p = content.page
                TrackCollectionDetail(
                    title = p.title,
                    subtitle = listOfNotNull(p.owner.takeIf(String::isNotBlank), "${p.tracks.size} songs").joinToString(" · "),
                    artUrl = p.artUrl,
                    tracks = p.tracks,
                    activeUri = ui.player.nowPlaying?.uri,
                    bottomPadding = bottomPadding,
                    onPlayTrack = { idx -> vm.playContext(p.title, p.uri, idx) },
                    onQueueTrack = vm::addToQueue,
                )
            }
            is DetailContent.Album -> {
                val a = content.page
                TrackCollectionDetail(
                    title = a.title,
                    subtitle = listOfNotNull(a.artists.takeIf(String::isNotBlank), a.year.takeIf(String::isNotBlank)).joinToString(" · "),
                    artUrl = a.artUrl,
                    tracks = a.tracks,
                    activeUri = ui.player.nowPlaying?.uri,
                    bottomPadding = bottomPadding,
                    onPlayTrack = { idx -> vm.playContext(a.title, a.uri, idx) },
                    onQueueTrack = vm::addToQueue,
                )
            }
            is DetailContent.Artist -> {
                val a = content.page
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CoverArt(url = a.artUrl, round = true, modifier = Modifier.size(144.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(a.name, style = MaterialTheme.typography.headlineMedium, color = RustifyColors.TextPrimary)
                                if (a.verified) {
                                    Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = Color(0xFF3D9BFF), modifier = Modifier.size(20.dp))
                                }
                            }
                            if (a.monthlyListeners > 0) {
                                Text(
                                    "${formatCount(a.monthlyListeners)} monthly listeners",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RustifyColors.TextSecondary,
                                )
                            }
                            if (a.topTracks.isNotEmpty()) {
                                Button(
                                    onClick = { vm.playContext(a.name, a.uri, 0) },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RustifyColors.Accent),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play top tracks", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    if (a.topTracks.isNotEmpty()) {
                        item { SectionHeader("Popular") }
                        itemsIndexed(a.topTracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                            TrackRow(
                                track = track,
                                active = ui.player.nowPlaying?.uri == track.uri,
                                onClick = { vm.playContext(a.name, a.uri, idx) },
                                onQueue = { vm.addToQueue(track) },
                            )
                        }
                    }
                    if (a.albums.isNotEmpty()) {
                        item { SectionHeader("Albums") }
                        item { CardRow(a.albums, vm::openCard) }
                    }
                    if (a.singles.isNotEmpty()) {
                        item { SectionHeader("Singles & EPs") }
                        item { CardRow(a.singles, vm::openCard) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackCollectionDetail(
    title: String,
    subtitle: String,
    artUrl: String?,
    tracks: List<Track>,
    activeUri: String?,
    bottomPadding: PaddingValues,
    onPlayTrack: (Int) -> Unit,
    onQueueTrack: (Track) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CoverArt(url = artUrl, round = false, modifier = Modifier.size(180.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = RustifyColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = RustifyColors.TextSecondary)
                }
                if (tracks.isNotEmpty()) {
                    Button(
                        onClick = { onPlayTrack(0) },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RustifyColors.Accent),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        itemsIndexed(tracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
            TrackRow(
                track = track,
                active = activeUri == track.uri,
                onClick = { onPlayTrack(idx) },
                onQueue = { onQueueTrack(track) },
            )
        }
    }
}

@Composable
fun SettingsScreen(ui: UiState, vm: RustifyViewModel, bottomPadding: PaddingValues) {
    val qualities = listOf(
        "auto" to "Auto",
        "lossless" to "Lossless (FLAC)",
        "very_high" to "Very High (320 kbps)",
        "high" to "High (160 kbps)",
        "normal" to "Normal (96 kbps)",
        "low" to "Low (24 kbps)",
    )
    // 6 visual bands mapped onto pairs of Rustify's 12-band DSP EQ.
    val bandLabels = listOf("60 Hz", "150 Hz", "400 Hz", "1 kHz", "2.4 kHz", "15 kHz")
    val bandIndices = listOf(listOf(0, 1), listOf(2, 3), listOf(4, 5), listOf(6, 7), listOf(8, 9), listOf(10, 11))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = RustifyColors.TextPrimary)
        }

        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CoverArt(url = ui.profile?.avatarUrl, round = true, modifier = Modifier.size(52.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            ui.profile?.name?.ifBlank { null }
                                ?: (ui.auth as? AuthUiState.SignedIn)?.username
                                ?: "Spotify Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = RustifyColors.TextPrimary,
                        )
                        ui.profile?.username?.takeIf(String::isNotBlank)?.let {
                            Text("@$it", style = MaterialTheme.typography.bodyMedium, color = RustifyColors.TextSecondary)
                        }
                    }
                    OutlinedButton(onClick = vm::logout, shape = RoundedCornerShape(20.dp)) {
                        Text("Sign out", color = RustifyColors.Danger)
                    }
                }
            }
        }

        item {
            SettingsCard {
                Text("Streaming quality", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    qualities.forEach { (key, label) ->
                        val selected = ui.audioSettings.quality == key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) RustifyColors.SurfaceHigh else Color.Transparent)
                                .clickable { vm.setAudioQuality(key) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(label, color = if (selected) RustifyColors.Accent else RustifyColors.TextPrimary)
                            if (selected) {
                                Text("Active", style = MaterialTheme.typography.labelMedium, color = RustifyColors.Accent)
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = RustifyColors.Accent)
                        Text("Equalizer", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                    }
                    Switch(
                        checked = ui.audioSettings.eqEnabled,
                        onCheckedChange = { enabled -> vm.updateEqualizer(enabled, ui.audioSettings.eqGains) },
                        colors = SwitchDefaults.colors(checkedTrackColor = RustifyColors.Accent),
                    )
                }
                Spacer(Modifier.height(8.dp))
                val gains = ui.audioSettings.eqGains
                bandLabels.forEachIndexed { idx, label ->
                    val pair = bandIndices[idx]
                    val current = gains.getOrElse(pair[0]) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, modifier = Modifier.width(58.dp), style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
                        Slider(
                            value = current,
                            onValueChange = { value ->
                                val next = gains.toMutableList()
                                while (next.size < 12) next.add(0f)
                                pair.forEach { next[it] = value }
                                vm.updateEqualizer(true, next)
                            },
                            valueRange = -12f..12f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = RustifyColors.Accent,
                                activeTrackColor = RustifyColors.Accent,
                            ),
                        )
                        Text(
                            "${current.roundToInt()} dB",
                            modifier = Modifier.width(44.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = RustifyColors.TextSecondary,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { vm.updateEqualizer(ui.audioSettings.eqEnabled, List(12) { 0f }) },
                    modifier = Modifier.align(Alignment.End),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text("Reset flat", color = RustifyColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        color = RustifyColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, RustifyColors.GlassBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = RustifyColors.TextPrimary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
    )
}

@Composable
private fun CardRow(cards: List<Card>, onClick: (Card) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(cards, key = { idx, c -> "${idx}_${c.uri}" }) { _, card ->
            MediaCard(card = card, onClick = { onClick(card) })
        }
    }
}

@Composable
private fun MediaCard(card: Card, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        CoverArt(
            url = card.artUrl,
            round = card.round || card.kind == "artist",
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = card.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = RustifyColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.subtitle.isNotBlank()) {
            Text(
                text = card.subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = RustifyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    active: Boolean,
    onClick: () -> Unit,
    onQueue: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(url = track.artUrl, round = false, modifier = Modifier.size(48.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (active) RustifyColors.Accent else RustifyColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artists,
                style = MaterialTheme.typography.labelMedium,
                color = RustifyColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onQueue) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Add to queue",
                tint = RustifyColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun CoverArt(url: String?, round: Boolean, modifier: Modifier = Modifier) {
    val shape = if (round) CircleShape else RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(RustifyColors.SurfaceHigh)
            .border(1.dp, RustifyColors.GlassBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (round) Icons.Rounded.Person else Icons.Rounded.Album,
                contentDescription = null,
                tint = RustifyColors.TextSecondary,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = RustifyColors.Surface,
    labelColor = RustifyColors.TextPrimary,
    selectedContainerColor = RustifyColors.Accent,
    selectedLabelColor = Color(0xFF06160B),
)

private fun formatCount(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
    n >= 1_000 -> String.format("%.1fK", n / 1_000.0)
    else -> n.toString()
}
