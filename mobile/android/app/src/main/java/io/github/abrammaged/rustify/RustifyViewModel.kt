package io.github.abrammaged.rustify

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab { Home, Search, Library, Settings }

sealed interface DetailRoute {
    data class Playlist(val uri: String, val title: String) : DetailRoute
    data class Album(val uri: String, val title: String) : DetailRoute
    data class Artist(val uri: String, val title: String) : DetailRoute
}

sealed interface DetailContent {
    data object Loading : DetailContent
    data class Playlist(val page: PlaylistPage) : DetailContent
    data class Album(val page: AlbumPage) : DetailContent
    data class Artist(val page: ArtistPage) : DetailContent
    data class Error(val message: String) : DetailContent
}

sealed interface AuthUiState {
    data object Checking : AuthUiState
    data class SignedOut(val message: String? = null) : AuthUiState
    data class WaitingLogin(val code: DeviceCode) : AuthUiState
    data class SignedIn(val username: String?) : AuthUiState
}

data class UiState(
    val auth: AuthUiState = AuthUiState.Checking,
    val tab: MainTab = MainTab.Home,
    val detailStack: List<DetailRoute> = emptyList(),
    val detailContent: DetailContent? = null,
    val home: HomeData? = null,
    val homeFacet: String = "",
    val homeLoading: Boolean = false,
    val homeError: String? = null,
    val searchQuery: String = "",
    val searchResults: SearchData? = null,
    val searchLoading: Boolean = false,
    val library: List<LibraryItem> = emptyList(),
    val libraryFilter: String = "all",
    val libraryLoading: Boolean = false,
    val profile: Profile? = null,
    val audioSettings: AudioSettings = AudioSettings("auto", false, List(12) { 0f }),
    val player: PlayerSnapshot = PlayerSnapshot.empty(),
    val playerExpanded: Boolean = false,
    val likedTracks: Map<String, Boolean> = emptyMap(),
    val lyricsVisible: Boolean = false,
    val lyricsTrackUri: String? = null,
    val lyrics: LyricsData? = null,
    val lyricsLoading: Boolean = false,
    val lyricsError: String? = null,
    val toast: String? = null,
)

class RustifyViewModel(app: Application) : AndroidViewModel(app) {
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var loginJob: Job? = null
    private var searchJob: Job? = null
    private var lastCheckedTrackUri: String? = null
    private var detailSeq: Long = 0

    init {
        RustifyBridge.init(app)
        observePlayback()
        restoreSession()
    }

    private fun observePlayback() {
        viewModelScope.launch {
            RustifyBridge.playbackChanged.collect {
                applySnapshot(RustifyBridge.snapshot())
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(500)
                val snap = RustifyBridge.snapshot()
                if (snap.signedIn && (snap.isPlaying || snap.audioLoading || snap.nowPlaying != _ui.value.player.nowPlaying)) {
                    applySnapshot(snap)
                }
            }
        }
    }

    private fun syncPlayerSnapshot() {
        viewModelScope.launch { applySnapshot(RustifyBridge.snapshot()) }
    }

    private fun applySnapshot(snap: PlayerSnapshot) {
        val prev = _ui.value.player
        val prevUri = prev.nowPlaying?.uri
        val prevIsOn = prev.isOn
        _ui.update { it.copy(player = snap) }
        val currUri = snap.nowPlaying?.uri
        if (currUri != prevUri || snap.isOn != prevIsOn) {
            PlaybackService.sync(getApplication(), snap)
        }
        if (currUri != null) {
            if (currUri.isNotEmpty() && currUri != lastCheckedTrackUri) {
                lastCheckedTrackUri = currUri
                checkLiked(currUri)
            }
            if (currUri != prevUri && _ui.value.lyricsVisible) {
                loadLyricsForCurrent()
            }
        }
    }

    fun restoreSession() {
        viewModelScope.launch {
            _ui.update { it.copy(auth = AuthUiState.Checking) }
            RustifyBridge.restoreSession()
                .onSuccess { status ->
                    if (status.state == "signed_in") {
                        onSignedIn(status.username)
                    } else {
                        _ui.update { it.copy(auth = AuthUiState.SignedOut(status.message)) }
                    }
                }
                .onFailure { err ->
                    _ui.update { it.copy(auth = AuthUiState.SignedOut(err.message)) }
                }
        }
    }

