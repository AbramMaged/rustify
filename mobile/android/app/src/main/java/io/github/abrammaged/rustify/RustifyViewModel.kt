package io.github.abrammaged.rustify

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope

enum class MainTab { Home, Search, Library }

@Immutable
sealed interface DetailRoute {
    val headerTitle: String

    data class Playlist(val uri: String, val title: String) : DetailRoute {
        override val headerTitle: String get() = title
    }
    data class Album(val uri: String, val title: String) : DetailRoute {
        override val headerTitle: String get() = title
    }
    data class Artist(val uri: String, val title: String) : DetailRoute {
        override val headerTitle: String get() = title
    }
    data class Show(val uri: String, val title: String) : DetailRoute {
        override val headerTitle: String get() = title
    }
    data class Genre(val uri: String, val title: String) : DetailRoute {
        override val headerTitle: String get() = title
    }
    data object Recents : DetailRoute {
        override val headerTitle: String get() = "Recents"
    }
    data object WhatsNew : DetailRoute {
        override val headerTitle: String get() = "What's New"
    }
    data object LocalFiles : DetailRoute {
        override val headerTitle: String get() = "Local Files"
    }
    data class Themes(val initialTab: Int = 0) : DetailRoute {
        override val headerTitle: String get() = if (initialTab == 1) "Appearance" else "Themes"
    }
    data object Settings : DetailRoute {
        override val headerTitle: String get() = "Settings"
    }
}

@Immutable
sealed interface DetailContent {
    data object Loading : DetailContent
    data class Playlist(val page: PlaylistPage) : DetailContent
    data class Album(val page: AlbumPage) : DetailContent
    data class Artist(val page: ArtistPage) : DetailContent
    data class Show(val page: ShowPage) : DetailContent
    data class Genre(val page: GenrePage) : DetailContent
    data class Recents(val items: List<RecentItem>) : DetailContent
    data class WhatsNew(val items: List<WhatsNewItem>) : DetailContent
    data object LocalFiles : DetailContent
    data class Themes(val initialTab: Int) : DetailContent
    data object Settings : DetailContent
    data class Error(val message: String) : DetailContent
}

@Immutable
sealed interface ActiveSheet {
    data object Devices : ActiveSheet
    data object Mix : ActiveSheet
    data object TransposeTempo : ActiveSheet
    data object Equalizer : ActiveSheet
    data object SleepTimer : ActiveSheet
    data object CreatePlaylist : ActiveSheet
    data class TrackMenu(val track: Track) : ActiveSheet
    data class AddToPlaylist(val track: Track) : ActiveSheet
}

@Immutable
sealed interface AuthUiState {
    data object Checking : AuthUiState
    data class SignedOut(val message: String? = null) : AuthUiState
    data class WaitingLogin(val code: DeviceCode) : AuthUiState
    data class SignedIn(val username: String?) : AuthUiState
}

/**
 * Navigation, browse, and settings state. Fast-ticking playback position, snapshots,
 * spectrum bars, and appearance preferences live on dedicated StateFlows so scrolling
 * lists never recompose while audio plays.
 */
