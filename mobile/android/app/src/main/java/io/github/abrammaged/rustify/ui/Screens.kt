package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.ActiveSheet
import io.github.abrammaged.rustify.AuthUiState
import io.github.abrammaged.rustify.BrowseCard
import io.github.abrammaged.rustify.Card
import io.github.abrammaged.rustify.DetailContent
import io.github.abrammaged.rustify.DetailRoute
import io.github.abrammaged.rustify.Episode
import io.github.abrammaged.rustify.LibraryItem
import io.github.abrammaged.rustify.R
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.Track
import io.github.abrammaged.rustify.UiState

@Composable
fun LoginScreen(
    auth: AuthUiState,
    onStartLogin: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val clipboard = LocalClipboardManager.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.bgTop, theme.bgBottom)))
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
            Text("Rustify", style = MaterialTheme.typography.headlineMedium, color = theme.textPrimary)
            Text(
                "Native Spotify playback powered by Rustify's Rust engine.",
                style = MaterialTheme.typography.bodyMedium,
                color = theme.textSecondary,
            )

            Spacer(Modifier.height(8.dp))

            when (auth) {
                AuthUiState.Checking -> CircularProgressIndicator(color = theme.accent)
                is AuthUiState.SignedOut -> {
                    auth.message?.let { msg ->
                        Text(msg, color = theme.danger, style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(
                        onClick = onStartLogin,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                    ) {
                        Text("Sign in with Spotify", color = theme.ink, fontWeight = FontWeight.Bold)
                    }
                }
                is AuthUiState.WaitingLogin -> {
                    ThemeCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Enter this code in Spotify", color = theme.textSecondary)
                            Text(
                                text = auth.code.userCode,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 3.sp,
                                color = theme.textPrimary,
                                modifier = Modifier.clickable {
                                    clipboard.setText(AnnotatedString(auth.code.userCode))
                                },
                            )
                            Text(
                                "Tap code to copy · Waiting for approval…",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textSecondary,
                            )
                            Button(
                                onClick = { onOpenUrl(auth.code.verificationUriComplete) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = theme.accent),
                            ) {
                                Text("Open Spotify login page", color = theme.ink, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                            ) {
                                Text("Cancel", color = theme.textSecondary)
                            }
                        }
                    }
                }
                is AuthUiState.SignedIn -> Unit
            }
        }
    }
}

/**
 * Exact Android Spotify left Profile Drawer opened by tapping the 32 dp avatar on Home/Search/Library.
 */
@Composable
fun ProfileDrawerContent(
    ui: UiState,
    vm: RustifyViewModel,
    onCloseDrawer: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val appearance by vm.appearance.collectAsState()
    val connect by vm.connect.collectAsState()

    ModalDrawerSheet(
        drawerContainerColor = theme.bgTop,
        drawerContentColor = theme.textPrimary,
        modifier = Modifier.width(304.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                CoverArt(url = ui.profile?.avatarUrl, round = true, sizeHintDp = 52, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        ui.profile?.name?.ifBlank { null }
                            ?: (ui.auth as? AuthUiState.SignedIn)?.username
                            ?: "Spotify Account",
                        style = MaterialTheme.typography.titleMedium,
                        color = theme.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (connect.connected) "Spotify Connect active" else "View profile",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (connect.connected) theme.accent else theme.textSecondary,
                    )
                }
            }

            HorizontalDivider(color = theme.surfaceBorder)

            DrawerNavRow(
                icon = Icons.Rounded.Bolt,
                label = "What's new",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.WhatsNew)
                },
            )
            DrawerNavRow(
                icon = Icons.Rounded.History,
                label = "Recents",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.Recents)
                },
            )
            DrawerNavRow(
                icon = Icons.Rounded.Palette,
                label = "Themes & Appearance",
                subtitle = "${appearance.skin.label} · ${appearance.colorThemeId}",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.Themes(0))
                },
            )
            DrawerNavRow(
                icon = Icons.Rounded.Settings,
                label = "Settings and privacy",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.Settings)
                },
            )
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = theme.textPrimary, modifier = Modifier.size(24.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = theme.textPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
            }
        }
    }
}

