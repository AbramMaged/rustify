package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import io.github.abrammaged.rustify.AppIconManager
import io.github.abrammaged.rustify.AuthUiState
import io.github.abrammaged.rustify.Card
import io.github.abrammaged.rustify.DetailContent
import io.github.abrammaged.rustify.EqConstants
import io.github.abrammaged.rustify.R
import io.github.abrammaged.rustify.RustifyAppIcon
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
            Image(
                painter = painterResource(R.drawable.ic_app_glass),
                contentDescription = "Rustify",
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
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
    val sections = remember(ui.home) {
        ui.home?.sections.orEmpty().filter { it.cards.isNotEmpty() }
    }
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
fun SearchScreen(
    ui: UiState,
    activeTrackUri: String?,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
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
                                active = activeTrackUri == track.uri,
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
    val filters = remember {
        listOf("all" to "All", "playlist" to "Playlists", "album" to "Albums", "artist" to "Artists")
    }
    val filtered = remember(ui.library, ui.libraryFilter) {
        ui.library.filter { item ->
            item.kind != "liked_songs" && (ui.libraryFilter == "all" || item.kind == ui.libraryFilter)
        }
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
            itemsIndexed(filtered, key = { idx, item -> "${idx}_${item.uri}" }) { _, item ->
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
                        sizeHintDp = 56,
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
fun DetailScreen(
    ui: UiState,
    activeTrackUri: String?,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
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
                    activeUri = activeTrackUri,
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
                    activeUri = activeTrackUri,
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
                                active = activeTrackUri == track.uri,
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
fun SettingsScreen(
    ui: UiState,
    formatLabel: String,
    sampleRate: Int,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
    val context = LocalContext.current
    var activeIcon by remember { mutableStateOf(AppIconManager.currentIcon(context)) }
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
    val volumeLevels = remember {
        listOf("loud" to "Loud", "normal" to "Normal", "quiet" to "Quiet")
    }
    val audio = ui.audioSettings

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
                    CoverArt(url = ui.profile?.avatarUrl, round = true, sizeHintDp = 56, modifier = Modifier.size(52.dp))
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
            val connect by vm.connect.collectAsState()
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Spotify Connect & Sync", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                        Text(
                            connect.status.ifBlank { if (connect.connected) "Connected" else "Off" },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (connect.connected) RustifyColors.Accent else RustifyColors.TextSecondary,
                        )
                    }
                    Switch(
                        checked = connect.enabled,
                        onCheckedChange = { vm.setConnect(it, connect.privateSession) },
                        colors = SwitchDefaults.colors(checkedTrackColor = RustifyColors.Accent),
                    )
                }
                if (connect.enabled) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Private session", style = MaterialTheme.typography.bodyMedium, color = RustifyColors.TextPrimary)
                            Text(
                                "Turn off to show playback in Spotify & Discord.",
                                style = MaterialTheme.typography.labelMedium,
                                color = RustifyColors.TextSecondary,
                            )
                        }
                        Switch(
                            checked = connect.privateSession,
                            onCheckedChange = { vm.setConnect(true, it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = RustifyColors.Accent),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.setDevicesSheetOpen(true) },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text("Show devices (${connect.devices.size})", color = RustifyColors.TextPrimary)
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
                    Column(Modifier.weight(1f)) {
                        Text("Normalize volume", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                        Text("All songs play equally loud.", style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
                    }
                    Switch(
                        checked = audio.normalize,
                        onCheckedChange = { vm.setNormalize(it, audio.volumeLevel) },
                        colors = SwitchDefaults.colors(checkedTrackColor = RustifyColors.Accent),
                    )
                }
                if (audio.normalize) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        volumeLevels.forEach { (key, label) ->
                            FilterChip(
                                selected = audio.volumeLevel == key,
                                onClick = { vm.setNormalize(true, key) },
                                label = { Text(label) },
                                colors = chipColors(),
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsCard {
                Text("Streaming quality", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                if (formatLabel.isNotBlank()) {
                    val rate = if (sampleRate > 0) " · ${sampleRate / 1000} kHz" else ""
                    Text(
                        "Currently playing: $formatLabel$rate",
                        style = MaterialTheme.typography.labelMedium,
                        color = RustifyColors.Accent,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    qualities.forEach { (key, label, note) ->
                        val selected = audio.quality == key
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
                            Column(Modifier.weight(1f)) {
                                Text(label, color = if (selected) RustifyColors.Accent else RustifyColors.TextPrimary, fontWeight = FontWeight.Medium)
                                Text(note, style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
                            }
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
                        checked = audio.eqEnabled,
                        onCheckedChange = { enabled -> vm.updateEqualizer(enabled = enabled, persist = true) },
                        colors = SwitchDefaults.colors(checkedTrackColor = RustifyColors.Accent),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !audio.eqPro,
                            onClick = { vm.updateEqualizer(pro = false, persist = true) },
                            label = { Text("Basic (6)") },
                            colors = chipColors(),
                        )
                        FilterChip(
                            selected = audio.eqPro,
                            onClick = { vm.updateEqualizer(pro = true, persist = true) },
                            label = { Text("Pro (12)") },
                            colors = chipColors(),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            vm.updateEqualizer(
                                gains = List(12) { 0f },
                                preset = "Flat",
                                effect = "none",
                                persist = true,
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text("Reset", color = RustifyColors.TextSecondary)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Presets", style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(EqConstants.PRESETS, key = { it.first }) { (name, preset6) ->
                        FilterChip(
                            selected = audio.eqPreset == name,
                            onClick = {
                                vm.updateEqualizer(
                                    enabled = true,
                                    gains = EqConstants.expandBasicTo12(preset6),
                                    preset = name,
                                    persist = true,
                                )
                            },
                            label = { Text(name) },
                            colors = chipColors(),
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                val bandIndices = if (audio.eqPro) (0 until 12).toList() else EqConstants.BASIC_INDICES
                val bandLabels = if (audio.eqPro) EqConstants.PRO_LABELS else EqConstants.BASIC_LABELS
                bandIndices.forEachIndexed { visualIdx, dspIdx ->
                    val current = audio.eqGains.getOrElse(dspIdx) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            bandLabels[visualIdx],
                            modifier = Modifier.width(56.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = RustifyColors.TextSecondary,
                        )
                        Slider(
                            value = current,
                            onValueChange = { value ->
                                val next = audio.eqGains.toMutableList()
                                while (next.size < 12) next.add(0f)
                                next[dspIdx] = value
                                vm.updateEqualizer(
                                    enabled = true,
                                    gains = next,
                                    preset = "Custom",
                                    persist = false,
                                )
                            },
                            onValueChangeFinished = {
                                vm.updateEqualizer(
                                    enabled = true,
                                    gains = audio.eqGains,
                                    preset = "Custom",
                                    persist = true,
                                )
                            },
                            valueRange = -EqConstants.MAX_DB..EqConstants.MAX_DB,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = RustifyColors.Accent,
                                activeTrackColor = RustifyColors.Accent,
                            ),
                        )
                        val rounded = (current * 10f).roundToInt() / 10f
                        Text(
                            if (rounded > 0f) "+${rounded} dB" else "$rounded dB",
                            modifier = Modifier.width(56.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = RustifyColors.TextSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        val preampStr = "%.1f dB".format(audio.eqPreampDb)
                        Text("Auto preamp ($preampStr)", style = MaterialTheme.typography.bodyMedium, color = RustifyColors.TextPrimary)
                        Text("Limiter on", style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
                    }
                    Switch(
                        checked = audio.eqAutoPreamp,
                        onCheckedChange = { vm.updateEqualizer(autoPreamp = it, persist = true) },
                        colors = SwitchDefaults.colors(checkedTrackColor = RustifyColors.Accent),
                    )
                }
                if (!audio.eqAutoPreamp) {
                    Slider(
                        value = audio.eqPreampDb,
                        onValueChange = { vm.updateEqualizer(autoPreamp = false, preampDb = it, persist = false) },
                        onValueChangeFinished = { vm.updateEqualizer(autoPreamp = false, preampDb = audio.eqPreampDb, persist = true) },
                        valueRange = -18f..6f,
                        colors = SliderDefaults.colors(
                            thumbColor = RustifyColors.Accent,
                            activeTrackColor = RustifyColors.Accent,
                        ),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text("Sound effect", style = MaterialTheme.typography.labelMedium, color = RustifyColors.TextSecondary)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(EqConstants.EFFECTS, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = audio.eqEffect == key,
                            onClick = {
                                vm.updateEqualizer(
                                    enabled = if (key != "none") true else audio.eqEnabled,
                                    effect = key,
                                    persist = true,
                                )
                            },
                            label = { Text(label) },
                            colors = chipColors(),
                        )
                    }
                }
            }
        }

        item {
            SettingsCard {
                Text("App icon", style = MaterialTheme.typography.titleMedium, color = RustifyColors.TextPrimary)
                Text(
                    "Same icon set as Windows and macOS.",
                    style = MaterialTheme.typography.labelMedium,
                    color = RustifyColors.TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(RustifyAppIcon.entries, key = { it.id }) { icon ->
                        val selected = activeIcon == icon
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    activeIcon = icon
                                    AppIconManager.setIcon(context, icon)
                                    vm.showToast("App icon switched to ${icon.label}")
                                }
                                .padding(4.dp),
                        ) {
                            Image(
                                painter = painterResource(icon.previewRes),
                                contentDescription = icon.label,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) RustifyColors.Accent else RustifyColors.GlassBorder,
                                        shape = RoundedCornerShape(14.dp),
                                    ),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                icon.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) RustifyColors.Accent else RustifyColors.TextSecondary,
                            )
                        }
                    }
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
        CoverArt(url = track.artUrl, round = false, sizeHintDp = 52, modifier = Modifier.size(48.dp))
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
fun CoverArt(
    url: String?,
    round: Boolean,
    modifier: Modifier = Modifier,
    sizeHintDp: Int = 160,
) {
    val shape = if (round) CircleShape else RoundedCornerShape(6.dp)
    val context = LocalContext.current
    val decodePx = with(LocalDensity.current) { sizeHintDp.dp.roundToPx().coerceIn(64, 720) }
    val request = remember(url, decodePx) {
        url?.let {
            ImageRequest.Builder(context)
                .data(it)
                .size(decodePx)
                .precision(Precision.INEXACT)
                .build()
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(RustifyColors.SurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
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
