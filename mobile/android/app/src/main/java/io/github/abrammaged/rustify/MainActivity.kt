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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.abrammaged.rustify.ui.DetailScreen
import io.github.abrammaged.rustify.ui.FullPlayerOverlay
import io.github.abrammaged.rustify.ui.HomeScreen
import io.github.abrammaged.rustify.ui.LibraryScreen
import io.github.abrammaged.rustify.ui.LoginScreen
import io.github.abrammaged.rustify.ui.MiniPlayerBar
import io.github.abrammaged.rustify.ui.RustifyColors
import io.github.abrammaged.rustify.ui.RustifyTheme
import io.github.abrammaged.rustify.ui.SearchScreen
import io.github.abrammaged.rustify.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private val notifyPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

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
            RustifyTheme {
                RustifyRoot(activity = this)
            }
        }
    }
}

@Composable
private fun RustifyRoot(
    activity: MainActivity,
    vm: RustifyViewModel = viewModel(),
) {
    val ui by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }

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

    BackHandler(enabled = ui.playerExpanded || ui.detailStack.isNotEmpty()) {
        if (ui.playerExpanded) {
            vm.setPlayerExpanded(false)
        } else {
            vm.popDetail()
        }
    }

    Box(Modifier.fillMaxSize().background(RustifyColors.Background)) {
        Scaffold(
            containerColor = RustifyColors.Background,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .background(RustifyColors.Background)
                        .navigationBarsPadding(),
                ) {
                    MiniPlayerBar(
                        player = ui.player,
                        onExpand = { vm.setPlayerExpanded(true) },
                        onTogglePause = vm::togglePause,
                        onNext = vm::next,
                    )
                    NavigationBar(containerColor = RustifyColors.Surface) {
                        val tabs = listOf(
                            Triple(MainTab.Home, "Home", Icons.Rounded.Home),
                            Triple(MainTab.Search, "Search", Icons.Rounded.Search),
                            Triple(MainTab.Library, "Library", Icons.Rounded.LibraryMusic),
                            Triple(MainTab.Settings, "Settings", Icons.Rounded.Settings),
                        )
                        tabs.forEach { (tab, label, icon) ->
                            val selected = ui.tab == tab && ui.detailStack.isEmpty()
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RustifyColors.Accent,
                                    selectedTextColor = RustifyColors.Accent,
                                    unselectedIconColor = RustifyColors.TextSecondary,
                                    unselectedTextColor = RustifyColors.TextSecondary,
                                    indicatorColor = Color(0x1E1ED760),
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                if (ui.detailStack.isNotEmpty()) {
                    DetailScreen(ui = ui, vm = vm, bottomPadding = innerPadding)
                } else {
                    when (ui.tab) {
                        MainTab.Home -> HomeScreen(ui = ui, vm = vm, bottomPadding = innerPadding)
                        MainTab.Search -> SearchScreen(ui = ui, vm = vm, bottomPadding = innerPadding)
                        MainTab.Library -> LibraryScreen(ui = ui, vm = vm, bottomPadding = innerPadding)
                        MainTab.Settings -> SettingsScreen(ui = ui, vm = vm, bottomPadding = innerPadding)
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
    }
}