@Composable
private fun AvatarButton(avatarUrl: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        CoverArt(url = avatarUrl, round = true, sizeHintDp = 40, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Exact 1:1 Android Spotify Home screen:
 * Top-left 32 dp avatar + All / Music / Podcasts pills -> 2x4 compact 56 dp shortcut grid -> horizontal 152 dp shelves.
 */
@Composable
fun HomeScreen(
    ui: UiState,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val allSections = remember(ui.home) {
        ui.home?.sections.orEmpty().filter { it.cards.isNotEmpty() }
    }
    // Pull first recent/top section (up to 8 cards) for Spotify's 2x4 quick-access shortcut grid
    val shortcutSection = remember(allSections, ui.homeFacet) {
        if (ui.homeFacet.isEmpty()) {
            allSections.firstOrNull { it.recent } ?: allSections.firstOrNull()?.takeIf { it.cards.size >= 4 }
        } else null
    }
    val shortcutCards = remember(shortcutSection) { shortcutSection?.cards?.take(8).orEmpty() }
    val shelfSections = remember(allSections, shortcutSection) {
        if (shortcutSection != null) allSections.filterNot { it === shortcutSection } else allSections
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 10.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Sticky-feel Spotify top pill header with 32 dp avatar
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item { AvatarButton(ui.profile?.avatarUrl, onClick = onOpenDrawer) }
                item {
                    SpotifyPill(
                        label = "All",
                        selected = ui.homeFacet.isEmpty(),
                        onClick = { vm.loadHome("") },
                    )
                }
                val chips = ui.home?.chips.orEmpty()
                if (chips.isNotEmpty()) {
                    items(chips, key = { it.id }) { chip ->
                        SpotifyPill(
                            label = chip.label,
                            selected = ui.homeFacet == chip.id,
                            onClick = { vm.loadHome(chip.id) },
                        )
                    }
                } else {
                    item {
                        SpotifyPill(label = "Music", selected = ui.homeFacet == "music", onClick = { vm.loadHome("music") })
                    }
                    item {
                        SpotifyPill(label = "Podcasts", selected = ui.homeFacet == "podcasts", onClick = { vm.loadHome("podcasts") })
                    }
                }
            }
        }

        if (ui.homeLoading && ui.home == null) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            }
        } else if (ui.homeError != null && ui.home == null) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(ui.homeError, color = theme.textSecondary)
                    OutlinedButton(onClick = { vm.loadHome() }, shape = CircleShape) {
                        Text("Retry", color = theme.textPrimary)
                    }
                }
            }
        } else {
            // Exact Android Spotify 2x4 compact shortcut grid (56 dp tall, 4 dp radius, flush cover)
            if (shortcutCards.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        shortcutCards.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { card ->
                                    ShortcutGridTile(
                                        card = card,
                                        onClick = { vm.openCard(card) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            itemsIndexed(shelfSections, key = { idx, s -> "${idx}_${s.uri}_${s.title}" }) { _, section ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (section.title.isNotBlank()) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = theme.textPrimary,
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
private fun ShortcutGridTile(
    card: Card,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalRustifyTheme.current
    Surface(
        color = theme.surface,
        shape = RoundedCornerShape(if (theme.isSpotify) 4.dp else theme.cardRadius),
        border = if (theme.isGlass) BorderStroke(1.dp, theme.surfaceBorder) else null,
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoverArt(
                url = card.artUrl,
                round = false,
                sizeHintDp = 64,
                radiusOverride = 0.dp,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = card.title,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = theme.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

/**
 * Exact 1:1 Android Spotify Search screen:
 * Avatar + "Search" header -> Pure white 48 dp search bar -> 2-column colorful "Start browsing" category tiles.
 */
@Composable
fun SearchScreen(
    ui: UiState,
    activeTrackUri: String?,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    var searchTab by remember { mutableStateOf("top") }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AvatarButton(ui.profile?.avatarUrl, onClick = onOpenDrawer)
            Text("Search", style = MaterialTheme.typography.headlineMedium, color = theme.textPrimary)
        }

        // Pure white Android Spotify search bar
        val barBg = if (theme.isLight) Color(0xFFE9E9EE) else Color.White
        val barFg = Color(0xFF121212)
        Surface(
            color = barBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(48.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF282828), modifier = Modifier.size(22.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (ui.searchQuery.isEmpty()) {
                        Text(
                            "What do you want to listen to?",
                            color = Color(0xFF535353),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    BasicTextField(
                        value = ui.searchQuery,
                        onValueChange = vm::onSearchQueryChange,
                        singleLine = true,
                        cursorBrush = SolidColor(barFg),
                        textStyle = TextStyle(
                            color = barFg,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = RustifySansFamily,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (ui.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { vm.onSearchQueryChange("") }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = Color(0xFF282828))
                    }
                }
            }
        }

        if (ui.searchLoading) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = theme.accent)
            }
        } else {
            val res = ui.searchResults
            if (res == null) {
                // "Start browsing" colorful 2-column category grid
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = bottomPadding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text("Browse all", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                    }
                    if (ui.browseLoading && ui.browseCards.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = theme.accent)
                            }
                        }
                    } else {
                        val rows = ui.browseCards.chunked(2)
                        items(rows.size, key = { idx -> "browse_row_$idx" }) { idx ->
                            val pair = rows[idx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { card ->
                                    BrowseCategoryTile(
                                        card = card,
                                        onClick = { vm.openBrowseCard(card) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                val filterChips = listOf(
                    "top" to "Top",
                    "songs" to "Songs",
                    "artists" to "Artists",
                    "albums" to "Albums",
                    "playlists" to "Playlists",
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filterChips) { (key, label) ->
                        SpotifyPill(label = label, selected = searchTab == key, onClick = { searchTab = key })
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                ) {
                    if ((searchTab == "top" || searchTab == "songs") && res.tracks.isNotEmpty()) {
                        item { SectionHeader("Songs") }
                        val list = if (searchTab == "songs") res.tracks else res.tracks.take(8)
                        itemsIndexed(list, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                            TrackRow(
                                track = track,
                                active = activeTrackUri == track.uri,
                                onClick = { vm.playContext("Search: ${res.query}", "search:${res.query.trim()}", idx) },
                                onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                            )
                        }
                    }
                    if ((searchTab == "top" || searchTab == "artists") && res.artists.isNotEmpty()) {
                        item { SectionHeader("Artists") }
                        item { CardRow(res.artists.take(12), vm::openCard) }
                    }
                    if ((searchTab == "top" || searchTab == "albums") && res.albums.isNotEmpty()) {
                        item { SectionHeader("Albums") }
                        item { CardRow(res.albums.take(12), vm::openCard) }
                    }
                    if ((searchTab == "top" || searchTab == "playlists") && res.playlists.isNotEmpty()) {
                        item { SectionHeader("Playlists") }
                        item { CardRow(res.playlists.take(12), vm::openCard) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseCategoryTile(
    card: BrowseCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = remember(card.color) { Color(card.color or 0xFF000000.toInt()) }
    Box(
        modifier = modifier
            .height(96.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable(onClick = onClick),
    ) {
        if (!card.artUrl.isNullOrBlank()) {
            CoverArt(
                url = card.artUrl,
                round = false,
                sizeHintDp = 80,
                radiusOverride = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(66.dp)
                    .offset(x = 12.dp, y = 8.dp)
                    .rotate(24f),
            )
        }
        Text(
            text = card.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.72f)
                .padding(12.dp),
        )
    }
}

/**
 * Exact 1:1 Android Spotify Your Library screen:
 * Avatar + "Your Library" + Search + "+" Create Playlist -> Filter pills (incl. Podcasts & Downloaded)
 * -> Sort + Grid/List toggle -> Pinned Liked Songs & items.
 */
@Composable
fun LibraryScreen(
    ui: UiState,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val appearance by vm.appearance.collectAsState()
    var searchOpen by remember { mutableStateOf(false) }

    val filters = remember {
        listOf(
            "all" to "All",
            "playlist" to "Playlists",
            "album" to "Albums",
            "artist" to "Artists",
            "show" to "Podcasts",
            "downloaded" to "Downloaded",
        )
    }
    val sourceItems = if (ui.libraryFilter == "downloaded") ui.downloadedLibrary else ui.library
    val filtered = remember(sourceItems, ui.libraryFilter, ui.librarySort, ui.librarySearch) {
        val q = ui.librarySearch.trim().lowercase()
        val list = sourceItems.filter { item ->
            item.kind != "liked_songs" &&
                (ui.libraryFilter == "all" || ui.libraryFilter == "downloaded" || item.kind == ui.libraryFilter) &&
                (q.isEmpty() || item.name.lowercase().contains(q) || item.subtitle.lowercase().contains(q))
        }
        when (ui.librarySort) {
            "alpha" -> list.sortedWith(compareByDescending<LibraryItem> { it.pinned }.thenBy { it.name.lowercase() })
            "creator" -> list.sortedWith(compareByDescending<LibraryItem> { it.pinned }.thenBy { it.subtitle.lowercase() })
            else -> list.sortedByDescending { it.pinned }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 10.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarButton(ui.profile?.avatarUrl, onClick = onOpenDrawer)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Your Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = theme.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) vm.setLibrarySearch("")
                }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Filter library", tint = theme.textPrimary)
                }
                IconButton(onClick = { vm.openSheet(ActiveSheet.CreatePlaylist) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create playlist", tint = theme.textPrimary, modifier = Modifier.size(28.dp))
                }
            }
        }

        if (searchOpen) {
            item {
                Surface(
                    color = theme.surface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .height(42.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            if (ui.librarySearch.isEmpty()) {
                                Text("Find in Your Library", color = theme.textSecondary, fontSize = 14.sp)
                            }
                            BasicTextField(
                                value = ui.librarySearch,
                                onValueChange = vm::setLibrarySearch,
                                singleLine = true,
                                cursorBrush = SolidColor(theme.accent),
                                textStyle = TextStyle(color = theme.textPrimary, fontSize = 14.sp, fontFamily = RustifySansFamily),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (ui.librarySearch.isNotEmpty()) {
                            IconButton(onClick = { vm.setLibrarySearch("") }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = theme.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filters) { (key, label) ->
                    SpotifyPill(
                        label = label,
                        selected = ui.libraryFilter == key,
                        onClick = { vm.setLibraryFilter(key) },
                    )
                }
            }
        }

        // Sort + Grid/List view bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            val next = when (ui.librarySort) {
                                "recents" -> "alpha"
                                "alpha" -> "creator"
                                else -> "recents"
                            }
                            vm.setLibrarySort(next)
                        }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Sort, contentDescription = null, tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                    Text(
                        when (ui.librarySort) {
                            "alpha" -> "Alphabetical"
                            "creator" -> "Creator"
                            else -> "Recents"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = theme.textPrimary,
                    )
                }
                IconButton(
                    onClick = { vm.updateAppearance { it.copy(libraryGrid = !it.libraryGrid) } },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        if (appearance.libraryGrid) Icons.AutoMirrored.Rounded.FormatListBulleted else Icons.Rounded.GridView,
                        contentDescription = "Toggle list or grid",
                        tint = theme.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Pinned Liked Songs (hidden when filtering strictly to Downloaded/Podcasts/Artists)
        if (ui.libraryFilter == "all" || ui.libraryFilter == "playlist") {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.openLikedSongs() }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(if (theme.isSpotify) 4.dp else theme.coverRadius))
                            .background(Brush.linearGradient(listOf(Color(0xFF4C3AE3), Color(0xFF8BE2D6)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Liked Songs", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = theme.accent, modifier = Modifier.size(13.dp))
                            Text("Playlist · Saved tracks", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
                        }
                    }
                }
            }
        }

        if (ui.libraryLoading && ui.library.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (ui.libraryFilter == "downloaded") "No offline downloads yet. Open any playlist or album and tap Download."
                        else "Nothing matches this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = theme.textSecondary,
                    )
                }
            }
        } else if (appearance.libraryGrid) {
            val rows = filtered.chunked(3)
            items(rows.size, key = { idx -> "lib_grid_$idx" }) { rIdx ->
                val chunk = rows[rIdx]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    chunk.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { vm.openLibraryItem(item) },
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CoverArt(
                                url = item.artUrl,
                                round = item.kind == "artist",
                                sizeHintDp = 140,
                                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                            )
                            Text(
                                item.name,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = theme.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            itemsIndexed(filtered, key = { idx, item -> "${idx}_${item.uri}" }) { _, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.openLibraryItem(item) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(
                        url = item.artUrl,
                        round = item.kind == "artist",
                        sizeHintDp = 64,
                        modifier = Modifier.size(58.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = theme.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (item.pinned) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = theme.accent, modifier = Modifier.size(13.dp))
                            }
                            val sub = item.subtitle.ifBlank { item.kind.replace('_', ' ').replaceFirstChar(Char::uppercase) }
                            Text(
                                sub,
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (ui.libraryFilter != "downloaded") {
                        IconButton(onClick = { vm.togglePinLibraryItem(item) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = if (item.pinned) "Unpin" else "Pin",
                                tint = if (item.pinned) theme.accent else theme.textFaint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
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
    formatLabel: String,
    sampleRate: Int,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
    val theme = LocalRustifyTheme.current
    val content = ui.detailContent ?: return
    val topRoute = ui.detailStack.lastOrNull()

    Column(Modifier.fillMaxSize()) {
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
            )
            is DetailContent.Playlist -> {
                val p = content.page
                TrackCollectionDetail(
                    uri = p.uri,
                    kind = "playlist",
                    title = p.title,
                    subtitle = listOfNotNull(p.owner.takeIf(String::isNotBlank), "${p.tracks.size} songs").joinToString(" · "),
                    artUrl = p.artUrl,
                    color = p.color,
                    tracks = p.tracks,
                    activeUri = activeTrackUri,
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
                    subtitle = listOfNotNull(a.artists.takeIf(String::isNotBlank), a.year.takeIf(String::isNotBlank)).joinToString(" · "),
                    artUrl = a.artUrl,
                    color = a.color,
                    tracks = a.tracks,
                    activeUri = activeTrackUri,
                    ui = ui,
                    vm = vm,
                    bottomPadding = bottomPadding,
                )
            }
            is DetailContent.Artist -> {
                val a = content.page
                val headerTint = a.color?.let { lerp(Color(it or 0xFF000000.toInt()), theme.bgTop, 0.52f) } ?: theme.surface
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(headerTint, Color.Transparent)))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CoverArt(url = a.artUrl, round = true, modifier = Modifier.size(164.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(a.name, style = MaterialTheme.typography.headlineMedium, color = theme.textPrimary)
                                if (a.verified) {
                                    Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = Color(0xFF3D9BFF), modifier = Modifier.size(20.dp))
                                }
                            }
                            if (a.monthlyListeners > 0) {
                                Text(
                                    "${formatCount(a.monthlyListeners)} monthly listeners",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = theme.textSecondary,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                val following = ui.savedCollections[a.uri] == true
                                OutlinedButton(
                                    onClick = { vm.toggleSaveCollection(a.uri) },
                                    shape = CircleShape,
                                ) {
                                    Text(if (following) "Following" else "Follow", color = theme.textPrimary)
                                }
                                SpotifyPill(
                                    label = "Radio",
                                    selected = false,
                                    icon = Icons.Rounded.Radio,
                                    onClick = { vm.openRadio(a.uri, a.name) },
                                )
                                if (a.topTracks.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(theme.playBg)
                                            .clickable { vm.playContext(a.name, a.uri, 0) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = theme.playColor, modifier = Modifier.size(28.dp))
                                    }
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
                                onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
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
            is DetailContent.Show -> {
                val show = content.page
                val headerTint = show.color?.let { lerp(Color(it or 0xFF000000.toInt()), theme.bgTop, 0.55f) } ?: theme.surface
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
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
                                    label = "${"%.2f".format(ui.playbackExtras.podcastPace).trimEnd('0').trimEnd('.')}× speed",
                                    selected = false,
                                    icon = Icons.Rounded.Speed,
                                    onClick = { vm.openSheet(ActiveSheet.TransposeTempo) },
                                )
                            }
                        }
                    }
                    item { SectionHeader("All Episodes (${show.episodes.size})") }
                    itemsIndexed(show.episodes, key = { idx, ep -> "${ep.uri}_$idx" }) { _, ep ->
                        EpisodeRow(
                            ep = ep,
                            active = activeTrackUri == ep.uri,
                            onPlay = { vm.playTrack(ep.track) },
                        )
                    }
                }
            }
            is DetailContent.Genre -> {
                val g = content.page
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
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
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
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
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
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
        }
    }
}

/**
 * Exact 1:1 Android Spotify Playlist / Album detail page:
 * Full cover-color gradient -> 220 dp cover -> action bar (Download, Save, Shuffle, 52 dp accent Play circle)
 * -> Pill toolbar (Mix, Radio, Sort) -> 58 dp track rows with active accent & E badge.
 */
@Composable
private fun TrackCollectionDetail(
    uri: String,
    kind: String,
    title: String,
    subtitle: String,
    artUrl: String?,
    color: Int?,
    tracks: List<Track>,
    activeUri: String?,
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
            lerp(theme.bgTop, lerp(raw, Color(0xFF121212), 0.36f), coverStrength)
        } else {
            theme.surface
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
                    .background(Brush.verticalGradient(listOf(headerTint, Color.Transparent)))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CoverArt(
                        url = artUrl,
                        round = false,
                        sizeHintDp = 320,
                        modifier = Modifier.size(220.dp),
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = theme.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = theme.textSecondary)
                }

                // Action bar: Download, Save, Radio on left; Shuffle + 52 dp Play circle on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (uri != "spotify:collection:tracks") {
                            IconButton(
                                onClick = {
                                    if (isDownloaded) vm.removeDownload(uri, title)
                                    else if (!isDownloadingThis) vm.downloadContext(uri, title, kind)
                                },
                            ) {
                                if (isDownloadingThis) {
                                    CircularProgressIndicator(
                                        color = theme.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                                        contentDescription = if (isDownloaded) "Remove download" else "Download",
                                        tint = if (isDownloaded) theme.accent else theme.textSecondary,
                                        modifier = Modifier.size(25.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { vm.toggleSaveCollection(uri) }) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                    contentDescription = if (isSaved) "Saved" else "Save",
                                    tint = if (isSaved) theme.accent else theme.textSecondary,
                                    modifier = Modifier.size(25.dp),
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconButton(onClick = vm::toggleShuffle) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (player.shuffle) theme.accent else theme.textSecondary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        if (tracks.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(theme.playBg)
                                    .clickable { vm.playContext(title, uri, 0) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = "Play",
                                    tint = theme.playColor,
                                    modifier = Modifier.size(32.dp),
                                )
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

                // Exact Spotify pill toolbar directly under actions: Mix, Radio, Sort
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
                        icon = Icons.Rounded.Sort,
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
                onClick = {
                    if (sortMode == "default") vm.playContext(title, uri, idx)
                    else vm.playContext(title, uri, idx, displayTracks)
                },
                onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
            )
        }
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
                    listOfNotNull(
                        ep.releaseDate.takeIf(String::isNotBlank),
                        formatDuration(ep.durationMs),
                    ).joinToString(" · "),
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

@Composable
private fun SectionHeader(title: String) {
    val theme = LocalRustifyTheme.current
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = theme.textPrimary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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
    val theme = LocalRustifyTheme.current
    val widthDp = if (theme.isApple) 166.dp else 150.dp
    Column(
        modifier = Modifier
            .width(widthDp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CoverArt(
            url = card.artUrl,
            round = card.round || card.kind == "artist",
            sizeHintDp = 180,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Text(
            card.title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = theme.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.subtitle.isNotBlank()) {
            Text(
                card.subtitle,
                fontSize = 12.sp,
                color = theme.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    active: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            url = track.artUrl,
            round = false,
            sizeHintDp = 56,
            radiusOverride = if (theme.isSpotify) 4.dp else theme.coverRadius,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (active) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = theme.accent, modifier = Modifier.size(15.dp))
                }
                Text(
                    track.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (active) theme.accent else theme.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (track.explicit) {
                    Surface(color = theme.textFaint.copy(alpha = 0.35f), shape = RoundedCornerShape(3.dp)) {
                        Text(
                            "E",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = theme.textPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp),
                        )
                    }
                }
                Text(
                    track.artists,
                    fontSize = 13.sp,
                    color = theme.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = theme.textSecondary)
        }
    }
}
