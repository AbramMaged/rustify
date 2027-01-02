package io.github.abrammaged.rustify.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import io.github.abrammaged.rustify.DetailRoute
import io.github.abrammaged.rustify.RecentItem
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
                        modifier = Modifier.fillMaxWidth().height(52.dp).pressScale(0.97f),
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
 * Exact Android Spotify left Profile Drawer (matching Image 3).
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
        drawerContainerColor = if (theme.isLight) theme.bgTop else Color(0xFF191919),
        drawerContentColor = theme.textPrimary,
        modifier = Modifier.width(312.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = if (theme.isLight) theme.surfaceHigh else Color(0xFF242424),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    CoverArt(url = ui.profile?.avatarUrl, round = true, sizeHintDp = 52, modifier = Modifier.size(46.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            ui.profile?.name?.ifBlank { null }
                                ?: (ui.auth as? AuthUiState.SignedIn)?.username
                                ?: "Spotify Account",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = theme.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (connect.connected) "Spotify Connect active" else "View profile",
                            fontSize = 12.5.sp,
                            color = if (connect.connected) theme.accent else theme.textSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            DrawerNavRow(
                icon = Icons.Rounded.History,
                label = "Recents",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.Recents)
                },
            )
            DrawerNavRow(
                icon = Icons.Rounded.Bolt,
                label = "What's new",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.WhatsNew)
                },
            )
            DrawerNavRow(
                icon = Icons.Rounded.FolderOpen,
                label = "Local files",
                subtitle = if (ui.localTracks.isNotEmpty()) "${ui.localTracks.size} songs on device" else "Music on this phone",
                onClick = {
                    onCloseDrawer()
                    vm.pushDetail(DetailRoute.LocalFiles)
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
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = theme.textPrimary, modifier = Modifier.size(25.dp))
        Column {
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = theme.textPrimary)
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = theme.textSecondary)
            }
        }
    }
}

