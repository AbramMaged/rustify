package io.github.abrammaged.rustify.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Piano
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
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.abrammaged.rustify.ActiveSheet
import io.github.abrammaged.rustify.ArtistPage
import io.github.abrammaged.rustify.ConnectDevice
import io.github.abrammaged.rustify.ConnectState
import io.github.abrammaged.rustify.DetailRoute
import io.github.abrammaged.rustify.LyricHighlightMode
import io.github.abrammaged.rustify.LyricLine
import io.github.abrammaged.rustify.PlayerSnapshot
import io.github.abrammaged.rustify.RustifySkin
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Exact 1:1 Android Spotify floating Mini Player:
 * - Rich vivid album-tinted background with 450 ms crossfade between songs
 * - Marquee scrolling title + green Connect device subtitle when active
 * - Right side: Connect icon + green filled CheckCircle Save button (with spring pop) + Play/Pause
 * - Horizontal swipe left/right skips tracks; 2 dp white progress hairline at bottom
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayerBar(
    playbackFlow: StateFlow<PlayerSnapshot>,
    positionFlow: StateFlow<Long>,
    connectFlow: StateFlow<ConnectState>,
    likedTracks: Map<String, Boolean>,
    onExpand: () -> Unit,
    onOpenDevices: () -> Unit,
    onToggleLike: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val player by playbackFlow.collectAsState()
    val connect by connectFlow.collectAsState()
    val track = player.nowPlaying ?: return
    val coverStrength = theme.appearance.coverColorStrength
    val reduce = theme.appearance.reduceMotion

    val targetColor = remember(track.color, theme, coverStrength) {
        when (theme.skin) {
            RustifySkin.LiquidGlass -> theme.surfaceHigh
            RustifySkin.AppleMusic -> if (theme.isLight) Color(0xF5FFFFFF) else Color(0xF2262629)
            RustifySkin.Spotify -> {
                val base = Color(0xFF282828)
                val raw = track.color?.let { Color(it or 0xFF000000.toInt()) }
                if (raw != null && coverStrength > 0.01f) {
                    lerp(base, lerp(raw, Color(0xFF141414), 0.34f), coverStrength)
                } else base
            }
        }
    }
    val surfaceColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(if (reduce) 0 else 420),
        label = "miniColor",
    )

    val shape = when (theme.skin) {
        RustifySkin.AppleMusic -> RoundedCornerShape(28.dp)
        RustifySkin.LiquidGlass -> RoundedCornerShape(16.dp)
        RustifySkin.Spotify -> RoundedCornerShape(8.dp)
    }
    val primaryText = if (theme.isLight) theme.textPrimary else Color.White
    val secondaryText = if (theme.isLight) theme.textSecondary else Color(0xCCFFFFFF)
    val activeDevice = connect.devices.firstOrNull { it.isActive }
    val liked = likedTracks[track.uri] == true
    val likeScale by animateFloatAsState(
        targetValue = if (liked) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "miniLikePop",
    )

    val swipeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Surface(
        color = surfaceColor,
        shape = shape,
        border = if (theme.isGlass || theme.isApple) BorderStroke(1.dp, theme.surfaceBorder) else null,
        shadowElevation = if (theme.isApple) 8.dp else 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (theme.isApple) 12.dp else 8.dp, vertical = 4.dp)
            .pointerInput(track.uri) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            swipeOffset.snapTo((swipeOffset.value + dragAmount * 0.45f).coerceIn(-90f, 90f))
                        }
                    },
                    onDragEnd = {
                        val dx = swipeOffset.value
                        scope.launch { swipeOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                        if (dx < -45f) onNext()
                        else if (dx > 45f) onPrevious()
                    },
                    onDragCancel = {
                        scope.launch { swipeOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                    },
                )
            }
            .clickable(onClick = onExpand),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    url = track.artUrl,
                    round = false,
                    sizeHintDp = 48,
                    radiusOverride = if (theme.isApple) 10.dp else 4.dp,
                    modifier = Modifier.size(42.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .offset { IntOffset(swipeOffset.value.roundToInt(), 0) },
                ) {
                    Text(
                        track.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        maxLines = 1,
                        modifier = if (reduce) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    if (connect.connected && activeDevice != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.SpeakerGroup,
                                contentDescription = null,
                                tint = theme.accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                activeDevice.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = theme.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            track.artists,
                            fontSize = 12.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onOpenDevices, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = if (activeDevice?.kind == "smartphone") Icons.Rounded.Smartphone else Icons.Rounded.SpeakerGroup,
                        contentDescription = "Connect to a device",
                        tint = if (connect.connected) theme.accent else secondaryText,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = likeScale
                            scaleY = likeScale
                        },
                ) {
                    Icon(
                        imageVector = if (liked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                        contentDescription = if (liked) "Saved" else "Save",
                        tint = if (liked) theme.accent else secondaryText,
                        modifier = Modifier.size(23.dp),
                    )
                }
                if (player.audioLoading) {
                    CircularProgressIndicator(
                        color = primaryText,
                        strokeWidth = 2.dp,
                        modifier = Modifier.padding(horizontal = 9.dp).size(20.dp),
                    )
                } else {
                    IconButton(onClick = onTogglePause, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (player.isOn) "Pause" else "Play",
                            tint = primaryText,
                            modifier = Modifier.size(28.dp),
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

/**
 * Exact 1:1 Android Spotify Now Playing overlay:
 * - Deep full-height cover-color gradient with 450 ms animated crossfade
 * - Interactive finger-following vertical drag-to-dismiss with dynamic top corner radius
 * - Sticky compact mini-header when scrolled down into Lyrics / About the artist
 * - Sleek custom SpotifySeekBar (continuous 3 dp track, 10 dp -> 14 dp dot, zero gaps)
 * - Clean transport row (Shuffle w/ dot, Prev, 64 dp white circle, Next, Repeat w/ dot)
 * - Inline Lyrics preview card (only when lyrics exist — never shows 404!) + About the artist card
 * - Spotify-style Queue Modal Bottom Sheet over dimmed Now Playing
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullPlayerOverlay(ui: UiState, vm: RustifyViewModel) {
    val theme = LocalRustifyTheme.current
    val player by vm.playback.collectAsState()
    val connect by vm.connect.collectAsState()
    val appearance by vm.appearance.collectAsState()
    val track = player.nowPlaying ?: return
    val reduce = appearance.reduceMotion
    val scope = rememberCoroutineScope()

    var fullLyricsOpen by remember { mutableStateOf(false) }
    var queueSheetOpen by remember { mutableStateOf(false) }

    val targetTopColor = remember(track.color, theme, appearance.coverColorStrength) {
        val raw = track.color?.let { Color(it or 0xFF000000.toInt()) }
        if (raw != null && appearance.coverColorStrength > 0.01f) {
            lerp(Color(0xFF1F1F1F), lerp(raw, Color(0xFF0A0A0A), 0.22f), appearance.coverColorStrength)
        } else {
            lerp(theme.bgTop, theme.accent, 0.22f)
        }
    }
    val topColor by animateColorAsState(
        targetValue = targetTopColor,
        animationSpec = tween(if (reduce) 0 else 450),
        label = "playerTopColor",
    )
    val bottomColor = remember(topColor) { lerp(topColor, Color(0xFF090909), 0.72f) }
    val lyricsCardColor = remember(topColor) { lerp(topColor, Color(0xFF141820), 0.30f) }

    val dismissOffset = remember { Animatable(0f) }
    val dismissCorner = (dismissOffset.value / 14f).coerceIn(0f, 24f).dp
    val scrollState = rememberScrollState()
    val showStickyHeader by remember { derivedStateOf { !fullLyricsOpen && scrollState.value > 520 } }
    val liked = ui.likedTracks[track.uri] == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, dismissOffset.value.roundToInt().coerceAtLeast(0)) }
            .clip(RoundedCornerShape(topStart = dismissCorner, topEnd = dismissCorner))
            .background(
                if (fullLyricsOpen) {
                    Brush.verticalGradient(listOf(lyricsCardColor, lerp(lyricsCardColor, Color.Black, 0.34f)))
                } else {
                    Brush.verticalGradient(listOf(topColor, bottomColor, Color(0xFF0D0D0D)))
                },
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (fullLyricsOpen) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = {
                        fullLyricsOpen = false
                        vm.setLyricsVisible(false)
                    }) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close lyrics", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(track.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artists, fontSize = 12.sp, color = Color(0xB3FFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.size(48.dp))
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp)) {
                    FullLyricsView(ui = ui, positionFlow = vm.positionMs, onSeek = vm::seekMs)
                }
                CompactLyricsControls(
                    player = player,
                    positionFlow = vm.positionMs,
                    onSeek = vm::seekMs,
                    onTogglePause = vm::togglePause,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                // Top bar (drag down smoothly dismisses Now Playing)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    scope.launch {
                                        dismissOffset.snapTo((dismissOffset.value + dragAmount).coerceAtLeast(0f))
                                    }
                                },
                                onDragEnd = {
                                    if (dismissOffset.value > 140f) {
                                        vm.setPlayerExpanded(false)
                                        scope.launch { dismissOffset.snapTo(0f) }
                                    } else {
                                        scope.launch { dismissOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { dismissOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                                },
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { vm.setPlayerExpanded(false) }) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (player.contextUri.startsWith("spotify:album:")) "Playing from Album"
                            else if (player.contextUri.startsWith("spotify:artist:")) "Playing from Artist"
                            else "Playing from Playlist",
                            fontSize = 11.5.sp,
                            color = Color(0xCCFFFFFF),
                        )
                        Text(
                            text = player.contextLabel.ifBlank { track.albumName ?: "Now Playing" },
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

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Spacer(Modifier.height(6.dp))

                    // Swipeable square album artwork (dominant, 8 dp crisp corners like native Spotify)
                    val artSwipe = remember { Animatable(0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(artSwipe.value.roundToInt(), 0) }
                            .pointerInput(track.uri) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { _, d ->
                                        scope.launch { artSwipe.snapTo((artSwipe.value + d * 0.65f).coerceIn(-160f, 160f)) }
                                    },
                                    onDragEnd = {
                                        val dx = artSwipe.value
                                        scope.launch { artSwipe.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                        if (dx < -75f) vm.next()
                                        else if (dx > 75f) vm.previous()
                                    },
                                    onDragCancel = {
                                        scope.launch { artSwipe.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        CoverArt(
                            url = track.artUrl,
                            round = false,
                            sizeHintDp = 540,
                            radiusOverride = if (theme.isSpotify) 8.dp else 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .shadow(16.dp, RoundedCornerShape(if (theme.isSpotify) 8.dp else 16.dp)),
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Title + artist + Green filled CheckCircle Save button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = track.title,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                modifier = if (reduce) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                            )
                            Text(
                                text = track.artists,
                                fontSize = 15.5.sp,
                                color = Color(0xB8FFFFFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val likePop by animateFloatAsState(
                            targetValue = if (liked) 1f else 0.90f,
                            animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
                            label = "fullLikePop",
                        )
                        IconButton(
                            onClick = vm::toggleLikeCurrent,
                            modifier = Modifier.graphicsLayer {
                                scaleX = likePop
                                scaleY = likePop
                            },
                        ) {
                            Icon(
                                imageVector = if (liked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                contentDescription = if (liked) "Saved" else "Save",
                                tint = if (liked) theme.accent else Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    // Exact custom Spotify SeekBar (continuous 3 dp track, zero gaps, 10->14 dp dot)
                    SeekBarSection(
                        trackUri = track.uri,
                        durationMs = player.durationMs,
                        positionFlow = vm.positionMs,
                        abAMs = player.abAMs,
                        abBMs = player.abBMs,
                        onSeek = vm::seekMs,
                    )

                    // 5-button Spotify transport row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TransportDotButton(
                            icon = Icons.Rounded.Shuffle,
                            description = "Shuffle",
                            active = player.shuffle,
                            accent = theme.accent,
                            onClick = vm::toggleShuffle,
                        )
                        IconButton(
                            onClick = vm::previous,
                            modifier = Modifier.size(50.dp).pressScale(0.90f),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .pressScale(0.92f)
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
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = vm::next,
                            modifier = Modifier.size(50.dp).pressScale(0.90f),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        TransportDotButton(
                            icon = if (player.repeat == "track") Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            description = "Repeat",
                            active = player.repeat != "off",
                            accent = theme.accent,
                            onClick = vm::cycleRepeat,
                        )
                    }

                    // Bottom bar matching native Spotify Image 4: Green Connect device left | EQ/Scale + Queue right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val activeDev = connect.devices.firstOrNull { it.isActive }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { vm.openSheet(ActiveSheet.Devices) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                if (activeDev?.kind == "smartphone") Icons.Rounded.Smartphone else Icons.Rounded.SpeakerGroup,
                                contentDescription = "Devices",
                                tint = if (connect.connected) theme.accent else Color(0xCCFFFFFF),
                                modifier = Modifier.size(20.dp),
                            )
                            if (connect.connected && activeDev != null) {
                                Text(
                                    activeDev.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = theme.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            IconButton(onClick = { vm.openSheet(ActiveSheet.Equalizer) }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    Icons.Rounded.Equalizer,
                                    contentDescription = "Equalizer",
                                    tint = if (ui.audioSettings.eqEnabled) theme.accent else Color(0xCCFFFFFF),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(onClick = { vm.openSheet(ActiveSheet.TransposeTempo) }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    Icons.Rounded.Piano,
                                    contentDescription = "Key & Tempo",
                                    tint = if (ui.playbackExtras.transposeSong != 0 || ui.playbackExtras.transposeAll != 0) theme.accent else Color(0xCCFFFFFF),
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(onClick = { queueSheetOpen = true }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Queue",
                                    tint = Color(0xE6FFFFFF),
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                        }
                    }

                    // Subtle Rustify Audio & DSP pills right below the fold (Codec, BPM·Key, Mix, Sleep)
                    val extras = ui.playbackExtras
                    val tempo = ui.currentTempo
                    val effSemitones = if (extras.transposeSong != 0) extras.transposeSong else extras.transposeAll
                    val (_, camelot) = KeyTheory.format(tempo?.key.orEmpty(), effSemitones)
                    val bpmText = tempo?.bpm?.takeIf { it > 0f }?.let { "${(it * player.pace).roundToInt()} BPM" }
                    val keyLabel = listOfNotNull(bpmText, camelot.takeIf { it.isNotEmpty() })
                        .joinToString(" · ")
                        .ifBlank { if (track.uri.startsWith("spotify:episode:")) "${"%.1f".format(player.pace)}×" else "Scale / BPM" }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (player.formatLabel.isNotBlank()) {
                            Surface(color = Color(0x20FFFFFF), shape = CircleShape) {
                                Text(
                                    player.formatLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xE6FFFFFF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        Surface(
                            color = if (effSemitones != 0 || abs(player.pace - 1f) > 0.02f) theme.accent else Color(0x20FFFFFF),
                            shape = CircleShape,
                            modifier = Modifier.pressScale(0.95f).clip(CircleShape).clickable { vm.openSheet(ActiveSheet.TransposeTempo) },
                        ) {
                            Text(
                                keyLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (effSemitones != 0 || abs(player.pace - 1f) > 0.02f) theme.ink else Color(0xE6FFFFFF),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        Surface(
                            color = if (extras.mixEnabled) theme.accent else Color(0x20FFFFFF),
                            shape = CircleShape,
                            modifier = Modifier.pressScale(0.95f).clip(CircleShape).clickable { vm.openSheet(ActiveSheet.Mix) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = if (extras.mixEnabled) theme.ink else Color(0xE6FFFFFF),
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    "Mix",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (extras.mixEnabled) theme.ink else Color(0xE6FFFFFF),
                                )
                            }
                        }
                        Surface(
                            color = if (ui.sleepTimerEndMs != null || ui.sleepAtTrackEnd) theme.accent else Color(0x20FFFFFF),
                            shape = CircleShape,
                            modifier = Modifier.pressScale(0.95f).clip(CircleShape).clickable { vm.openSheet(ActiveSheet.SleepTimer) },
                        ) {
                            Icon(
                                Icons.Rounded.Bedtime,
                                contentDescription = "Sleep timer",
                                tint = if (ui.sleepTimerEndMs != null || ui.sleepAtTrackEnd) theme.ink else Color(0xE6FFFFFF),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp).size(13.dp),
                            )
                        }
                    }

                    player.error?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelMedium, color = theme.danger)
                    }

                    // Exact native Spotify "Lyrics preview" card — ONLY shown when lyrics exist (zero 404 errors!)
                    val hasLyrics = !ui.lyrics?.lines.isNullOrEmpty()
                    if (hasLyrics) {
                        InlineLyricsPreviewCard(
                            ui = ui,
                            positionFlow = vm.positionMs,
                            cardColor = lyricsCardColor,
                            onExpand = {
                                fullLyricsOpen = true
                                vm.setLyricsVisible(true)
                            },
                        )
                    }

                    // Exact native Spotify "About the artist" card (matching user's Mac DeMarco screenshot!)
                    ui.currentArtist?.let { artist ->
                        AboutArtistCard(
                            artist = artist,
                            following = ui.savedCollections[artist.uri] == true,
                            onToggleFollow = { vm.toggleSaveCollection(artist.uri) },
                            onOpenArtist = {
                                vm.setPlayerExpanded(false)
                                vm.pushDetail(DetailRoute.Artist(artist.uri, artist.name))
                            },
                        )
                    }

                    Spacer(Modifier.height(28.dp))
                }
            }

            // Exact native Spotify sticky mini-header when scrolled down into Lyrics / About the artist!
            AnimatedVisibility(
                visible = showStickyHeader,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(lerp(topColor, Color(0xFF141820), 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { scrollState.animateScrollTo(0) } }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(track.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artists, fontSize = 12.5.sp, color = Color(0xB8FFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = vm::toggleLikeCurrent, modifier = Modifier.size(38.dp)) {
                            Icon(
                                if (liked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                contentDescription = "Save",
                                tint = if (liked) theme.accent else Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(onClick = vm::togglePause, modifier = Modifier.size(40.dp)) {
                            Icon(
                                if (player.isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    MiniProgressHairline(positionFlow = vm.positionMs, durationMs = player.durationMs, color = Color.White)
                }
            }
        }
    }

    // Exact native Spotify Queue Modal Bottom Sheet (matching Image 2!)
    if (queueSheetOpen) {
        SpotifyQueueSheet(
            player = player,
            connect = connect,
            ui = ui,
            vm = vm,
            onDismiss = { queueSheetOpen = false },
        )
    }
}

@Composable
private fun TransportDotButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .pressScale(0.90f)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) accent else Color(0xCCFFFFFF),
            modifier = Modifier.size(25.dp),
        )
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) accent else Color.Transparent),
        )
    }
}

@Composable
private fun InlineLyricsPreviewCard(
    ui: UiState,
    positionFlow: StateFlow<Long>,
    cardColor: Color,
    onExpand: () -> Unit,
) {
    val lines = ui.lyrics?.lines.orEmpty()
    if (lines.isEmpty()) return
    val pos by positionFlow.collectAsState()
    val offsetMs = LocalRustifyTheme.current.appearance.lyricOffsetMs
    val effectivePos = (pos + offsetMs).coerceAtLeast(0L)
    val activeIdx = remember(effectivePos, lines) { lines.indexOfLast { it.startMs <= effectivePos }.coerceAtLeast(0) }
    val start = activeIdx.coerceAtMost((lines.size - 1).coerceAtLeast(0))
    val slice = lines.subList(start, (start + 5).coerceAtMost(lines.size))

    Surface(
        color = cardColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Lyrics preview", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            slice.forEachIndexed { idx, line ->
                Text(
                    text = line.words.ifBlank { "♪" },
                    fontSize = 19.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (idx == 0) Color.White else Color(0xCCFFFFFF),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Surface(
                color = Color.White,
                shape = CircleShape,
                modifier = Modifier.pressScale(0.95f).clip(CircleShape).clickable(onClick = onExpand),
            ) {
                Text(
                    "Show lyrics",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun AboutArtistCard(
    artist: ArtistPage,
    following: Boolean,
    onToggleFollow: () -> Unit,
    onOpenArtist: () -> Unit,
) {
    Surface(
        color = Color(0xFF1F1F1F),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenArtist),
    ) {
        Column {
            val photo = artist.headerUrl ?: artist.artUrl
            if (!photo.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                ) {
                    AsyncImage(
                        model = photo,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent, Color(0x88000000)))),
                    )
                    Text(
                        "About the artist",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (photo.isNullOrBlank()) {
                    Text("About the artist", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(artist.name, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (artist.verified) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFF4CB3FF), modifier = Modifier.size(18.dp))
                            }
                        }
                        if (artist.monthlyListeners > 0) {
                            Text(
                                "${formatCount(artist.monthlyListeners)} monthly listeners",
                                fontSize = 13.sp,
                                color = Color(0xAAFFFFFF),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onToggleFollow,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0x88FFFFFF)),
                    ) {
                        Text(
                            if (following) "Following" else "Follow",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
                if (artist.bio.isNotBlank()) {
                    Text(
                        artist.bio,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = Color(0xB3FFFFFF),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Exact 1:1 Android Spotify Queue bottom sheet (matching Image 2):
 * - Header: "Queue" + "Edit" pill, "Playing <context>" + green device name
 * - Active track row with animated 3-bar PlayingEqBars + 36 dp white circular Pause/Play button
 * - Upcoming tracks with ≡ drag/edit handles
 * - Pinned bottom bar with 3 rounded dark action cards: Shuffle, Repeat, Timer!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpotifyQueueSheet(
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

            // Active Now Playing row with animated 3-bar eq + 36 dp white Play/Pause circle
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

            // Upcoming tracks list
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(300.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(player.upcoming, key = { idx, item -> "${item.track.uri}_$idx" }) { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.playUpcoming(idx) }
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(url = item.track.artUrl, round = false, sizeHintDp = 52, radiusOverride = 4.dp, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.track.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.track.artists, fontSize = 13.sp, color = Color(0xAAFFFFFF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (editMode && item.source == "queue") {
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
                        } else {
                            Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = Color(0x88FFFFFF), modifier = Modifier.padding(horizontal = 6.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Exact Spotify 3 rounded action cards at bottom of Queue sheet: Shuffle, Repeat, Timer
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
        SpotifySeekBar(
            value = displayPos,
            valueRange = 0f..duration,
            onValueChange = { draggingPos = it },
            onValueChangeFinished = {
                draggingPos?.let { onSeek(it.toLong()) }
                draggingPos = null
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(formatDuration(displayPos.toLong()), fontSize = 11.5.sp, color = Color(0xB3FFFFFF))
            if (abAMs != null) {
                val loopText = if (abBMs != null) {
                    "Loop ${formatDuration(abAMs)}–${formatDuration(abBMs)}"
                } else {
                    "A ${formatDuration(abAMs)}"
                }
                Text(loopText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LocalRustifyTheme.current.accent)
            }
            Text(formatDuration(durationMs), fontSize = 11.5.sp, color = Color(0xB3FFFFFF))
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
                .pressScale(0.92f)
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
        ui.lyrics == null || ui.lyrics.lines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                ui.lyricsError?.takeUnless { it.contains("404", ignoreCase = true) }
                    ?: "No lyrics available for this song.",
                color = Color(0xCCFFFFFF),
                style = MaterialTheme.typography.bodyMedium,
            )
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
    state: Int,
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
        containerColor = Color(0xFF1E1E1E),
        contentColor = Color.White,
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
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (dev.isActive) theme.accent else Color.White,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (dev.isSelf) "${dev.name} (This phone)" else dev.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (dev.isActive) theme.accent else Color.White,
                            )
                            Text(
                                when {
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
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