    fun startLogin(openUrl: (String) -> Unit) {
        loginJob?.cancel()
        loginJob = viewModelScope.launch {
            _ui.update { it.copy(auth = AuthUiState.Checking) }
            RustifyBridge.startLogin()
                .onSuccess { code ->
                    _ui.update { it.copy(auth = AuthUiState.WaitingLogin(code)) }
                    openUrl(code.verificationUriComplete)
                    pollUntilDone(code)
                }
                .onFailure { err ->
                    _ui.update { it.copy(auth = AuthUiState.SignedOut(err.message ?: "Could not start sign-in")) }
                }
        }
    }

    private suspend fun pollUntilDone(code: DeviceCode) {
        var intervalMs = (code.interval.coerceAtLeast(3)) * 1000L
        val deadline = System.currentTimeMillis() + code.expiresIn * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(intervalMs)
            val res = RustifyBridge.pollLogin(code.deviceCode)
            res.onSuccess { status ->
                when (status.state) {
                    "signed_in" -> {
                        onSignedIn(status.username)
                        return
                    }
                    "slow_down" -> intervalMs += 5000L
                    "expired", "denied" -> {
                        _ui.update { it.copy(auth = AuthUiState.SignedOut(status.message)) }
                        return
                    }
                }
            }
        }
        _ui.update { it.copy(auth = AuthUiState.SignedOut("Login timed out. Please try again.")) }
    }

    fun cancelLogin() {
        loginJob?.cancel()
        _ui.update { it.copy(auth = AuthUiState.SignedOut()) }
    }

    private fun onSignedIn(username: String?) {
        _ui.update { it.copy(auth = AuthUiState.SignedIn(username)) }
        syncPlayerSnapshot()
        loadHome()
        loadLibrary()
        loadProfileAndSettings()
    }

    fun logout() {
        loginJob?.cancel()
        viewModelScope.launch {
            RustifyBridge.logout()
            _ui.update {
                UiState(auth = AuthUiState.SignedOut())
            }
        }
    }

    private fun loadProfileAndSettings() {
        viewModelScope.launch {
            RustifyBridge.loadProfile().onSuccess { p -> _ui.update { it.copy(profile = p) } }
            RustifyBridge.loadAudioSettings().onSuccess { s -> _ui.update { it.copy(audioSettings = s) } }
        }
    }

    fun selectTab(tab: MainTab) {
        _ui.update { it.copy(tab = tab, detailStack = emptyList(), detailContent = null) }
        if (tab == MainTab.Home && _ui.value.home == null) loadHome()
        if (tab == MainTab.Library && _ui.value.library.isEmpty()) loadLibrary()
        if (tab == MainTab.Settings) loadProfileAndSettings()
    }

    fun loadHome(facet: String = _ui.value.homeFacet) {
        viewModelScope.launch {
            _ui.update { it.copy(homeFacet = facet, homeLoading = true, homeError = null) }
            RustifyBridge.loadHome(facet)
                .onSuccess { data -> _ui.update { it.copy(home = data, homeLoading = false) } }
                .onFailure { err -> _ui.update { it.copy(homeLoading = false, homeError = err.message) } }
        }
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _ui.update { it.copy(libraryLoading = true) }
            RustifyBridge.loadLibrary()
                .onSuccess { items -> _ui.update { it.copy(library = items, libraryLoading = false) } }
                .onFailure { _ui.update { it.copy(libraryLoading = false) } }
        }
    }

    fun setLibraryFilter(filter: String) {
        _ui.update { it.copy(libraryFilter = filter) }
    }

    fun onSearchQueryChange(query: String) {
        _ui.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _ui.update { it.copy(searchResults = null, searchLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(320)
            _ui.update { it.copy(searchLoading = true) }
            RustifyBridge.search(query)
                .onSuccess { data -> _ui.update { it.copy(searchResults = data, searchLoading = false) } }
                .onFailure { _ui.update { it.copy(searchLoading = false) } }
        }
    }

    fun openCard(card: Card) {
        when {
            card.track != null -> playTrack(card.track)
            card.kind == "album" || card.uri.startsWith("spotify:album:") ->
                pushDetail(DetailRoute.Album(card.uri, card.title))
            card.kind == "artist" || card.uri.startsWith("spotify:artist:") ->
                pushDetail(DetailRoute.Artist(card.uri, card.title))
            card.kind == "playlist" || card.uri.startsWith("spotify:playlist:") || card.uri.startsWith("spotify:collection") ->
                pushDetail(DetailRoute.Playlist(card.uri, card.title))
            else -> showToast("Unsupported item: ${card.kind}")
        }
    }

    fun openLibraryItem(item: LibraryItem) {
        when (item.kind) {
            "liked_songs" -> pushDetail(DetailRoute.Playlist("spotify:collection:tracks", "Liked Songs"))
            "album" -> pushDetail(DetailRoute.Album(item.uri, item.name))
            "artist" -> pushDetail(DetailRoute.Artist(item.uri, item.name))
            "playlist" -> pushDetail(DetailRoute.Playlist(item.uri, item.name))
            else -> showToast("${item.name} is not supported yet")
        }
    }

    fun openLikedSongs() {
        pushDetail(DetailRoute.Playlist("spotify:collection:tracks", "Liked Songs"))
    }

    fun pushDetail(route: DetailRoute) {
        _ui.update { it.copy(detailStack = it.detailStack + route, detailContent = DetailContent.Loading) }
        loadDetail(route)
    }

    fun popDetail(): Boolean {
        val stack = _ui.value.detailStack
        if (stack.isEmpty()) return false
        val next = stack.dropLast(1)
        _ui.update { it.copy(detailStack = next, detailContent = if (next.isEmpty()) null else DetailContent.Loading) }
        next.lastOrNull()?.let(::loadDetail)
        return true
    }

    private fun loadDetail(route: DetailRoute) {
        val seq = ++detailSeq
        viewModelScope.launch {
            val content = when (route) {
                is DetailRoute.Playlist -> {
                    val res = if (route.uri == "spotify:collection:tracks") {
                        RustifyBridge.loadLikedSongs()
                    } else {
                        RustifyBridge.loadPlaylist(route.uri)
                    }
                    res.fold(
                        onSuccess = { DetailContent.Playlist(it) },
                        onFailure = { DetailContent.Error(it.message ?: "Failed to load playlist") },
                    )
                }
                is DetailRoute.Album -> RustifyBridge.loadAlbum(route.uri).fold(
                    onSuccess = { DetailContent.Album(it) },
                    onFailure = { DetailContent.Error(it.message ?: "Failed to load album") },
                )
                is DetailRoute.Artist -> RustifyBridge.loadArtist(route.uri).fold(
                    onSuccess = { DetailContent.Artist(it) },
                    onFailure = { DetailContent.Error(it.message ?: "Failed to load artist") },
                )
            }
            if (seq == detailSeq && _ui.value.detailStack.lastOrNull() == route) {
                _ui.update { it.copy(detailContent = content) }
            }
        }
    }

    fun playContext(label: String, uri: String, start: Int = 0, tracks: List<Track> = emptyList()) {
        viewModelScope.launch {
            RustifyBridge.playContext(label, uri, start, tracks)
                .onSuccess { applySnapshot(it) }
                .onFailure { showToast(it.message ?: "Playback failed") }
        }
    }

    fun playTrack(track: Track) {
        viewModelScope.launch {
            RustifyBridge.playTrack(track)
                .onSuccess { applySnapshot(it) }
                .onFailure { showToast(it.message ?: "Playback failed") }
        }
    }

    fun togglePause() {
        viewModelScope.launch { RustifyBridge.togglePause().onSuccess(::applySnapshot) }
    }

    fun next() {
        viewModelScope.launch { RustifyBridge.next().onSuccess(::applySnapshot) }
    }

    fun previous() {
        viewModelScope.launch { RustifyBridge.previous().onSuccess(::applySnapshot) }
    }

    fun seekMs(ms: Long) {
        viewModelScope.launch { RustifyBridge.seekMs(ms).onSuccess(::applySnapshot) }
    }

    fun toggleShuffle() {
        viewModelScope.launch { RustifyBridge.toggleShuffle().onSuccess(::applySnapshot) }
    }

    fun cycleRepeat() {
        viewModelScope.launch { RustifyBridge.cycleRepeat().onSuccess(::applySnapshot) }
    }

    fun addToQueue(track: Track) {
        viewModelScope.launch {
            RustifyBridge.addToQueue(track)
                .onSuccess {
                    applySnapshot(it)
                    showToast("Added \"${track.title}\" to queue")
                }
        }
    }

    fun playUpcoming(index: Int) {
        viewModelScope.launch { RustifyBridge.playUpcoming(index).onSuccess(::applySnapshot) }
    }

    fun removeUpcoming(index: Int) {
        viewModelScope.launch { RustifyBridge.removeUpcoming(index).onSuccess(::applySnapshot) }
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _ui.update { it.copy(playerExpanded = expanded, lyricsVisible = if (expanded) it.lyricsVisible else false) }
    }

    fun setLyricsVisible(visible: Boolean) {
        _ui.update { it.copy(lyricsVisible = visible) }
        if (visible && _ui.value.lyricsTrackUri != _ui.value.player.nowPlaying?.uri) {
            loadLyricsForCurrent()
        }
    }

    private fun checkLiked(uri: String) {
        viewModelScope.launch {
            RustifyBridge.checkSaved(listOf(uri)).onSuccess { map ->
                _ui.update { it.copy(likedTracks = it.likedTracks + map) }
            }
        }
    }

    fun toggleLikeCurrent() {
        val track = _ui.value.player.nowPlaying ?: return
        val currentlyLiked = _ui.value.likedTracks[track.uri] == true
        val target = !currentlyLiked
        _ui.update { it.copy(likedTracks = it.likedTracks + (track.uri to target)) }
        viewModelScope.launch {
            RustifyBridge.setLiked(track.uri, target)
                .onSuccess { showToast(if (target) "Saved to Liked Songs" else "Removed from Liked Songs") }
                .onFailure {
                    _ui.update { s -> s.copy(likedTracks = s.likedTracks + (track.uri to currentlyLiked)) }
                    showToast("Could not update Liked Songs")
                }
        }
    }

    fun loadLyricsForCurrent() {
        val uri = _ui.value.player.nowPlaying?.uri ?: return
        viewModelScope.launch {
            _ui.update { it.copy(lyricsTrackUri = uri, lyricsLoading = true, lyricsError = null) }
            RustifyBridge.loadLyrics(uri)
                .onSuccess { data -> _ui.update { it.copy(lyrics = data, lyricsLoading = false) } }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            lyrics = null,
                            lyricsLoading = false,
                            lyricsError = err.message ?: "No lyrics available",
                        )
                    }
                }
        }
    }

    fun setAudioQuality(quality: String) {
        viewModelScope.launch {
            RustifyBridge.setAudioQuality(quality).onSuccess { q ->
                _ui.update { it.copy(audioSettings = it.audioSettings.copy(quality = q)) }
                showToast("Streaming quality set to ${q.replace('_', ' ')}")
            }
        }
    }

    fun updateEqualizer(enabled: Boolean, gains: List<Float>) {
        val normalized = if (gains.size == 12) gains else List(12) { gains.getOrElse(it) { 0f } }
        _ui.update { it.copy(audioSettings = it.audioSettings.copy(eqEnabled = enabled, eqGains = normalized)) }
        viewModelScope.launch {
            RustifyBridge.setEqualizer(enabled, normalized)
        }
    }

    fun clearToast() {
        _ui.update { it.copy(toast = null) }
    }

    private fun showToast(msg: String) {
        _ui.update { it.copy(toast = msg) }
    }

    companion object {
        fun openBrowser(activity: MainActivity, url: String) {
            runCatching {
                CustomTabsIntent.Builder().build().launchUrl(activity, Uri.parse(url))
            }.onFailure {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }
}