@Composable
private fun AvatarButton(avatarUrl: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .pressScale(0.92f)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        CoverArt(url = avatarUrl, round = true, sizeHintDp = 44, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Exact 1:1 Android Spotify Home screen (matching Image 5):
 * Avatar + All/Music/Podcasts pills -> 2x4 compact 56 dp shortcut grid with animated PlayingEqBars -> horizontal shelves.
 */
@Composable
fun HomeScreen(
    ui: UiState,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val allSections = remember(ui.home) {
        ui.home?.sections.orEmpty().filter { it.cards.isNotEmpty() }
    }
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
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 10.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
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
                    item { SpotifyPill(label = "Music", selected = ui.homeFacet == "music", onClick = { vm.loadHome("music") }) }
                    item { SpotifyPill(label = "Podcasts", selected = ui.homeFacet == "podcasts", onClick = { vm.loadHome("podcasts") }) }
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
                                    val isActive = card.uri.isNotEmpty() &&
                                        (player.contextUri == card.uri || player.nowPlaying?.uri == card.uri)
                                    ShortcutGridTile(
                                        card = card,
                                        isActive = isActive,
                                        isPlaying = player.isPlaying,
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
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalRustifyTheme.current
    Surface(
        color = if (theme.isSpotify && !theme.isLight) Color(0xFF282828) else theme.surface,
        shape = RoundedCornerShape(if (theme.isSpotify) 4.dp else theme.cardRadius),
        border = if (theme.isGlass) BorderStroke(1.dp, theme.surfaceBorder) else null,
        modifier = modifier
            .height(56.dp)
            .pressScale(0.96f)
            .clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (card.uri == "spotify:collection:tracks") {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Brush.linearGradient(listOf(Color(0xFF4C3AE3), Color(0xFF9BEAD9)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
            } else {
                CoverArt(
                    url = card.artUrl,
                    round = false,
                    sizeHintDp = 64,
                    radiusOverride = 0.dp,
                    modifier = Modifier.size(56.dp),
                )
            }
            Text(
                text = card.title,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = theme.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp, end = if (isActive) 4.dp else 8.dp),
            )
            if (isActive) {
                PlayingEqBars(
                    playing = isPlaying,
                    color = theme.accent,
                    modifier = Modifier.padding(end = 8.dp).size(width = 14.dp, height = 13.dp),
                )
            }
        }
    }
}

/**
 * Exact 1:1 Android Spotify Search screen:
 * - Idle: Avatar + "Search" + white "What do you want to listen to?" pill + "Start browsing" genre grid
 * - Active (when tapped): ← + dark rounded pill + "Recents" list (with 48 dp art, verified artist badges,
 *   + / green check, × remove) when empty, or clean vertical Spotify live results when typing.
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
    val player by vm.playback.collectAsState()
    var searchActive by remember { mutableStateOf(ui.searchQuery.isNotEmpty()) }
    var searchTab by remember { mutableStateOf("top") }
    val focusRequester = remember { FocusRequester() }

    BackHandler(enabled = searchActive && !ui.playerExpanded && ui.detailStack.isEmpty()) {
        searchActive = false
        vm.onSearchQueryChange("")
    }

    LaunchedEffect(searchActive) {
        if (searchActive && ui.searchQuery.isEmpty()) {
            vm.loadRecentSearches()
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        if (!searchActive) {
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

            val barBg = if (theme.isLight) Color(0xFFE9E9EE) else Color.White
            Surface(
                color = barBg,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(48.dp)
                    .clickable { searchActive = true },
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = Color(0xFF282828), modifier = Modifier.size(22.dp))
                    Text(
                        "What do you want to listen to?",
                        color = Color(0xFF535353),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = bottomPadding.calculateBottomPadding() + 20.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text("Start browsing", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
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
            // Active Spotify Search header (exact Screenshot #1): ← + dark rounded pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = {
                    searchActive = false
                    vm.onSearchQueryChange("")
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = theme.textPrimary)
                }
                Surface(
                    color = if (theme.isLight) theme.surfaceHigh else Color(0xFF282828),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .padding(end = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (ui.searchQuery.isEmpty()) {
                                Text(
                                    "What do you want to listen to?",
                                    color = theme.textSecondary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                            BasicTextField(
                                value = ui.searchQuery,
                                onValueChange = vm::onSearchQueryChange,
                                singleLine = true,
                                cursorBrush = SolidColor(theme.accent),
                                textStyle = TextStyle(
                                    color = theme.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = RustifySansFamily,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                            )
                        }
                        if (ui.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.onSearchQueryChange("") }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = theme.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (ui.searchQuery.isBlank()) {
                // Exact Screenshot #1 "Recents" vertical list
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                ) {
                    item {
                        Text(
                            "Recents",
                            style = MaterialTheme.typography.titleLarge,
                            color = theme.textPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                    if (ui.recentSearchesLoading && ui.recentSearches.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = theme.accent)
                            }
                        }
                    } else if (ui.recentSearches.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("Play what you love", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
                                Text(
                                    "Search for artists, songs, podcasts, and more.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = theme.textSecondary,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(ui.recentSearches, key = { idx, it -> "${it.uri}_$idx" }) { _, item ->
                            val isArtist = item.kind == "artist" || item.uri.startsWith("spotify:artist:")
                            val isTrack = item.kind == "track" || item.uri.startsWith("spotify:track:")
                            val isPlaylist = item.kind == "playlist" || item.uri.startsWith("spotify:playlist:")
                            val saved = if (isTrack) ui.likedTracks[item.uri] == true else ui.savedCollections[item.uri] == true
                            val subtitleText = when {
                                isTrack -> if (item.subtitle.isNotBlank()) "Song • ${item.subtitle}" else "Song"
                                isArtist -> "Artist"
                                isPlaylist -> "Playlist"
                                item.kind == "album" -> if (item.subtitle.isNotBlank()) "Album • ${item.subtitle}" else "Album"
                                else -> item.subtitle.ifBlank { item.kind.replaceFirstChar(Char::uppercase) }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.openRecentSearchItem(item) }
                                    .padding(start = 16.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CoverArt(
                                    url = item.artUrl,
                                    round = isArtist,
                                    sizeHintDp = 52,
                                    radiusOverride = if (isArtist) 24.dp else 4.dp,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            item.title,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (activeTrackUri == item.uri) theme.accent else theme.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isArtist) {
                                            Icon(
                                                Icons.Rounded.Verified,
                                                contentDescription = null,
                                                tint = Color(0xFF9BF0B0),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        subtitleText,
                                        fontSize = 13.sp,
                                        color = theme.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isTrack || isPlaylist) {
                                    IconButton(
                                        onClick = {
                                            if (isTrack) {
                                                vm.toggleLikeTrack(
                                                    Track(
                                                        uri = item.uri,
                                                        title = item.title,
                                                        artists = item.subtitle,
                                                        artistUri = null,
                                                        albumName = null,
                                                        albumUri = null,
                                                        durationMs = 0L,
                                                        artUrl = item.artUrl,
                                                        color = item.color,
                                                        playable = true,
                                                        explicit = false,
                                                    )
                                                )
                                            } else {
                                                vm.toggleSaveCollection(item.uri)
                                            }
                                        },
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Icon(
                                            if (saved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                            contentDescription = if (saved) "Saved" else "Save",
                                            tint = if (saved) theme.accent else theme.textSecondary,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { vm.removeRecentSearch(item.uri) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = theme.textSecondary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OutlinedButton(
                                    onClick = vm::clearRecentSearches,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, theme.surfaceBorder),
                                ) {
                                    Text("Clear recent searches", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = theme.textPrimary)
                                }
                            }
                        }
                    }
                }
            } else if (ui.searchLoading) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            } else {
                val res = ui.searchResults
                if (res != null) {
                    val filterChips = listOf(
                        "top" to "Top",
                        "songs" to "Songs",
                        "artists" to "Artists",
                        "albums" to "Albums",
                        "playlists" to "Playlists",
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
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
                        if (searchTab == "top") {
                            // Modern Android Spotify unified vertical search rows (Artist -> Top songs -> Albums -> Playlists)
                            res.artists.take(2).forEachIndexed { idx, artist ->
                                item(key = "top_art_${idx}_${artist.uri}") {
                                    SearchEntityRow(
                                        card = artist,
                                        subtitle = "Artist",
                                        verified = true,
                                        saved = false,
                                        showSave = false,
                                        onClick = {
                                            vm.saveRecentSearch(cardToRecent(artist))
                                            vm.openCard(artist)
                                        },
                                        onToggleSave = {},
                                    )
                                }
                            }
                            itemsIndexed(res.tracks.take(10), key = { idx, t -> "top_tr_${t.uri}_$idx" }) { idx, track ->
                                TrackRow(
                                    track = track,
                                    active = activeTrackUri == track.uri,
                                    isPlaying = player.isPlaying,
                                    liked = ui.likedTracks[track.uri] == true,
                                    onClick = {
                                        vm.saveRecentSearch(trackToRecent(track))
                                        vm.playContext("Search: ${res.query}", "search:${res.query.trim()}", idx)
                                    },
                                    onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                                )
                            }
                            res.albums.take(4).forEachIndexed { idx, album ->
                                item(key = "top_alb_${idx}_${album.uri}") {
                                    SearchEntityRow(
                                        card = album,
                                        subtitle = if (album.subtitle.isNotBlank()) "Album • ${album.subtitle}" else "Album",
                                        verified = false,
                                        saved = ui.savedCollections[album.uri] == true,
                                        showSave = true,
                                        onClick = {
                                            vm.saveRecentSearch(cardToRecent(album))
                                            vm.openCard(album)
                                        },
                                        onToggleSave = { vm.toggleSaveCollection(album.uri) },
                                    )
                                }
                            }
                            res.playlists.take(4).forEachIndexed { idx, pl ->
                                item(key = "top_pl_${idx}_${pl.uri}") {
                                    SearchEntityRow(
                                        card = pl,
                                        subtitle = "Playlist",
                                        verified = false,
                                        saved = ui.savedCollections[pl.uri] == true,
                                        showSave = true,
                                        onClick = {
                                            vm.saveRecentSearch(cardToRecent(pl))
                                            vm.openCard(pl)
                                        },
                                        onToggleSave = { vm.toggleSaveCollection(pl.uri) },
                                    )
                                }
                            }
                        } else if (searchTab == "songs") {
                            itemsIndexed(res.tracks, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                                TrackRow(
                                    track = track,
                                    active = activeTrackUri == track.uri,
                                    isPlaying = player.isPlaying,
                                    liked = ui.likedTracks[track.uri] == true,
                                    onClick = {
                                        vm.saveRecentSearch(trackToRecent(track))
                                        vm.playContext("Search: ${res.query}", "search:${res.query.trim()}", idx)
                                    },
                                    onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                                )
                            }
                        } else if (searchTab == "artists") {
                            itemsIndexed(res.artists, key = { idx, a -> "${a.uri}_$idx" }) { _, artist ->
                                SearchEntityRow(
                                    card = artist,
                                    subtitle = "Artist",
                                    verified = true,
                                    saved = false,
                                    showSave = false,
                                    onClick = {
                                        vm.saveRecentSearch(cardToRecent(artist))
                                        vm.openCard(artist)
                                    },
                                    onToggleSave = {},
                                )
                            }
                        } else if (searchTab == "albums") {
                            itemsIndexed(res.albums, key = { idx, a -> "${a.uri}_$idx" }) { _, album ->
                                SearchEntityRow(
                                    card = album,
                                    subtitle = if (album.subtitle.isNotBlank()) "Album • ${album.subtitle}" else "Album",
                                    verified = false,
                                    saved = ui.savedCollections[album.uri] == true,
                                    showSave = true,
                                    onClick = {
                                        vm.saveRecentSearch(cardToRecent(album))
                                        vm.openCard(album)
                                    },
                                    onToggleSave = { vm.toggleSaveCollection(album.uri) },
                                )
                            }
                        } else if (searchTab == "playlists") {
                            itemsIndexed(res.playlists, key = { idx, p -> "${p.uri}_$idx" }) { _, pl ->
                                SearchEntityRow(
                                    card = pl,
                                    subtitle = "Playlist",
                                    verified = false,
                                    saved = ui.savedCollections[pl.uri] == true,
                                    showSave = true,
                                    onClick = {
                                        vm.saveRecentSearch(cardToRecent(pl))
                                        vm.openCard(pl)
                                    },
                                    onToggleSave = { vm.toggleSaveCollection(pl.uri) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun cardToRecent(c: Card) = RecentItem(
    uri = c.uri,
    kind = c.kind,
    title = c.title,
    subtitle = c.subtitle,
    artUrl = c.artUrl,
    color = c.color,
    addedAt = "",
)

private fun trackToRecent(t: Track) = RecentItem(
    uri = t.uri,
    kind = "track",
    title = t.title,
    subtitle = t.artists,
    artUrl = t.artUrl,
    color = t.color,
    addedAt = "",
)

@Composable
private fun SearchEntityRow(
    card: Card,
    subtitle: String,
    verified: Boolean,
    saved: Boolean,
    showSave: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            url = card.artUrl,
            round = card.round || card.kind == "artist",
            sizeHintDp = 52,
            radiusOverride = if (card.round || card.kind == "artist") 24.dp else 4.dp,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    card.title,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = theme.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (verified) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFF9BF0B0), modifier = Modifier.size(16.dp))
                }
            }
            Text(
                subtitle,
                fontSize = 13.sp,
                color = theme.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showSave) {
            IconButton(onClick = onToggleSave, modifier = Modifier.size(38.dp)) {
                Icon(
                    if (saved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                    contentDescription = if (saved) "Saved" else "Save",
                    tint = if (saved) theme.accent else theme.textSecondary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
internal fun BrowseCategoryTile(
    card: BrowseCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = remember(card.color) { Color(card.color or 0xFF000000.toInt()) }
    Box(
        modifier = modifier
            .height(92.dp)
            .pressScale(0.96f)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable(onClick = onClick),
    ) {
        if (!card.artUrl.isNullOrBlank()) {
            CoverArt(
                url = card.artUrl,
                round = false,
                sizeHintDp = 80,
                radiusOverride = 5.dp,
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
 * Exact 1:1 Android Spotify Your Library screen (matching Image 1):
 * Avatar + "Your Library" + Downloads shortcut + Search + "+" Create
 * -> Pills (Playlists, Podcasts, Albums, Artists, Downloaded, Local)
 * -> Recents sort + Grid/List toggle -> 3-column Grid (with Liked Songs & green pins) or List!
 */
@Composable
fun LibraryScreen(
    ui: UiState,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
    onScanLocal: () -> Unit = vm::scanLocalFiles,
) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val appearance by vm.appearance.collectAsState()
    var searchOpen by remember { mutableStateOf(false) }

    val filters = remember {
        listOf(
            "playlist" to "Playlists",
            "show" to "Podcasts",
            "album" to "Albums",
            "artist" to "Artists",
            "downloaded" to "Downloaded",
            "local" to "Local",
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
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 10.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp,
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
                    val next = if (ui.libraryFilter == "downloaded") "all" else "downloaded"
                    vm.setLibraryFilter(next)
                }) {
                    Icon(
                        Icons.Rounded.DownloadForOffline,
                        contentDescription = "Downloaded",
                        tint = if (ui.libraryFilter == "downloaded") theme.accent else theme.textPrimary,
                    )
                }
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
                if (ui.libraryFilter != "all") {
                    item {
                        Surface(
                            color = theme.buttonBg,
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp).clip(CircleShape).clickable { vm.setLibraryFilter("all") },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear filter", tint = theme.textPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                items(filters) { (key, label) ->
                    SpotifyPill(
                        label = label,
                        selected = ui.libraryFilter == key,
                        onClick = {
                            vm.setLibraryFilter(if (ui.libraryFilter == key) "all" else key)
                        },
                    )
                }
            }
        }

        // Local audio files mode (exported Rustify files + device music)
        if (ui.libraryFilter == "local") {
            val localQuery = ui.librarySearch.trim().lowercase()
            val shownLocals = if (localQuery.isEmpty()) {
                ui.localTracks
            } else {
                ui.localTracks.filter {
                    it.title.lowercase().contains(localQuery) ||
                        it.artists.lowercase().contains(localQuery) ||
                        (it.albumName?.lowercase()?.contains(localQuery) == true)
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "${shownLocals.size} local files",
                        style = MaterialTheme.typography.titleMedium,
                        color = theme.textPrimary,
                    )
                    SpotifyPill(
                        label = if (ui.localScanning) "Scanning…" else "Scan device",
                        selected = false,
                        icon = Icons.Rounded.FolderOpen,
                        onClick = { if (!ui.localScanning) onScanLocal() },
                    )
                }
            }
            if (shownLocals.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (ui.localTracks.isEmpty())
                                "No local music files scanned yet. Tap \"Scan device\" or use Track menu (⋮) → \"Download to device\" on any song."
                            else "No local songs match \"${ui.librarySearch}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = theme.textSecondary,
                        )
                    }
                }
            } else {
                itemsIndexed(shownLocals, key = { idx, t -> "${t.uri}_$idx" }) { idx, track ->
                    TrackRow(
                        track = track,
                        active = player.nowPlaying?.uri == track.uri,
                        isPlaying = player.isPlaying,
                        liked = false,
                        onClick = { vm.playContext("Local Files", "rustify:local", idx, shownLocals) },
                        onMore = { vm.openSheet(ActiveSheet.TrackMenu(track)) },
                    )
                }
            }
            return@LazyColumn
        }

        // Sort + Grid/List toggle bar (matching Image 1)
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
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, tint = theme.textPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        when (ui.librarySort) {
                            "alpha" -> "Alphabetical"
                            "creator" -> "Creator"
                            else -> "Recents"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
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
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        val includeLiked = ui.libraryFilter == "all" || ui.libraryFilter == "playlist"

        if (ui.libraryLoading && ui.library.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.accent)
                }
            }
        } else if (filtered.isEmpty() && !includeLiked) {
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
            // Exact 3-column Spotify Grid including Liked Songs as tile #1 (Image 1)
            val likedPlaceholder = LibraryItem(
                uri = "spotify:collection:tracks",
                kind = "liked_songs",
                name = "Liked Songs",
                subtitle = "Playlist · ${ui.profile?.name ?: "You"}",
                artUrl = null,
                color = null,
                pinned = true,
                count = null,
            )
            val localPlaceholder = LibraryItem(
                uri = "rustify:local",
                kind = "local_files",
                name = "Local Files",
                subtitle = if (ui.localTracks.isNotEmpty()) "${ui.localTracks.size} songs" else "On this phone",
                artUrl = null,
                color = null,
                pinned = false,
                count = ui.localTracks.size.toLong(),
            )
            val gridItems = if (includeLiked) listOf(likedPlaceholder, localPlaceholder) + filtered else filtered
            val rows = gridItems.chunked(3)
            items(rows.size, key = { idx -> "lib_grid_$idx" }) { rIdx ->
                val chunk = rows[rIdx]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    chunk.forEach { item ->
                        val activeCollection = player.contextUri == item.uri
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .pressScale(0.96f)
                                .clickable {
                                    if (item.kind == "local_files") vm.pushDetail(DetailRoute.LocalFiles)
                                    else vm.openLibraryItem(item)
                                },
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (item.kind == "liked_songs") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Brush.linearGradient(listOf(Color(0xFF4C3AE3), Color(0xFF9BEAD9)))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                                }
                            } else if (item.kind == "local_files") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF0A4D2A)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color(0xFF1ED760), modifier = Modifier.size(38.dp))
                                }
                            } else {
                                CoverArt(
                                    url = item.artUrl,
                                    round = item.kind == "artist",
                                    sizeHintDp = 150,
                                    radiusOverride = if (theme.isSpotify) 6.dp else theme.coverRadius,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                )
                            }
                            Text(
                                item.name,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (activeCollection) theme.accent else theme.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (item.pinned) {
                                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = theme.accent, modifier = Modifier.size(12.dp))
                                }
                                Text(
                                    item.subtitle.ifBlank { item.kind.replaceFirstChar(Char::uppercase) },
                                    fontSize = 11.5.sp,
                                    color = theme.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            if (includeLiked) {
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
                                .background(Brush.linearGradient(listOf(Color(0xFF4C3AE3), Color(0xFF9BEAD9)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Liked Songs",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (player.contextUri == "spotify:collection:tracks") theme.accent else theme.textPrimary,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = theme.accent, modifier = Modifier.size(13.dp))
                                Text("Playlist · Saved tracks", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.pushDetail(DetailRoute.LocalFiles) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(if (theme.isSpotify) 4.dp else theme.coverRadius))
                                .background(Color(0xFF0A4D2A)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color(0xFF1ED760), modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Local Files",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (player.contextUri == "rustify:local") theme.accent else theme.textPrimary,
                            )
                            Text(
                                if (ui.localTracks.isNotEmpty()) "Playlist · ${ui.localTracks.size} songs on device"
                                else "Playlist · Music on this phone",
                                style = MaterialTheme.typography.labelMedium,
                                color = theme.textSecondary,
                            )
                        }
                    }
                }
            }
            itemsIndexed(filtered, key = { idx, item -> "${idx}_${item.uri}" }) { _, item ->
                val activeCollection = player.contextUri == item.uri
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
                            color = if (activeCollection) theme.accent else theme.textPrimary,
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
internal fun SectionHeader(title: String) {
    val theme = LocalRustifyTheme.current
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = theme.textPrimary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
internal fun CardRow(cards: List<Card>, onClick: (Card) -> Unit) {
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
            .pressScale(0.96f)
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
internal fun TrackRow(
    track: Track,
    active: Boolean,
    isPlaying: Boolean,
    liked: Boolean,
    showCover: Boolean = true,
    rankNumber: Int? = null,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rankNumber != null) {
            Text(
                text = rankNumber.toString(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (active) theme.accent else theme.textSecondary,
                modifier = Modifier.width(24.dp),
            )
        }
        if (showCover) {
            CoverArt(
                url = track.artUrl,
                round = false,
                sizeHintDp = 56,
                radiusOverride = if (theme.isSpotify) 4.dp else theme.coverRadius,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (active) {
                    PlayingEqBars(playing = isPlaying, color = theme.accent)
                }
                Text(
                    track.title,
                    fontSize = 15.5.sp,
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
        if (liked) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Saved",
                tint = theme.accent,
                modifier = Modifier.padding(end = 2.dp).size(19.dp),
            )
        }
        IconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = theme.textSecondary)
        }
    }
}
