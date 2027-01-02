package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.abrammaged.rustify.ActiveSheet
import io.github.abrammaged.rustify.ArtistPage
import io.github.abrammaged.rustify.DetailContent
import io.github.abrammaged.rustify.Episode
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.Track
import io.github.abrammaged.rustify.UiState

@Composable
fun DetailScreen(
    ui: UiState,
    activeTrackUri: String?,
    formatLabel: String,
    sampleRate: Int,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onScanLocal: () -> Unit = vm::scanLocalFiles,
) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val content = ui.detailContent ?: return
    val topRoute = ui.detailStack.lastOrNull()

    val fullBleed = content is DetailContent.Artist || content is DetailContent.Album || content is DetailContent.Playlist

    if (fullBleed) {
        when (content) {
            is DetailContent.Playlist -> {
                val p = content.page
                TrackCollectionDetail(
                    uri = p.uri,
                    kind = "playlist",
                    title = p.title,
                    creator = p.owner,
                    subtitle = "${p.tracks.size} songs",
                    artUrl = p.artUrl,
                    color = p.color,
                    tracks = p.tracks,
                    activeUri = activeTrackUri,
                    isPlaying = player.isPlaying,
                    isAlbum = false,
                    ui = ui,
                    vm = vm,
                    bottomPadding = bottomPadding,
                )
            }
            is DetailContent.Album -> {
                val a = content.page
                TrackCollectionDetail(
                    uri = a.uri,
                    kind = "album",
                    title = a.title,
                    creator = a.artists,
                    subtitle = listOfNotNull(
                        a.albumType.ifBlank { "Album" }.replaceFirstChar(Char::uppercase),
                        a.year.takeIf(String::isNotBlank),
                    ).joinToString(" · "),
                    artUrl = a.artUrl,
                    color = a.color,
                    tracks = a.tracks,
                    activeUri = activeTrackUri,
                    isPlaying = player.isPlaying,
                    isAlbum = true,
                    ui = ui,
                    vm = vm,
                    bottomPadding = bottomPadding,
                )
            }
            is DetailContent.Artist -> {
                ArtistDetailPage(
                    artist = content.page,
                    activeTrackUri = activeTrackUri,
                    isPlaying = player.isPlaying,
                    shuffle = player.shuffle,
                    ui = ui,
                    vm = vm,
                    bottomPadding = bottomPadding,
                )
            }
            else -> Unit
        }
        return
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { vm.popDetail() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = theme.textPrimary)
            }
            Text(
                text = topRoute?.headerTitle.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = theme.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        when (content) {
            DetailContent.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = theme.accent)
            }
            is DetailContent.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(content.message, color = theme.danger)
            }
            is DetailContent.Themes -> ThemesAndAppearanceScreen(
                initialTab = content.initialTab,
                vm = vm,
                bottomPadding = bottomPadding,
            )
            DetailContent.Settings -> SettingsScreen(
                ui = ui,
                formatLabel = formatLabel,
                sampleRate = sampleRate,
                vm = vm,
                bottomPadding = bottomPadding,
                onScanLocal = onScanLocal,
            )
            DetailContent.LocalFiles -> LocalFilesDetailScreen(
                ui = ui,
                activeTrackUri = activeTrackUri,
                isPlaying = player.isPlaying,
                vm = vm,
                bottomPadding = bottomPadding,
                onScanLocal = onScanLocal,
            )
            is DetailContent.Show -> {
                val show = content.page
                val headerTint = show.color?.let { lerp(Color(it or 0xFF000000.toInt()), theme.bgTop, 0.55f) } ?: theme.surface
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(headerTint, Color.Transparent)))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                CoverArt(url = show.artUrl, round = false, sizeHintDp = 120, modifier = Modifier.size(104.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(show.name, style = MaterialTheme.typography.titleLarge, color = theme.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(show.publisher, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
                                }
                            }
                            if (show.description.isNotBlank()) {
                                Text(show.description, style = MaterialTheme.typography.bodyMedium, color = theme.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val saved = ui.savedCollections[show.uri] == true
                                SpotifyPill(
                                    label = if (saved) "Following" else "Follow",
                                    selected = saved,
                                    onClick = { vm.toggleSaveCollection(show.uri) },
                                )
                                SpotifyPill(
                                    label = "${formatSpeedLabel(ui.playbackExtras.podcastPace)}× speed",
                                    selected = false,
                                    icon = Icons.Rounded.Speed,
                                    onClick = { vm.openSheet(ActiveSheet.TransposeTempo) },
                                )
                            }
                        }
                    }
                    item { SectionHeader("All Episodes (${show.episodes.size})") }
                    itemsIndexed(show.episodes, key = { idx, ep -> "${ep.uri}_$idx" }) { _, ep ->
                        EpisodeRow(ep = ep, active = activeTrackUri == ep.uri, onPlay = { vm.playTrack(ep.track) })
                    }
                }
            }
            is DetailContent.Genre -> {
                val g = content.page
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (g.tiles.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                g.tiles.chunked(2).forEach { pair ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { t ->
                                            BrowseCategoryTile(card = t, onClick = { vm.openBrowseCard(t) }, modifier = Modifier.weight(1f))
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                    itemsIndexed(g.sections, key = { idx, s -> "${idx}_${s.title}" }) { _, sec ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (sec.title.isNotBlank()) SectionHeader(sec.title)
                            CardRow(sec.cards, vm::openCard)
                        }
                    }
                }
            }
            is DetailContent.Recents -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
                ) {
                    if (content.items.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No recently played items yet.", color = theme.textSecondary)
                            }
                        }
                    } else {
                        itemsIndexed(content.items, key = { idx, item -> "${idx}_${item.uri}" }) { _, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.openRecentItem(item) }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CoverArt(url = item.artUrl, round = item.kind == "artist", sizeHintDp = 56, modifier = Modifier.size(54.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.subtitle.ifBlank { item.kind }, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            is DetailContent.WhatsNew -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 20.dp),
                ) {
                    if (content.items.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("You're all caught up on new releases.", color = theme.textSecondary)
                            }
                        }
                    } else {
                        itemsIndexed(content.items, key = { idx, item -> "${idx}_${item.card.uri}" }) { _, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.openCard(item.card) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CoverArt(url = item.card.artUrl, round = false, sizeHintDp = 64, modifier = Modifier.size(62.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    if (item.date.isNotBlank()) {
                                        Text(item.date, fontSize = 11.sp, color = theme.textSecondary)
                                    }
                                    Text(item.card.title, style = MaterialTheme.typography.titleMedium, color = theme.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.card.subtitle, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun ArtistDetailPage(
    artist: ArtistPage,
    activeTrackUri: String?,
    isPlaying: Boolean,
    shuffle: Boolean,
    ui: UiState,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
    val theme = LocalRustifyTheme.current
    val heroImg = artist.headerUrl ?: artist.artUrl

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(310.dp)) {
                    if (!heroImg.isNullOrBlank()) {
                        AsyncImage(
                            model = heroImg,
                            contentDescription = artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(theme.surfaceHigh))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x55000000), Color.Transparent, Color(0x99000000), theme.bgTop),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            artist.name,
                            fontSize = 36.sp,
                            lineHeight = 40.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (artist.verified) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFF4CB3FF), modifier = Modifier.size(18.dp))
                                Text("Verified by Spotify", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (artist.monthlyListeners > 0) {
                        Text(
                            "${formatCount(artist.monthlyListeners)} monthly listeners",
                            fontSize = 13.5.sp,
                            color = theme.textSecondary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val following = ui.savedCollections[artist.uri] == true
                            OutlinedButton(
                                onClick = { vm.toggleSaveCollection(artist.uri) },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, theme.textSecondary),
                            ) {
                                Text(if (following) "Following" else "Follow", fontWeight = FontWeight.Bold, color = theme.textPrimary)
                            }
                            SpotifyPill(
                                label = "Radio",
                                selected = false,
                                icon = Icons.Rounded.Radio,
                                onClick = { vm.openRadio(artist.uri, artist.name) },
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = vm::toggleShuffle)
                                    .padding(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = if (shuffle) theme.accent else theme.textSecondary,
                                    modifier = Modifier.size(25.dp),
                                )
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(4.dp).clip(CircleShape).background(if (shuffle) theme.accent else Color.Transparent))
                            }
                            if (artist.topTracks.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .pressScale(0.92f)
                                        .clip(CircleShape)
                                        .background(theme.playBg)
                                        .clickable { vm.playContext(artist.name, artist.uri, 0) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = theme.playColor, modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (artist.topTracks.isNotEmpty()) {
                item { SectionHeader("Popular") }
                itemsIndexed(artist.topTracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                    TrackRow(
                        track = track,
                        active = activeTrackUri == track.uri,
                        isPlaying = isPlaying,
                        liked = ui.likedTracks[track.uri] == true,
                        rankNumber = idx + 1,
                        onClick = { vm.playContext(artist.name, artist.uri, idx) },
                        onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                    )
                }
            }
            if (artist.albums.isNotEmpty()) {
                item { SectionHeader("Albums") }
                item { CardRow(artist.albums, vm::openCard) }
            }
            if (artist.singles.isNotEmpty()) {
                item { SectionHeader("Singles & EPs") }
                item { CardRow(artist.singles, vm::openCard) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FloatingCircleButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = { vm.popDetail() })
            FloatingCircleButton(Icons.Rounded.Radio, "Artist Radio", onClick = { vm.openRadio(artist.uri, artist.name) })
        }
    }
}

@Composable
private fun TrackCollectionDetail(
    uri: String,
    kind: String,
    title: String,
    creator: String,
    subtitle: String,
    artUrl: String?,
    color: Int?,
    tracks: List<Track>,
    activeUri: String?,
    isPlaying: Boolean,
    isAlbum: Boolean,
    ui: UiState,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val dlProgress by vm.downloadProgress.collectAsState()
    var sortMode by remember(uri) { mutableStateOf("default") }

    val displayTracks = remember(tracks, sortMode) {
        when (sortMode) {
            "title" -> tracks.sortedBy { it.title.lowercase() }
            "artist" -> tracks.sortedBy { it.artists.lowercase() }
            else -> tracks
        }
    }
    val isDownloaded = ui.storageInfo.downloadedUris.contains(uri)
    val isDownloadingThis = dlProgress.active && dlProgress.uri == uri
    val isSaved = ui.savedCollections[uri] == true
    val coverStrength = theme.appearance.coverColorStrength
    val headerTint = remember(color, theme, coverStrength) {
        val raw = color?.let { Color(it or 0xFF000000.toInt()) }
        if (raw != null && coverStrength > 0.01f) {
            lerp(theme.bgTop, lerp(raw, Color(0xFF101010), 0.28f), coverStrength)
        } else {
            theme.surface
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(headerTint, lerp(headerTint, theme.bgTop, 0.55f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(start = 18.dp, end = 18.dp, top = 28.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CoverArt(
                            url = artUrl,
                            round = false,
                            sizeHintDp = 340,
                            radiusOverride = if (theme.isSpotify) 6.dp else theme.coverRadius,
                            modifier = Modifier
                                .size(224.dp)
                                .shadow(18.dp, RoundedCornerShape(if (theme.isSpotify) 6.dp else theme.coverRadius)),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = theme.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (creator.isNotBlank()) {
                        Text(creator, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = theme.textPrimary)
                    }
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, fontSize = 12.5.sp, color = theme.textSecondary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (uri != "spotify:collection:tracks") {
                                IconButton(onClick = { vm.toggleSaveCollection(uri) }) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                        contentDescription = if (isSaved) "Saved" else "Save",
                                        tint = if (isSaved) theme.accent else theme.textSecondary,
                                        modifier = Modifier.size(27.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (isDownloaded) vm.removeDownload(uri, title)
                                        else if (!isDownloadingThis) vm.downloadContext(uri, title, kind)
                                    },
                                ) {
                                    if (isDownloadingThis) {
                                        CircularProgressIndicator(color = theme.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                    } else {
                                        Icon(
                                            imageVector = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                                            contentDescription = if (isDownloaded) "Remove offline download" else "Download for offline",
                                            tint = if (isDownloaded) theme.accent else theme.textSecondary,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = vm::toggleShuffle)
                                    .padding(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = if (player.shuffle) theme.accent else theme.textSecondary,
                                    modifier = Modifier.size(25.dp),
                                )
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(4.dp).clip(CircleShape).background(if (player.shuffle) theme.accent else Color.Transparent))
                            }
                            if (tracks.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .pressScale(0.92f)
                                        .clip(CircleShape)
                                        .background(theme.playBg)
                                        .clickable {
                                            if (sortMode == "default") vm.playContext(title, uri, 0)
                                            else vm.playContext(title, uri, 0, displayTracks)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = theme.playColor, modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                    }

                    if (isDownloadingThis && dlProgress.total > 0) {
                        LinearProgressIndicator(
                            progress = { dlProgress.done.toFloat() / dlProgress.total.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = theme.accent,
                            trackColor = theme.buttonBg,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpotifyPill(
                            label = if (ui.playbackExtras.mixEnabled) "Mix · ${ui.playbackExtras.mixPreset}" else "Mix",
                            selected = ui.playbackExtras.mixEnabled,
                            icon = Icons.Rounded.Tune,
                            onClick = { vm.openSheet(ActiveSheet.Mix) },
                        )
                        if (uri != "spotify:collection:tracks") {
                            SpotifyPill(
                                label = "Radio",
                                selected = false,
                                icon = Icons.Rounded.Radio,
                                onClick = { vm.openRadio(uri, title) },
                            )
                        }
                        SpotifyPill(
                            label = when (sortMode) {
                                "title" -> "Sort: Title"
                                "artist" -> "Sort: Artist"
                                else -> "Sort"
                            },
                            selected = sortMode != "default",
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            onClick = {
                                sortMode = when (sortMode) {
                                    "default" -> "title"
                                    "title" -> "artist"
                                    else -> "default"
                                }
                            },
                        )
                    }
                }
            }

            itemsIndexed(displayTracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                TrackRow(
                    track = track,
                    active = activeUri == track.uri,
                    isPlaying = isPlaying,
                    liked = ui.likedTracks[track.uri] == true,
                    showCover = !isAlbum,
                    onClick = {
                        if (sortMode == "default") vm.playContext(title, uri, idx)
                        else vm.playContext(title, uri, idx, displayTracks)
                    },
                    onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FloatingCircleButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = { vm.popDetail() })
        }
    }
}

@Composable
private fun FloatingCircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .pressScale(0.90f)
            .clip(CircleShape)
            .background(Color(0x66000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun EpisodeRow(
    ep: Episode,
    active: Boolean,
    onPlay: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CoverArt(url = ep.artUrl, round = false, sizeHintDp = 56, modifier = Modifier.size(52.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ep.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (active) theme.accent else theme.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(ep.releaseDate.takeIf(String::isNotBlank), formatDuration(ep.durationMs)).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(theme.textPrimary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play episode", tint = theme.bgTop, modifier = Modifier.size(20.dp))
            }
        }
        if (ep.playedMs > 0 && ep.durationMs > 0) {
            LinearProgressIndicator(
                progress = { (ep.playedMs.toFloat() / ep.durationMs.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                color = theme.accent,
                trackColor = theme.buttonBg,
            )
        }
        HorizontalDivider(color = theme.surfaceBorder)
    }
}

/**
 * Dedicated Local Files browser matching desktop Rustify & Android Spotify:
 * auto-scans device audio via MediaStore when empty, offers live search filter,
 * Play / Shuffle controls, and plays every local song through `rustify_player::Player`.
 */
@Composable
private fun LocalFilesDetailScreen(
    ui: UiState,
    activeTrackUri: String?,
    isPlaying: Boolean,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onScanLocal: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    var filter by remember { mutableStateOf("") }
    val shown = remember(ui.localTracks, filter) {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) ui.localTracks
        else ui.localTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artists.lowercase().contains(q) ||
                (it.albumName?.lowercase()?.contains(q) == true)
        }
    }

    LaunchedEffect(Unit) {
        if (ui.localTracks.isEmpty() && !ui.localScanning) {
            onScanLocal()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF144225), Color.Transparent)))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A4D2A)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color(0xFF1ED760), modifier = Modifier.size(36.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Local Files", style = MaterialTheme.typography.headlineMedium, color = theme.textPrimary)
                        Text(
                            if (ui.localScanning) "Scanning audio on this phone…"
                            else "${ui.localTracks.size} song${if (ui.localTracks.size == 1) "" else "s"} on this device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.textSecondary,
                        )
                    }
                }

                // Search local songs
                Surface(
                    color = theme.surface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (filter.isEmpty()) {
                                Text("Find in Local Files", color = theme.textSecondary, fontSize = 14.sp)
                            }
                            BasicTextField(
                                value = filter,
                                onValueChange = { filter = it },
                                singleLine = true,
                                cursorBrush = SolidColor(theme.accent),
                                textStyle = TextStyle(color = theme.textPrimary, fontSize = 14.sp, fontFamily = RustifySansFamily),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (filter.isNotEmpty()) {
                            IconButton(onClick = { filter = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = theme.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SpotifyPill(
                        label = if (ui.localScanning) "Scanning…" else "Scan phone",
                        selected = false,
                        icon = Icons.Rounded.FolderOpen,
                        onClick = { if (!ui.localScanning) onScanLocal() },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (shown.isNotEmpty()) {
                            IconButton(onClick = {
                                if (!vm.playback.value.shuffle) vm.toggleShuffle()
                                vm.playContext("Local Files", "rustify:local", 0, shown)
                            }) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle local files", tint = theme.textPrimary)
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .pressScale(0.92f)
                                    .clip(CircleShape)
                                    .background(theme.playBg)
                                    .clickable { vm.playContext("Local Files", "rustify:local", 0, shown) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play local files", tint = theme.playColor, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                }
            }
        }

        if (ui.localScanning && ui.localTracks.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            }
        } else if (shown.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (ui.localTracks.isEmpty())
                            "No audio files found yet. Grant audio permission and tap \"Scan phone\" to index MP3, FLAC, OGG, WAV, M4A, and AAC files on this device."
                        else "No local songs match \"$filter\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.textSecondary,
                    )
                }
            }
        } else {
            itemsIndexed(shown, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                TrackRow(
                    track = track,
                    active = activeTrackUri == track.uri,
                    isPlaying = isPlaying,
                    liked = false,
                    onClick = { vm.playContext("Local Files", "rustify:local", idx, shown) },
                    onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                )
            }
        }
    }
}
