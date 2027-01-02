package io.github.abrammaged.rustify

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import io.github.abrammaged.rustify.ui.AddToPlaylistSheet
import io.github.abrammaged.rustify.ui.ConnectDevicesSheet
import io.github.abrammaged.rustify.ui.CreatePlaylistSheet
import io.github.abrammaged.rustify.ui.DetailScreen
import io.github.abrammaged.rustify.ui.EqualizerSheet
import io.github.abrammaged.rustify.ui.FullPlayerOverlay
import io.github.abrammaged.rustify.ui.HomeScreen
import io.github.abrammaged.rustify.ui.LibraryScreen
import io.github.abrammaged.rustify.ui.LocalRustifyTheme
import io.github.abrammaged.rustify.ui.LoginScreen
import io.github.abrammaged.rustify.ui.MiniPlayerBar
import io.github.abrammaged.rustify.ui.MixSheet
import io.github.abrammaged.rustify.ui.ProfileDrawerContent
import io.github.abrammaged.rustify.ui.RustifyTheme
import io.github.abrammaged.rustify.ui.SearchScreen
import io.github.abrammaged.rustify.ui.SleepTimerSheet
import io.github.abrammaged.rustify.ui.SnowOverlay
import io.github.abrammaged.rustify.ui.TrackMenuSheet
import io.github.abrammaged.rustify.ui.TransposeTempoSheet
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingLocalScan: (() -> Unit)? = null
    private var activeVm: RustifyViewModel? = null

    private val notifyPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val audioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        pendingLocalScan?.invoke()
        pendingLocalScan = null
    }

    fun requestAudioScan(onReady: () -> Unit) {
        val perm = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) {
            onReady()
        } else {
            pendingLocalScan = onReady
            audioPermission.launch(perm)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val vm: RustifyViewModel = viewModel()
            activeVm = vm
            val appearance by vm.appearance.collectAsState()
            val colorThemes by vm.colorThemes.collectAsState()
            val activeColor = remember(appearance.colorThemeId, colorThemes) {
                colorThemes.firstOrNull { it.id == appearance.colorThemeId } ?: ColorThemeData.default()
            }
            RustifyTheme(appearance = appearance, colorTheme = activeColor) {
                val isLight = LocalRustifyTheme.current.isLight
                LaunchedEffect(isLight) {
                    val style = if (isLight) {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                RustifyRoot(activity = this, vm = vm)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        activeVm?.persistPlaybackSession()
    }
}

private data class NavTabSpec(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
private fun RustifyRoot(
    activity: MainActivity,
    vm: RustifyViewModel,
) {
    val theme = LocalRustifyTheme.current
    val ui by vm.ui.collectAsState()
    val appearance by vm.appearance.collectAsState()
    val activeTrackUri by remember(vm) {
        vm.playback.map { it.nowPlaying?.uri }.distinctUntilChanged()
    }.collectAsState(initial = null)
    val activeArtUrl by remember(vm) {
        vm.playback.map { it.nowPlaying?.artUrl }.distinctUntilChanged()
    }.collectAsState(initial = null)
    val formatInfo by remember(vm) {
        vm.playback.map { it.formatLabel to it.sampleRate }.distinctUntilChanged()
    }.collectAsState(initial = "" to 0)

    val snackbar = remember { SnackbarHostState() }
    val tabStateHolder = rememberSaveableStateHolder()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val tabs = remember {
        listOf(
            NavTabSpec(MainTab.Home, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavTabSpec(MainTab.Search, "Search", Icons.Rounded.Search, Icons.Outlined.Search),
            NavTabSpec(MainTab.Library, "Your Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
        )
    }

    LaunchedEffect(ui.toast) {
        val msg = ui.toast ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.clearToast()
    }

    if (ui.auth !is AuthUiState.SignedIn) {
        LoginScreen(
            auth = ui.auth,
            onStartLogin = { vm.startLogin { url -> RustifyViewModel.openBrowser(activity, url) } },
            onOpenUrl = { url -> RustifyViewModel.openBrowser(activity, url) },
            onCancel = vm::cancelLogin,
        )
        return
    }

    BackHandler(enabled = drawerState.isOpen || ui.playerExpanded || ui.detailStack.isNotEmpty()) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            ui.playerExpanded -> vm.setPlayerExpanded(false)
            else -> vm.popDetail()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !ui.playerExpanded && ui.detailStack.isEmpty(),
        drawerContent = {
            ProfileDrawerContent(
                ui = ui,
                vm = vm,
                onCloseDrawer = { scope.launch { drawerState.close() } },
            )
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(theme.bgTop, theme.bgBottom))),
        ) {
            if (theme.isGlass && !activeArtUrl.isNullOrBlank()) {
                val blurMod = if (Build.VERSION.SDK_INT >= 31 && !appearance.reduceMotion) {
                    Modifier.fillMaxSize().blur(28.dp).alpha(0.32f)
                } else {
                    Modifier.fillMaxSize().alpha(0.18f)
                }
                AsyncImage(
                    model = activeArtUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = blurMod,
                )
            }

            // Content fills edge-to-edge so scrolled lists glide smoothly BEHIND the translucent bottom fade
            val bottomClearance = PaddingValues(bottom = if (activeTrackUri != null) 144.dp else 80.dp)
            val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
            val triggerLocalScan: () -> Unit = { activity.requestAudioScan { vm.scanLocalFiles() } }
            Box(modifier = Modifier.fillMaxSize()) {
                if (ui.detailStack.isNotEmpty()) {
                    DetailScreen(
                        ui = ui,
                        activeTrackUri = activeTrackUri,
                        formatLabel = formatInfo.first,
                        sampleRate = formatInfo.second,
                        vm = vm,
                        bottomPadding = bottomClearance,
                        onScanLocal = triggerLocalScan,
                    )
                } else {
                    tabStateHolder.SaveableStateProvider(ui.tab.name) {
                        when (ui.tab) {
                            MainTab.Home -> HomeScreen(
                                ui = ui,
                                vm = vm,
                                bottomPadding = bottomClearance,
                                onOpenDrawer = openDrawer,
                            )
                            MainTab.Search -> SearchScreen(
                                ui = ui,
                                activeTrackUri = activeTrackUri,
                                vm = vm,
                                bottomPadding = bottomClearance,
                                onOpenDrawer = openDrawer,
                            )
                            MainTab.Library -> LibraryScreen(
                                ui = ui,
                                vm = vm,
                                bottomPadding = bottomClearance,
                                onOpenDrawer = openDrawer,
                                onScanLocal = triggerLocalScan,
                            )
                        }
                    }
                }
            }

            // Translucent Spotify bottom fade + Floating Mini Player + 3-tab Bottom Navigation
            val navBrush = if (theme.isLight) {
                Brush.verticalGradient(listOf(Color.Transparent, theme.bgBottom.copy(alpha = 0.92f), theme.bgBottom))
            } else {
                Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000), Color(0xF5000000)))
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(navBrush)
                    .navigationBarsPadding(),
            ) {
                MiniPlayerBar(
                    playbackFlow = vm.playback,
                    positionFlow = vm.positionMs,
                    connectFlow = vm.connect,
                    likedTracks = ui.likedTracks,
                    onExpand = { vm.setPlayerExpanded(true) },
                    onOpenDevices = { vm.openSheet(ActiveSheet.Devices) },
                    onToggleLike = vm::toggleLikeCurrent,
                    onTogglePause = vm::togglePause,
                    onNext = vm::next,
                    onPrevious = vm::previous,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { spec ->
                        val selected = ui.tab == spec.tab && ui.detailStack.isEmpty()
                        val tint = if (selected) {
                            if (theme.isApple) theme.accent else theme.textPrimary
                        } else {
                            theme.textSecondary
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { vm.selectTab(spec.tab) },
                                )
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                contentDescription = spec.label,
                                tint = tint,
                                modifier = Modifier.size(25.dp),
                            )
                            Text(
                                text = spec.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = tint,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = ui.playerExpanded,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it }),
            ) {
                FullPlayerOverlay(ui = ui, vm = vm)
            }

            SnackbarHost(
                hostState = snackbar,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = if (ui.playerExpanded) 16.dp else 72.dp),
            )

            if (appearance.snow && !appearance.reduceMotion) {
                SnowOverlay()
            }

            when (val sheet = ui.activeSheet) {
                ActiveSheet.Devices -> ConnectDevicesSheet(
                    connectFlow = vm.connect,
                    onDismiss = { vm.openSheet(null) },
                    onRefresh = vm::refreshDevices,
                    onSelectDevice = vm::transferPlayback,
                    onSetVolume = vm::setRemoteVolume,
                    onToggleEnabled = { on -> vm.setConnect(on, vm.connect.value.privateSession) },
                )
                ActiveSheet.Equalizer -> EqualizerSheet(
                    ui = ui,
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                ActiveSheet.TransposeTempo -> TransposeTempoSheet(
                    ui = ui,
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                ActiveSheet.Mix -> MixSheet(
                    ui = ui,
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                ActiveSheet.SleepTimer -> SleepTimerSheet(
                    ui = ui,
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                ActiveSheet.CreatePlaylist -> CreatePlaylistSheet(
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                is ActiveSheet.TrackMenu -> TrackMenuSheet(
                    track = sheet.track,
                    ui = ui,
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                is ActiveSheet.AddToPlaylist -> AddToPlaylistSheet(
                    track = sheet.track,
                    ui = ui,
                    vm = vm,
                    onDismiss = { vm.openSheet(null) },
                )
                null -> Unit
            }
        }
    }
}