@Immutable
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
    val recentSearches: List<RecentItem> = emptyList(),
    val recentSearchesLoading: Boolean = false,
    val browseCards: List<BrowseCard> = emptyList(),
    val browseLoading: Boolean = false,
    val library: List<LibraryItem> = emptyList(),
    val downloadedLibrary: List<LibraryItem> = emptyList(),
    val localTracks: List<Track> = emptyList(),
    val localScanning: Boolean = false,
    val libraryFilter: String = "all",
    val librarySort: String = "recents",
    val librarySearch: String = "",
    val libraryLoading: Boolean = false,
    val profile: Profile? = null,
    val audioSettings: AudioSettings = AudioSettings(),
    val eqResponse: List<Float> = emptyList(),
    val playbackExtras: PlaybackExtras = PlaybackExtras(),
    val currentTempo: TrackTempo? = null,
    val currentArtist: ArtistPage? = null,
    val storageInfo: StorageInfo = StorageInfo(),
    val proxyConfig: ProxyConfig = ProxyConfig(),
    val playerExpanded: Boolean = false,
    val activeSheet: ActiveSheet? = null,
    val sleepTimerEndMs: Long? = null,
    val sleepAtTrackEnd: Boolean = false,
    val likedTracks: Map<String, Boolean> = emptyMap(),
    val savedCollections: Map<String, Boolean> = emptyMap(),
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

    private val _playback = MutableStateFlow(PlayerSnapshot.empty())
    val playback: StateFlow<PlayerSnapshot> = _playback.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _connect = MutableStateFlow(ConnectState())
    val connect: StateFlow<ConnectState> = _connect.asStateFlow()

    private val _appearance = MutableStateFlow(ThemePreferences.load(app))
    val appearance: StateFlow<UiAppearancePrefs> = _appearance.asStateFlow()

    private val _colorThemes = MutableStateFlow<List<ColorThemeData>>(listOf(ColorThemeData.default()))
    val colorThemes: StateFlow<List<ColorThemeData>> = _colorThemes.asStateFlow()

    private val _eqSpectrum = MutableStateFlow<List<Float>>(List(30) { 0f })
    val eqSpectrum: StateFlow<List<Float>> = _eqSpectrum.asStateFlow()

    private val _downloadProgress = MutableStateFlow(DownloadProgress())
    val downloadProgress: StateFlow<DownloadProgress> = _downloadProgress.asStateFlow()

    private var loginJob: Job? = null
    private var searchJob: Job? = null
    private var eqDragJob: Job? = null
    private var tempoJob: Job? = null
    private var lyricsJob: Job? = null
    private var remoteVolumeJob: Job? = null
    private var spectrumJob: Job? = null
    private var sleepJob: Job? = null
    private var downloadPollJob: Job? = null
    private var sessionSaveJob: Job? = null
    private var lastCheckedTrackUri: String? = null
    private var detailSeq: Long = 0
    private val detailCache = LinkedHashMap<DetailRoute, DetailContent>()
    private val processIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var posAnchorMs: Long = 0L

    @Volatile
    private var posAnchorClock: Long = 0L

    init {
        RustifyBridge.init(app)
        loadColorThemes()
        observePlayback()
        restoreSession()
    }

    private fun loadColorThemes() {
        viewModelScope.launch {
            RustifyBridge.loadThemes().onSuccess { list ->
                if (list.isNotEmpty()) _colorThemes.value = list
            }
        }
    }

    fun updateAppearance(transform: (UiAppearancePrefs) -> UiAppearancePrefs) {
        val next = transform(_appearance.value)
        _appearance.value = next
        ThemePreferences.save(getApplication(), next)
    }

    private fun observePlayback() {
        viewModelScope.launch {
            RustifyBridge.playbackChanged.collect {
                applySnapshot(RustifyBridge.snapshot())
                refreshConnectSnapshot()
            }
        }
        viewModelScope.launch {
            var resyncTicks = 0
            while (true) {
                delay(250)
                val snap = _playback.value
                if (snap.signedIn && snap.isPlaying) {
                    val elapsed = (SystemClock.elapsedRealtime() - posAnchorClock).coerceAtLeast(0L)
                    val speed = snap.pace.takeIf { it.isFinite() && it > 0f } ?: 1f
                    val est = (posAnchorMs + (elapsed * speed).toLong()).coerceIn(0L, snap.durationMs.coerceAtLeast(0L))
                    _positionMs.value = est
                    resyncTicks += 1
                    if (resyncTicks >= 16) {
                        resyncTicks = 0
                        applySnapshot(RustifyBridge.snapshot())
                    }
                } else {
                    resyncTicks = 0
                }
            }
        }
    }

    private fun syncPlayerSnapshot() {
        viewModelScope.launch { applySnapshot(RustifyBridge.snapshot()) }
    }

    private fun applySnapshot(snap: PlayerSnapshot) {
        val prev = _playback.value
        val prevUri = prev.nowPlaying?.uri
        val prevIsOn = prev.isOn

        posAnchorMs = snap.positionMs
        posAnchorClock = SystemClock.elapsedRealtime()
        _positionMs.value = snap.positionMs
        _playback.value = snap

        val currUri = snap.nowPlaying?.uri
        if (currUri != prevUri || snap.isOn != prevIsOn) {
            PlaybackService.sync(getApplication(), snap)
        }
        if (currUri == null && _ui.value.playerExpanded) {
            _ui.update { it.copy(playerExpanded = false, lyricsVisible = false) }
        }
        if (currUri != null && !snap.isRemote && (currUri != prevUri || snap.paused != prev.paused)) {
            scheduleSessionPersist()
        }
        if (currUri != null && currUri != prevUri && prevUri != null && _ui.value.sleepAtTrackEnd) {
            _ui.update { it.copy(sleepAtTrackEnd = false) }
            viewModelScope.launch {
                RustifyBridge.setPaused(true).onSuccess(::applySnapshot)
                showToast("Sleep timer paused playback")
            }
        }
        if (currUri != null) {
            if (currUri.isNotEmpty() && currUri != lastCheckedTrackUri) {
                lastCheckedTrackUri = currUri
                checkLiked(currUri)
                loadTempoForTrack(currUri)
                loadArtistForTrack(snap.nowPlaying?.artistUri)
                loadPlaybackExtras()
            }
            if (currUri != prevUri && (_ui.value.lyricsVisible || _ui.value.playerExpanded)) {
                loadLyricsForCurrent()
            }
        }
    }

    private fun loadArtistForTrack(artistUri: String?) {
        if (artistUri.isNullOrBlank()) {
            _ui.update { it.copy(currentArtist = null) }
            return
        }
        if (_ui.value.currentArtist?.uri == artistUri) return
        viewModelScope.launch {
            RustifyBridge.loadArtist(artistUri).onSuccess { page ->
                if (_playback.value.nowPlaying?.artistUri == artistUri) {
                    _ui.update { it.copy(currentArtist = page) }
                }
            }
        }
    }

    private fun loadTempoForTrack(uri: String) {
        viewModelScope.launch {
            _ui.update { it.copy(currentTempo = null) }
            RustifyBridge.loadTrackTempo(uri).onSuccess { tempo ->
                if (_playback.value.nowPlaying?.uri == uri) {
                    _ui.update { it.copy(currentTempo = tempo) }
                }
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
        loadLocalFiles()
        loadRecentSearches()
        loadProfileAndSettings()
    }

    private fun scheduleSessionPersist() {
        sessionSaveJob?.cancel()
        sessionSaveJob = processIoScope.launch {
            delay(400)
            RustifyBridge.saveSession()
        }
    }

    fun persistPlaybackSession() {
        sessionSaveJob?.cancel()
        processIoScope.launch {
            RustifyBridge.saveSession()
        }
    }

    fun logout() {
        loginJob?.cancel()
        searchJob?.cancel()
        eqDragJob?.cancel()
        tempoJob?.cancel()
        lyricsJob?.cancel()
        remoteVolumeJob?.cancel()
        sleepJob?.cancel()
        spectrumJob?.cancel()
        downloadPollJob?.cancel()
        sessionSaveJob?.cancel()
        lastCheckedTrackUri = null
        detailCache.clear()
        viewModelScope.launch {
            RustifyBridge.logout()
            val app = getApplication<Application>()
            runCatching { app.stopService(Intent(app, PlaybackService::class.java)) }
            _playback.value = PlayerSnapshot.empty()
            _positionMs.value = 0L
            _connect.value = ConnectState(enabled = false, connected = false, status = "Signed out")
            _ui.update { UiState(auth = AuthUiState.SignedOut()) }
        }
    }

    fun loadProfileAndSettings() {
        viewModelScope.launch {
            RustifyBridge.loadProfile().onSuccess { p -> _ui.update { it.copy(profile = p) } }
            RustifyBridge.loadAudioSettings().onSuccess { s -> _ui.update { it.copy(audioSettings = s) } }
            loadPlaybackExtras()
            loadStorageInfo()
            loadProxySettings()
            refreshConnectSnapshot()
        }
    }

    fun loadPlaybackExtras() {
        viewModelScope.launch {
            RustifyBridge.loadPlaybackExtras().onSuccess { e -> _ui.update { it.copy(playbackExtras = e) } }
        }
    }

    fun loadStorageInfo() {
        viewModelScope.launch {
            RustifyBridge.loadStorageInfo().onSuccess { s -> _ui.update { it.copy(storageInfo = s) } }
            RustifyBridge.loadDownloadedLibrary().onSuccess { items ->
                _ui.update { it.copy(downloadedLibrary = items) }
            }
        }
    }

    private fun loadProxySettings() {
        viewModelScope.launch {
            RustifyBridge.loadProxySettings().onSuccess { p -> _ui.update { it.copy(proxyConfig = p) } }
        }
    }

    private fun refreshConnectSnapshot() {
        viewModelScope.launch {
            RustifyBridge.loadConnectStatus().onSuccess { _connect.value = it }
        }
    }

    fun setSpectrumPollingActive(active: Boolean) {
        spectrumJob?.cancel()
        spectrumJob = null
        if (!active) return
        spectrumJob = viewModelScope.launch {
            while (true) {
                val pro = _ui.value.audioSettings.eqPro
                val barCount = if (pro) 60 else 30
                if (_playback.value.isPlaying && !_playback.value.isRemote) {
                    RustifyBridge.loadEqSpectrum(pro).onSuccess { bars ->
                        if (bars.isNotEmpty()) _eqSpectrum.value = bars
                    }
                } else if (_eqSpectrum.value.size != barCount || _eqSpectrum.value.any { it > 0.005f }) {
                    _eqSpectrum.value = List(barCount) { 0f }
                }
                delay(33)
            }
        }
    }

    fun openSheet(sheet: ActiveSheet?) {
        _ui.update { it.copy(activeSheet = sheet) }
        if (sheet != ActiveSheet.Equalizer) {
            setSpectrumPollingActive(false)
        }
        when (sheet) {
            ActiveSheet.Devices -> refreshDevices()
            ActiveSheet.Equalizer -> loadEqResponse()
            ActiveSheet.Mix, ActiveSheet.TransposeTempo -> {
                loadPlaybackExtras()
                _playback.value.nowPlaying?.uri?.let { uri ->
                    if (_ui.value.currentTempo?.uri != uri) loadTempoForTrack(uri)
                }
            }
            else -> Unit
        }
    }

    fun refreshDevices() {
        viewModelScope.launch {
            RustifyBridge.refreshDevices().onSuccess { _connect.value = it }
            delay(500)
            RustifyBridge.loadConnectStatus().onSuccess { _connect.value = it }
        }
    }

    fun setConnect(enabled: Boolean, privateSession: Boolean) {
        _connect.update { it.copy(enabled = enabled, privateSession = privateSession) }
        viewModelScope.launch {
            RustifyBridge.setConnect(enabled, privateSession)
                .onSuccess { _connect.value = it }
                .onFailure { showToast(it.message ?: "Could not update Spotify Connect") }
        }
    }

    fun transferPlayback(device: ConnectDevice) {
        viewModelScope.launch {
            RustifyBridge.transferPlayback(device.id)
                .onSuccess {
                    _connect.value = it
                    showToast("Transferring to ${device.name}")
                    delay(700)
                    RustifyBridge.loadConnectStatus().onSuccess { latest -> _connect.value = latest }
                    applySnapshot(RustifyBridge.snapshot())
                }
                .onFailure { showToast(it.message ?: "Transfer failed") }
        }
    }

    fun setRemoteVolume(deviceId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _connect.update { st ->
            st.copy(devices = st.devices.map { d -> if (d.id == deviceId) d.copy(volume = clamped) else d })
        }
        remoteVolumeJob?.cancel()
        remoteVolumeJob = viewModelScope.launch {
            delay(80)
            RustifyBridge.setRemoteVolume(deviceId, clamped).onSuccess { _connect.value = it }
        }
    }

    fun selectTab(tab: MainTab) {
        _ui.update { it.copy(tab = tab, detailStack = emptyList(), detailContent = null) }
        when (tab) {
            MainTab.Home -> if (_ui.value.home == null) loadHome()
            MainTab.Search -> {
                if (_ui.value.browseCards.isEmpty()) loadBrowse()
                if (_ui.value.recentSearches.isEmpty()) loadRecentSearches()
            }
            MainTab.Library -> {
                if (_ui.value.library.isEmpty()) loadLibrary()
                if (_ui.value.localTracks.isEmpty()) loadLocalFiles()
            }
        }
    }

    fun loadHome(facet: String = _ui.value.homeFacet) {
        viewModelScope.launch {
            _ui.update { it.copy(homeFacet = facet, homeLoading = true, homeError = null) }
            RustifyBridge.loadHome(facet)
                .onSuccess { data -> _ui.update { it.copy(home = data, homeLoading = false) } }
                .onFailure { err -> _ui.update { it.copy(homeLoading = false, homeError = err.message) } }
        }
    }

    fun loadBrowse() {
        viewModelScope.launch {
            _ui.update { it.copy(browseLoading = true) }
            RustifyBridge.loadBrowse()
                .onSuccess { items -> _ui.update { it.copy(browseCards = items, browseLoading = false) } }
                .onFailure { _ui.update { it.copy(browseLoading = false) } }
        }
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _ui.update { it.copy(libraryLoading = true) }
            RustifyBridge.loadLibrary()
                .onSuccess { items ->
                    val savedMap = items.associate { it.uri to true }
                    _ui.update {
                        it.copy(
                            library = items,
                            savedCollections = it.savedCollections + savedMap,
                            libraryLoading = false,
                        )
                    }
                }
                .onFailure { _ui.update { it.copy(libraryLoading = false) } }
            loadStorageInfo()
        }
    }

    fun setLibraryFilter(filter: String) {
        _ui.update { it.copy(libraryFilter = filter) }
        if (filter == "downloaded") loadStorageInfo()
        if (filter == "local") loadLocalFiles()
    }

    fun localExportDir(): File {
        val app = getApplication<Application>()
        val base = app.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            ?: File(app.filesDir, "Music")
        return File(base, "Rustify").apply { mkdirs() }
    }

    fun loadLocalFiles() {
        viewModelScope.launch {
            RustifyBridge.loadLocalFiles().onSuccess { (list, paths) ->
                val enriched = enrichLocalTrackArt(list, paths)
                _ui.update { it.copy(localTracks = enriched) }
            }
        }
    }

    fun scanLocalFiles() {
        viewModelScope.launch {
            _ui.update { it.copy(localScanning = true) }
            val paths = withContext(Dispatchers.IO) { discoverDeviceAudioPaths() }
            RustifyBridge.scanLocalFiles(paths)
                .onSuccess { (list, filePaths) ->
                    val enriched = enrichLocalTrackArt(list, filePaths)
                    _ui.update { it.copy(localTracks = enriched, localScanning = false) }
                    showToast("Found ${enriched.size} local audio file${if (enriched.size == 1) "" else "s"}")
                }
                .onFailure { err ->
                    _ui.update { it.copy(localScanning = false) }
                    showToast(err.message ?: "Could not scan local files")
                }
        }
    }

    private suspend fun enrichLocalTrackArt(
        tracks: List<Track>,
        paths: Map<String, String>,
    ): List<Track> = withContext(Dispatchers.IO) {
        if (tracks.isEmpty()) return@withContext tracks
        val mediaIndex = LocalAudioArt.queryMediaStoreIndex(getApplication())
        tracks.map { track ->
            val filePath = paths[track.uri]
            val ids = filePath?.let { LocalAudioArt.lookupMediaIds(mediaIndex, it) }
            if (ids != null || !filePath.isNullOrBlank()) {
                track.copy(
                    artUrl = LocalAudioArt.buildUri(
                        audioId = ids?.first,
                        albumId = ids?.second,
                        filePath = filePath,
                        fallbackFile = track.artUrl,
                    ),
                )
            } else {
                track
            }
        }
    }

    /**
     * Discovers all local audio across the entire Android device via `MediaStore.Audio.Media`
     * (Music, Downloads, Telegram, WhatsApp, Recordings, SD cards, custom folders) plus the app
     * export directory, so downloaded songs outside Music/Download are never missed.
     */
    private fun discoverDeviceAudioPaths(): List<String> {
        val app = getApplication<Application>()
        val result = LinkedHashSet<String>()
        result.add(localExportDir().absolutePath)
        app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.takeIf { it.isDirectory }
            ?.absolutePath?.let(result::add)

        // Query MediaStore for all real audio files (exclude system ringtones/notifications/alarms).
        val supportedExts = setOf("mp3", "flac", "ogg", "oga", "wav", "m4a", "aac")
        runCatching {
            val projection = arrayOf(
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.IS_RINGTONE,
                MediaStore.Audio.Media.IS_NOTIFICATION,
                MediaStore.Audio.Media.IS_ALARM,
            )
            app.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                null,
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val ringCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_RINGTONE)
                val notifCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_NOTIFICATION)
                val alarmCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_ALARM)
                while (cursor.moveToNext()) {
                    if (dataCol < 0) continue
                    val rawPath = cursor.getString(dataCol) ?: continue
                    val isSystemTone = (ringCol >= 0 && cursor.getInt(ringCol) != 0) ||
                        (notifCol >= 0 && cursor.getInt(notifCol) != 0) ||
                        (alarmCol >= 0 && cursor.getInt(alarmCol) != 0)
                    val durMs = if (durCol >= 0) cursor.getLong(durCol) else 0L
                    if (isSystemTone && durMs in 1..15_000L) continue
                    val f = File(rawPath)
                    if (f.isFile && f.canRead() && f.extension.lowercase() in supportedExts) {
                        result.add(f.absolutePath)
                    }
                }
            }
        }

        // Also include public Music / Downloads directories as fallback in case MediaStore hasn't indexed new files.
        listOf(
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_PODCASTS,
            Environment.DIRECTORY_AUDIOBOOKS,
        ).forEach { dirType ->
            runCatching {
                Environment.getExternalStoragePublicDirectory(dirType)
            }.getOrNull()?.takeIf { it.isDirectory && it.canRead() }?.absolutePath?.let(result::add)
        }
        return result.toList()
    }

    fun exportTrackToDevice(track: Track) {
        viewModelScope.launch {
            val dir = localExportDir()
            showToast("Saving \"${track.title}\" to device…")
            RustifyBridge.exportTrack(track, dir.absolutePath)
                .onSuccess { (fileName, fullPath) ->
                    val publicPath = publishToPublicMusicStore(fileName, fullPath, track)
                    if (publicPath != null) {
                        // Avoid keeping a duplicate copy inside app-private storage once published to Music/Rustify.
                        runCatching { File(fullPath).delete() }
                        val rescanTargets = listOfNotNull(
                            dir.absolutePath,
                            publicPath.takeIf { it.isNotBlank() },
                            runCatching {
                                File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Rustify").absolutePath
                            }.getOrNull(),
                        ).distinct()
                        RustifyBridge.scanLocalFiles(rescanTargets).onSuccess { (list, paths) ->
                            val enriched = enrichLocalTrackArt(list, paths)
                            _ui.update { it.copy(localTracks = enriched) }
                        }
                    } else {
                        loadLocalFiles()
                    }
                    showToast(
                        if (publicPath != null) "Saved $fileName to Music/Rustify"
                        else "Saved $fileName"
                    )
                }
                .onFailure { err ->
                    showToast(err.message ?: "Could not save track to device")
                }
        }
    }

    /**
     * Copies exported audio into Android's public MediaStore (`Music/Rustify`) on API 29+
     * so exported tracks survive app uninstall and appear in system music players without
     * needing legacy storage permissions. Returns the public file path (or `""` if path lookup is unavailable)
     * on success, or `null` on failure (cleaning up any pending row).
     */
    private suspend fun publishToPublicMusicStore(
        fileName: String,
        sourcePath: String,
        track: Track,
    ): String? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
        val src = File(sourcePath)
        if (!src.isFile) return@withContext null
        val resolver = getApplication<Application>().contentResolver
        val mime = if (fileName.endsWith(".flac", ignoreCase = true)) "audio/flac" else "audio/ogg"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.TITLE, track.title)
            put(MediaStore.Audio.Media.ARTIST, track.artists)
            track.albumName?.let { put(MediaStore.Audio.Media.ALBUM, it) }
            put(MediaStore.Audio.Media.MIME_TYPE, mime)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Rustify")
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = runCatching {
            resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return@withContext null
        val copied = runCatching {
            val out = resolver.openOutputStream(uri) ?: error("Unable to open MediaStore stream")
            out.use { dst -> src.inputStream().use { inp -> inp.copyTo(dst) } }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
        if (!copied) {
            runCatching { resolver.delete(uri, null, null) }
            return@withContext null
        }
        val resolvedPath = runCatching {
            resolver.query(uri, arrayOf(MediaStore.Audio.Media.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        resolvedPath ?: ""
    }

    fun setLibrarySort(sort: String) {
        _ui.update { it.copy(librarySort = sort) }
    }

    fun setLibrarySearch(query: String) {
        _ui.update { it.copy(librarySearch = query) }
    }

    fun onSearchQueryChange(query: String) {
        _ui.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _ui.update { it.copy(searchResults = null, searchLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(260)
            _ui.update { it.copy(searchLoading = true) }
            RustifyBridge.search(query)
                .onSuccess { data -> _ui.update { it.copy(searchResults = data, searchLoading = false) } }
                .onFailure { _ui.update { it.copy(searchLoading = false) } }
        }
    }

    fun loadRecentSearches() {
        viewModelScope.launch {
            _ui.update { it.copy(recentSearchesLoading = true) }
            RustifyBridge.loadRecentSearches()
                .onSuccess { items ->
                    _ui.update { it.copy(recentSearches = items, recentSearchesLoading = false) }
                    val trackUris = items.filter { it.kind == "track" }.map { it.uri }.take(30)
                    if (trackUris.isNotEmpty()) {
                        RustifyBridge.checkSaved(trackUris).onSuccess { map ->
                            _ui.update { it.copy(likedTracks = it.likedTracks + map) }
                        }
                    }
                }
                .onFailure { _ui.update { it.copy(recentSearchesLoading = false) } }
        }
    }

    fun saveRecentSearch(item: RecentItem) {
        if (item.uri.isBlank()) return
        _ui.update { state ->
            val updated = listOf(item) + state.recentSearches.filterNot { it.uri == item.uri }
            state.copy(recentSearches = updated.take(50))
        }
        viewModelScope.launch {
            RustifyBridge.saveRecentSearch(item)
        }
    }

    fun removeRecentSearch(uri: String) {
        _ui.update { state ->
            state.copy(recentSearches = state.recentSearches.filterNot { it.uri == uri })
        }
        viewModelScope.launch {
            RustifyBridge.removeRecentSearch(uri)
        }
    }

    fun clearRecentSearches() {
        _ui.update { it.copy(recentSearches = emptyList()) }
        viewModelScope.launch {
            RustifyBridge.clearRecentSearches()
        }
    }

    fun openRecentSearchItem(item: RecentItem) {
        saveRecentSearch(item)
        when {
            item.kind == "track" || item.uri.startsWith("spotify:track:") -> {
                val track = Track(
                    uri = item.uri,
                    title = item.title,
                    artists = item.subtitle.removePrefix("Song · ").removePrefix("Song • "),
                    artistUri = null,
                    albumName = null,
                    albumUri = null,
                    durationMs = 0L,
                    artUrl = item.artUrl,
                    color = item.color,
                    playable = true,
                    explicit = false,
                )
                playTrack(track)
            }
            else -> openRecentItem(item)
        }
    }

    fun openCard(card: Card) {
        when {
            card.track != null -> playTrack(card.track)
            card.kind == "show" || card.uri.startsWith("spotify:show:") ->
                pushDetail(DetailRoute.Show(card.uri, card.title))
            card.kind == "album" || card.uri.startsWith("spotify:album:") ->
                pushDetail(DetailRoute.Album(card.uri, card.title))
            card.kind == "artist" || card.uri.startsWith("spotify:artist:") ->
                pushDetail(DetailRoute.Artist(card.uri, card.title))
            card.kind == "playlist" || card.uri.startsWith("spotify:playlist:") || card.uri.startsWith("spotify:collection") ->
                pushDetail(DetailRoute.Playlist(card.uri, card.title))
            card.uri.startsWith("spotify:page:") ->
                pushDetail(DetailRoute.Genre(card.uri, card.title))
            else -> showToast("Unsupported item: ${card.kind}")
        }
    }

    fun openBrowseCard(card: BrowseCard) {
        pushDetail(DetailRoute.Genre(card.uri, card.title))
    }

    fun openRecentItem(item: RecentItem) {
        when {
            item.kind == "show" || item.uri.startsWith("spotify:show:") ->
                pushDetail(DetailRoute.Show(item.uri, item.title))
            item.kind == "album" || item.uri.startsWith("spotify:album:") ->
                pushDetail(DetailRoute.Album(item.uri, item.title))
            item.kind == "artist" || item.uri.startsWith("spotify:artist:") ->
                pushDetail(DetailRoute.Artist(item.uri, item.title))
            item.uri.startsWith("spotify:playlist:") || item.uri.startsWith("spotify:collection") ->
                pushDetail(DetailRoute.Playlist(item.uri, item.title))
            else -> showToast(item.title)
        }
    }

    fun openLibraryItem(item: LibraryItem) {
        when {
            item.kind == "liked_songs" -> openLikedSongs()
            item.kind == "show" || item.uri.startsWith("spotify:show:") ->
                pushDetail(DetailRoute.Show(item.uri, item.name))
            item.kind == "album" || item.uri.startsWith("spotify:album:") ->
                pushDetail(DetailRoute.Album(item.uri, item.name))
            item.kind == "artist" || item.uri.startsWith("spotify:artist:") ->
                pushDetail(DetailRoute.Artist(item.uri, item.name))
            item.kind == "playlist" || item.uri.startsWith("spotify:playlist:") ->
                pushDetail(DetailRoute.Playlist(item.uri, item.name))
            else -> showToast("${item.name} is not supported yet")
        }
    }

    fun openLikedSongs() {
        pushDetail(DetailRoute.Playlist("spotify:collection:tracks", "Liked Songs"))
    }

    fun pushDetail(route: DetailRoute) {
        if (route is DetailRoute.Themes) {
            _ui.update {
                it.copy(
                    detailStack = it.detailStack + route,
                    detailContent = DetailContent.Themes(route.initialTab),
                )
            }
            return
        }
        if (route is DetailRoute.Settings) {
            loadProfileAndSettings()
            _ui.update {
                it.copy(
                    detailStack = it.detailStack + route,
                    detailContent = DetailContent.Settings,
                )
            }
            return
        }
        if (route is DetailRoute.LocalFiles) {
            loadLocalFiles()
            _ui.update {
                it.copy(
                    detailStack = it.detailStack + route,
                    detailContent = DetailContent.LocalFiles,
                )
            }
            return
        }
        val cached = detailCache[route]
        _ui.update {
            it.copy(
                detailStack = it.detailStack + route,
                detailContent = cached ?: DetailContent.Loading,
            )
        }
        if (cached == null) {
            loadDetail(route)
        }
    }

    fun popDetail(): Boolean {
        val stack = _ui.value.detailStack
        if (stack.isEmpty()) return false
        val next = stack.dropLast(1)
        val prevRoute = next.lastOrNull()
        val cached = when (prevRoute) {
            null -> null
            is DetailRoute.Themes -> DetailContent.Themes(prevRoute.initialTab)
            DetailRoute.Settings -> DetailContent.Settings
            DetailRoute.LocalFiles -> DetailContent.LocalFiles
            else -> detailCache[prevRoute]
        }
        _ui.update {
            it.copy(
                detailStack = next,
                detailContent = when {
                    prevRoute == null -> null
                    cached != null -> cached
                    else -> DetailContent.Loading
                },
            )
        }
        if (prevRoute != null && cached == null) {
            loadDetail(prevRoute)
        }
        return true
    }

    private fun cacheDetail(route: DetailRoute, content: DetailContent) {
        if (content is DetailContent.Error || content is DetailContent.Loading) return
        if (route is DetailRoute.Recents || route is DetailRoute.WhatsNew) return
        if (detailCache.size >= 16 && !detailCache.containsKey(route)) {
            detailCache.keys.firstOrNull()?.let { detailCache.remove(it) }
        }
        detailCache[route] = content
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
                is DetailRoute.Show -> RustifyBridge.loadShow(route.uri).fold(
                    onSuccess = { DetailContent.Show(it) },
                    onFailure = { DetailContent.Error(it.message ?: "Failed to load podcast") },
                )
                is DetailRoute.Genre -> RustifyBridge.loadGenre(route.uri).fold(
                    onSuccess = { DetailContent.Genre(it) },
                    onFailure = { DetailContent.Error(it.message ?: "Failed to load category") },
                )
                DetailRoute.Recents -> RustifyBridge.loadRecents().fold(
                    onSuccess = { DetailContent.Recents(it) },
                    onFailure = { DetailContent.Error(it.message ?: "Failed to load recents") },
                )
                DetailRoute.WhatsNew -> RustifyBridge.loadWhatsNew().fold(
                    onSuccess = { DetailContent.WhatsNew(it) },
                    onFailure = { DetailContent.Error(it.message ?: "Failed to load new releases") },
                )
                is DetailRoute.Themes -> DetailContent.Themes(route.initialTab)
                DetailRoute.Settings -> DetailContent.Settings
                DetailRoute.LocalFiles -> DetailContent.LocalFiles
            }
            cacheDetail(route, content)
            if (seq == detailSeq && _ui.value.detailStack.lastOrNull() == route) {
                _ui.update { it.copy(detailContent = content) }
            }
            val trackUris = when (content) {
                is DetailContent.Album -> content.page.tracks.take(40).map { it.uri }
                is DetailContent.Playlist -> content.page.tracks.take(40).map { it.uri }
                is DetailContent.Artist -> content.page.topTracks.take(20).map { it.uri }
                else -> emptyList()
            }
            if (trackUris.isNotEmpty()) {
                RustifyBridge.checkSaved(trackUris).onSuccess { map ->
                    _ui.update { it.copy(likedTracks = it.likedTracks + map) }
                }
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
        posAnchorMs = ms
        posAnchorClock = SystemClock.elapsedRealtime()
        _positionMs.value = ms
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

    fun playNext(track: Track) {
        viewModelScope.launch {
            RustifyBridge.playNext(track)
                .onSuccess {
                    applySnapshot(it)
                    showToast("Playing \"${track.title}\" next")
                }
        }
    }

    fun playUpcoming(index: Int) {
        viewModelScope.launch { RustifyBridge.playUpcoming(index).onSuccess(::applySnapshot) }
    }

    fun removeUpcoming(index: Int) {
        viewModelScope.launch { RustifyBridge.removeUpcoming(index).onSuccess(::applySnapshot) }
    }

    fun moveUpcoming(from: Int, to: Int) {
        viewModelScope.launch { RustifyBridge.moveUpcoming(from, to).onSuccess(::applySnapshot) }
    }

    fun clearQueue() {
        viewModelScope.launch {
            RustifyBridge.clearQueue().onSuccess {
                applySnapshot(it)
                showToast("Queue cleared")
            }
        }
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _ui.update { it.copy(playerExpanded = expanded, lyricsVisible = if (expanded) it.lyricsVisible else false) }
        if (expanded) {
            val uri = _playback.value.nowPlaying?.uri
            if (uri != null && _ui.value.lyricsTrackUri != uri) {
                loadLyricsForCurrent()
            }
            if (uri != null && _ui.value.currentTempo?.uri != uri) {
                loadTempoForTrack(uri)
            }
        }
    }

    fun setLyricsVisible(visible: Boolean) {
        _ui.update { it.copy(lyricsVisible = visible) }
        if (visible && _ui.value.lyricsTrackUri != _playback.value.nowPlaying?.uri) {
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

    fun toggleLikeTrack(track: Track) {
        val currentlyLiked = _ui.value.likedTracks[track.uri] == true
        val target = !currentlyLiked
        _ui.update { it.copy(likedTracks = it.likedTracks + (track.uri to target)) }
        viewModelScope.launch {
            RustifyBridge.setLiked(track.uri, target)
                .onSuccess {
                    detailCache.keys.removeAll { it is DetailRoute.Playlist && it.uri == "spotify:collection:tracks" }
                    showToast(if (target) "Saved to Liked Songs" else "Removed from Liked Songs")
                }
                .onFailure {
                    _ui.update { s -> s.copy(likedTracks = s.likedTracks + (track.uri to currentlyLiked)) }
                    showToast("Could not update Liked Songs")
                }
        }
    }

    fun toggleLikeCurrent() {
        val track = _playback.value.nowPlaying ?: return
        toggleLikeTrack(track)
    }

    fun toggleSaveCollection(uri: String) {
        val current = _ui.value.savedCollections[uri] == true
        val target = !current
        _ui.update { it.copy(savedCollections = it.savedCollections + (uri to target)) }
        viewModelScope.launch {
            RustifyBridge.setLibrarySaved(uri, target)
                .onSuccess {
                    showToast(if (target) "Added to Your Library" else "Removed from Your Library")
                    loadLibrary()
                }
                .onFailure {
                    _ui.update { s -> s.copy(savedCollections = s.savedCollections + (uri to current)) }
                    showToast(it.message ?: "Could not update library")
                }
        }
    }

    fun togglePinLibraryItem(item: LibraryItem) {
        val target = !item.pinned
        viewModelScope.launch {
            RustifyBridge.setPinned(item.uri, target)
                .onSuccess {
                    showToast(if (target) "Pinned ${item.name}" else "Unpinned ${item.name}")
                    loadLibrary()
                }
                .onFailure { showToast(it.message ?: "Could not update pin") }
        }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            RustifyBridge.createPlaylist(clean)
                .onSuccess { uri ->
                    showToast("Created \"$clean\"")
                    openSheet(null)
                    loadLibrary()
                    if (uri.isNotBlank()) pushDetail(DetailRoute.Playlist(uri, clean))
                }
                .onFailure { showToast(it.message ?: "Could not create playlist") }
        }
    }

    fun addTrackToPlaylist(playlistUri: String, playlistName: String, track: Track) {
        viewModelScope.launch {
            RustifyBridge.addToPlaylist(playlistUri, track.uri)
                .onSuccess {
                    detailCache.keys.removeAll { it is DetailRoute.Playlist && it.uri == playlistUri }
                    showToast("Added to \"$playlistName\"")
                    openSheet(null)
                }
                .onFailure { showToast(it.message ?: "Could not add to playlist") }
        }
    }

    fun openRadio(seedUri: String, label: String) {
        viewModelScope.launch {
            RustifyBridge.loadRadio(seedUri)
                .onSuccess { uri ->
                    pushDetail(DetailRoute.Playlist(uri, "$label Radio"))
                }
                .onFailure { showToast(it.message ?: "Radio unavailable") }
        }
    }

    fun loadLyricsForCurrent() {
        val uri = _playback.value.nowPlaying?.uri ?: return
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _ui.update { it.copy(lyricsTrackUri = uri, lyrics = null, lyricsLoading = true, lyricsError = null) }
            RustifyBridge.loadLyrics(uri)
                .onSuccess { data ->
                    if (_playback.value.nowPlaying?.uri == uri) {
                        _ui.update { it.copy(lyrics = data, lyricsLoading = false) }
                    }
                }
                .onFailure { err ->
                    if (_playback.value.nowPlaying?.uri == uri) {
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
    }

    fun setAudioQuality(quality: String) {
        viewModelScope.launch {
            RustifyBridge.setAudioQuality(quality)
                .onSuccess { q ->
                    _ui.update { it.copy(audioSettings = it.audioSettings.copy(quality = q)) }
                    showToast("Streaming quality set to ${q.replace('_', ' ')}")
                }
                .onFailure { showToast(it.message ?: "Could not change streaming quality") }
        }
    }

    fun setDownloadQuality(quality: String) {
        viewModelScope.launch {
            RustifyBridge.setDownloadQuality(quality)
                .onSuccess { q ->
                    _ui.update { it.copy(playbackExtras = it.playbackExtras.copy(downloadQuality = q)) }
                    showToast("Download quality set to ${q.replace('_', ' ')}")
                }
                .onFailure { showToast(it.message ?: "Could not change download quality") }
        }
    }

    fun setNormalize(enabled: Boolean, level: String) {
        val prev = _ui.value.audioSettings
        _ui.update { it.copy(audioSettings = it.audioSettings.copy(normalize = enabled, volumeLevel = level)) }
        viewModelScope.launch {
            RustifyBridge.setNormalize(enabled, level)
                .onSuccess { updated -> _ui.update { it.copy(audioSettings = updated) } }
                .onFailure { err ->
                    _ui.update { it.copy(audioSettings = prev) }
                    showToast(err.message ?: "Could not update volume normalization")
                }
        }
    }

    fun setPlaybackToggles(
        smartShuffle: Boolean = _ui.value.playbackExtras.smartShuffle,
        autoAdvance: Boolean = _ui.value.playbackExtras.autoAdvance,
        autoplay: Boolean = _ui.value.playbackExtras.autoplay,
    ) {
        _ui.update {
            it.copy(
                playbackExtras = it.playbackExtras.copy(
                    smartShuffle = smartShuffle,
                    autoAdvance = autoAdvance,
                    autoplay = autoplay,
                )
            )
        }
        viewModelScope.launch {
            RustifyBridge.setPlaybackToggles(smartShuffle, autoAdvance, autoplay)
                .onSuccess { updated ->
                    _ui.update { it.copy(playbackExtras = updated) }
                    syncPlayerSnapshot()
                }
                .onFailure { showToast(it.message ?: "Could not update playback setting") }
        }
    }

    fun setTranspose(all: Int, trackUri: String? = null, songSemitones: Int? = null) {
        viewModelScope.launch {
            RustifyBridge.setTranspose(all.coerceIn(-12, 12), trackUri, songSemitones?.coerceIn(-12, 12))
                .onSuccess { updated -> _ui.update { it.copy(playbackExtras = updated) } }
                .onFailure { showToast(it.message ?: "Could not update transpose") }
        }
    }

    fun setTempo(
        unit: String? = null,
        all: Float? = null,
        allBpm: Float? = null,
        clearAllBpm: Boolean = false,
        vinyl: Boolean? = null,
        trackUri: String? = null,
        songPace: Float? = null,
        persist: Boolean = true,
    ) {
        tempoJob?.cancel()
        tempoJob = viewModelScope.launch {
            if (!persist) delay(45)
            RustifyBridge.setTempo(unit, all, allBpm, clearAllBpm, vinyl, trackUri, songPace, persist)
                .onSuccess { updated ->
                    _ui.update { it.copy(playbackExtras = updated) }
                    if (persist) syncPlayerSnapshot()
                }
                .onFailure { showToast(it.message ?: "Could not update tempo") }
        }
    }

    fun setPodcastPace(pace: Float) {
        viewModelScope.launch {
            RustifyBridge.setPodcastPace(pace)
                .onSuccess {
                    applySnapshot(it)
                    loadPlaybackExtras()
                }
                .onFailure { showToast(it.message ?: "Could not set playback speed") }
        }
    }

    fun setAbRepeat(action: String) {
        viewModelScope.launch {
            RustifyBridge.setAbRepeat(action)
                .onSuccess(::applySnapshot)
                .onFailure { showToast(it.message ?: "A-B repeat failed") }
        }
    }

    fun setMix(
        contextUri: String = _playback.value.contextUri,
        enabled: Boolean = _ui.value.playbackExtras.mixEnabled,
        preset: String = _ui.value.playbackExtras.mixPreset,
        bars: Int = _ui.value.playbackExtras.mixBars,
        fx: String = _ui.value.playbackExtras.mixFx,
        loopStyle: String = _ui.value.playbackExtras.mixLoop,
    ) {
        val targetUri = contextUri.ifBlank {
            when (val r = _ui.value.detailStack.lastOrNull()) {
                is DetailRoute.Playlist -> r.uri
                is DetailRoute.Album -> r.uri
                else -> "spotify:collection:tracks"
            }
        }
        viewModelScope.launch {
            RustifyBridge.setMix(targetUri, enabled, preset, bars, fx, loopStyle)
                .onSuccess { updated ->
                    _ui.update { it.copy(playbackExtras = updated) }
                    val detail = if (preset.equals("Auto", ignoreCase = true)) "Auto" else "$preset · $bars bars"
                    showToast(if (enabled) "Mix enabled ($detail)" else "Mix turned off")
                }
                .onFailure { showToast(it.message ?: "Could not update Mix") }
        }
    }

    fun downloadContext(uri: String, title: String, kind: String) {
        viewModelScope.launch {
            RustifyBridge.downloadContext(uri, title, kind)
                .onSuccess { progress ->
                    _downloadProgress.value = progress
                    showToast("Downloading \"$title\"…")
                    pollDownloads()
                }
                .onFailure { showToast(it.message ?: "Download failed") }
        }
    }

    private fun pollDownloads() {
        downloadPollJob?.cancel()
        downloadPollJob = viewModelScope.launch {
            while (true) {
                delay(650)
                val status = RustifyBridge.loadDownloadStatus().getOrNull() ?: break
                _downloadProgress.value = status
                if (!status.active) {
                    loadStorageInfo()
                    if (status.error != null) {
                        showToast("Download error: ${status.error}")
                    } else if (status.total > 0) {
                        showToast("Downloaded \"${status.title}\" (${status.done}/${status.total})")
                    }
                    break
                }
            }
        }
    }

    fun removeDownload(uri: String, title: String) {
        viewModelScope.launch {
            RustifyBridge.removeDownload(uri)
                .onSuccess {
                    showToast("Removed offline download for \"$title\"")
                    loadStorageInfo()
                }
                .onFailure { showToast(it.message ?: "Could not remove download") }
        }
    }

    fun setCacheLimit(mb: Long) {
        viewModelScope.launch {
            RustifyBridge.setCacheLimit(mb)
                .onSuccess { applied ->
                    _ui.update { it.copy(storageInfo = it.storageInfo.copy(cacheLimitMb = applied)) }
                    showToast("Cache limit set to ${if (applied >= 1024) "${applied / 1024} GB" else "$applied MB"}")
                }
                .onFailure { showToast(it.message ?: "Could not set cache limit") }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            RustifyBridge.clearCache()
                .onSuccess { bytes ->
                    _ui.update { it.copy(storageInfo = it.storageInfo.copy(cacheBytes = bytes)) }
                    showToast("Cache cleared")
                }
                .onFailure { showToast(it.message ?: "Could not clear cache") }
        }
    }

    fun setProxy(config: ProxyConfig) {
        viewModelScope.launch {
            RustifyBridge.setProxy(config)
                .onSuccess { saved ->
                    _ui.update { it.copy(proxyConfig = saved) }
                    showToast("Proxy set to ${saved.mode.uppercase()}")
                }
                .onFailure { showToast(it.message ?: "Could not update proxy") }
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepJob?.cancel()
        sleepJob = null
        if (minutes == null || minutes <= 0) {
            _ui.update { it.copy(sleepTimerEndMs = null, sleepAtTrackEnd = false) }
            showToast("Sleep timer turned off")
            return
        }
        val endMs = System.currentTimeMillis() + minutes * 60_000L
        _ui.update { it.copy(sleepTimerEndMs = endMs, sleepAtTrackEnd = false) }
        showToast("Sleep timer set for $minutes min")
        sleepJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            _ui.update { it.copy(sleepTimerEndMs = null) }
            RustifyBridge.setPaused(true).onSuccess(::applySnapshot)
            showToast("Sleep timer paused playback")
        }
    }

    fun setSleepAtTrackEnd(enabled: Boolean) {
        sleepJob?.cancel()
        sleepJob = null
        _ui.update { it.copy(sleepTimerEndMs = null, sleepAtTrackEnd = enabled) }
        showToast(if (enabled) "Will pause at end of track" else "Sleep timer turned off")
    }

    fun updateEqualizer(
        enabled: Boolean = _ui.value.audioSettings.eqEnabled,
        pro: Boolean = _ui.value.audioSettings.eqPro,
        gains: List<Float> = _ui.value.audioSettings.eqGains,
        autoPreamp: Boolean = _ui.value.audioSettings.eqAutoPreamp,
        preampDb: Float = _ui.value.audioSettings.eqPreampDb,
        effect: String = _ui.value.audioSettings.eqEffect,
        preset: String = _ui.value.audioSettings.eqPreset,
        persist: Boolean = true,
    ) {
        val normalized = if (gains.size == 12) {
            gains.map { it.coerceIn(-EqConstants.MAX_DB, EqConstants.MAX_DB) }
        } else {
            EqConstants.expandBasicTo12(gains)
        }
        val cleanPreamp = preampDb.coerceIn(-18f, 6f)
        _ui.update {
            it.copy(
                audioSettings = it.audioSettings.copy(
                    eqEnabled = enabled,
                    eqPro = pro,
                    eqGains = normalized,
                    eqAutoPreamp = autoPreamp,
                    eqPreampDb = cleanPreamp,
                    eqEffect = effect,
                    eqPreset = preset,
                )
            )
        }
        eqDragJob?.cancel()
        eqDragJob = viewModelScope.launch {
            if (!persist) delay(35)
            RustifyBridge.setEqualizer(
                enabled = enabled,
                pro = pro,
                gains = normalized,
                autoPreamp = autoPreamp,
                preampDb = cleanPreamp,
                effect = effect,
                preset = preset,
                persist = persist,
            ).onSuccess { updated ->
                _ui.update { it.copy(audioSettings = updated) }
                if (persist) loadEqResponse()
            }.onFailure { err ->
                showToast(err.message ?: "Equalizer update failed")
            }
        }
    }

    fun loadEqResponse() {
        viewModelScope.launch {
            RustifyBridge.loadEqResponse().onSuccess { values ->
                _ui.update { it.copy(eqResponse = values) }
            }
        }
    }

    fun saveEqPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            RustifyBridge.saveEqPreset(clean)
                .onSuccess { updated ->
                    _ui.update { it.copy(audioSettings = updated) }
                    showToast("Saved EQ preset \"$clean\"")
                }
                .onFailure { showToast(it.message ?: "Could not save preset") }
        }
    }

    fun deleteEqPreset(name: String) {
        viewModelScope.launch {
            RustifyBridge.deleteEqPreset(name)
                .onSuccess { updated ->
                    _ui.update { it.copy(audioSettings = updated) }
                    showToast("Deleted preset \"$name\"")
                }
                .onFailure { showToast(it.message ?: "Could not delete preset") }
        }
    }

    fun applySavedEqPreset(preset: SavedEqPreset) {
        updateEqualizer(
            enabled = true,
            pro = preset.pro,
            gains = preset.gains,
            autoPreamp = preset.autoPreamp,
            preampDb = preset.preampDb,
            effect = preset.effect,
            preset = preset.name,
            persist = true,
        )
    }

    fun showToast(msg: String) {
        _ui.update { it.copy(toast = msg) }
    }

    fun clearToast() {
        _ui.update { it.copy(toast = null) }
    }

    companion object {
        fun openBrowser(activity: MainActivity, url: String) {
            runCatching {
                CustomTabsIntent.Builder().build().launchUrl(activity, Uri.parse(url))
            }.onFailure {
                runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
        }
    }
}
