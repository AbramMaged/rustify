package io.github.abrammaged.rustify

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.TimeZone

/**
 * Thin JNI gateway to `librustify_mobile.so` (`crates/rustify-mobile`).
 * All network/engine calls execute on [Dispatchers.IO] so the UI thread stays responsive.
 */
object RustifyBridge {
    private val _playbackChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 16)
    val playbackChanged: SharedFlow<Unit> = _playbackChanged.asSharedFlow()

    @Volatile
    private var initialized = false

    init {
        System.loadLibrary("rustify_mobile")
    }

    @JvmStatic
    private external fun nativeInit(
        context: Context,
        dataDir: String,
        timeZone: String,
        deviceName: String,
    ): Boolean

    @JvmStatic
    private external fun nativeInvoke(commandJson: String): String

    @JvmStatic
    private external fun nativeSnapshot(): String

    /** Called by the Rust `rustify_player::Player` worker thread whenever transport state changes. */
    @JvmStatic
    fun onNativePlaybackChanged() {
        _playbackChanged.tryEmit(Unit)
    }

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val dataDir = File(context.filesDir, "rustify").apply { mkdirs() }
            val tz = TimeZone.getDefault().id
            val model = Build.MODEL?.trim().orEmpty()
            val deviceName = if (model.isNotEmpty()) "Rustify ($model)" else "Rustify Android"
            nativeInit(context.applicationContext, dataDir.absolutePath, tz, deviceName)
            initialized = true
        }
    }

    fun snapshotSync(): PlayerSnapshot = runCatching {
        val raw = nativeSnapshot()
        val obj = JSONObject(raw)
        if (obj.optBoolean("ok", false)) {
            PlayerSnapshot.fromJson(obj.getJSONObject("data"))
        } else {
            PlayerSnapshot.empty()
        }
    }.getOrElse { PlayerSnapshot.empty() }

    suspend fun snapshot(): PlayerSnapshot = withContext(Dispatchers.IO) { snapshotSync() }

    suspend fun invoke(op: String, block: JSONObject.() -> Unit = {}): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = JSONObject().apply {
                    put("op", op)
                    block()
                }
                val raw = nativeInvoke(req.toString())
                val resp = JSONObject(raw)
                if (!resp.optBoolean("ok", false)) {
                    error(resp.optString("error", "Unknown engine error"))
                }
                resp.optJSONObject("data") ?: JSONObject()
            }
        }

    suspend fun restoreSession(): Result<LoginStatus> =
        invoke("restore_session").map(LoginStatus::fromJson)

    suspend fun startLogin(): Result<DeviceCode> =
        invoke("start_login").map(DeviceCode::fromJson)

    suspend fun pollLogin(deviceCode: String): Result<LoginStatus> =
        invoke("poll_login") { put("device_code", deviceCode) }.map(LoginStatus::fromJson)

    suspend fun logout(): Result<LoginStatus> =
        invoke("logout").map(LoginStatus::fromJson)

    suspend fun loadProfile(): Result<Profile> =
        invoke("profile").map(Profile::fromJson)

    suspend fun loadHome(facet: String = ""): Result<HomeData> =
        invoke("home") { put("facet", facet) }.map(HomeData::fromJson)

    suspend fun search(query: String): Result<SearchData> =
        invoke("search") { put("query", query) }.map(SearchData::fromJson)

    suspend fun loadLibrary(): Result<List<LibraryItem>> =
        invoke("library").map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).map { LibraryItem.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun loadLikedSongs(): Result<PlaylistPage> =
        invoke("liked_songs").map(PlaylistPage::fromJson)

    suspend fun loadPlaylist(uri: String): Result<PlaylistPage> =
        invoke("playlist") { put("uri", uri) }.map(PlaylistPage::fromJson)

    suspend fun loadAlbum(uri: String): Result<AlbumPage> =
        invoke("album") { put("uri", uri) }.map(AlbumPage::fromJson)

    suspend fun loadArtist(uri: String): Result<ArtistPage> =
        invoke("artist") { put("uri", uri) }.map(ArtistPage::fromJson)

    suspend fun loadLyrics(trackUri: String): Result<LyricsData> =
        invoke("lyrics") { put("track_uri", trackUri) }.map(LyricsData::fromJson)

    suspend fun checkSaved(uris: List<String>): Result<Map<String, Boolean>> =
        invoke("check_saved") {
            put("uris", JSONArray(uris))
        }.map { obj ->
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, obj.optBoolean(k, false))
                }
            }
        }

    suspend fun setLiked(trackUri: String, liked: Boolean): Result<Boolean> =
        invoke("set_liked") {
            put("track_uri", trackUri)
            put("liked", liked)
        }.map { it.optBoolean("liked", liked) }

    suspend fun playContext(label: String, uri: String, start: Int = 0, tracks: List<Track> = emptyList()): Result<PlayerSnapshot> =
        invoke("play_context") {
            put("label", label)
            put("uri", uri)
            put("start", start)
            if (tracks.isNotEmpty()) {
                put("tracks", JSONArray(tracks.map { it.toJson() }))
            }
        }.map(PlayerSnapshot::fromJson)

    suspend fun playTrack(track: Track): Result<PlayerSnapshot> =
        invoke("play_track") { put("track", track.toJson()) }.map(PlayerSnapshot::fromJson)

    suspend fun togglePause(): Result<PlayerSnapshot> =
        invoke("toggle_pause").map(PlayerSnapshot::fromJson)

    suspend fun setPaused(paused: Boolean): Result<PlayerSnapshot> =
        invoke("set_paused") { put("paused", paused) }.map(PlayerSnapshot::fromJson)

    suspend fun next(): Result<PlayerSnapshot> =
        invoke("next").map(PlayerSnapshot::fromJson)

    suspend fun previous(): Result<PlayerSnapshot> =
        invoke("previous").map(PlayerSnapshot::fromJson)

    suspend fun seekMs(positionMs: Long): Result<PlayerSnapshot> =
        invoke("seek_ms") { put("position_ms", positionMs) }.map(PlayerSnapshot::fromJson)

    suspend fun setVolume(volume: Float): Result<PlayerSnapshot> =
        invoke("set_volume") { put("volume", volume.toDouble()) }.map(PlayerSnapshot::fromJson)

    suspend fun toggleShuffle(): Result<PlayerSnapshot> =
        invoke("toggle_shuffle").map(PlayerSnapshot::fromJson)

    suspend fun cycleRepeat(): Result<PlayerSnapshot> =
        invoke("cycle_repeat").map(PlayerSnapshot::fromJson)

    suspend fun addToQueue(track: Track): Result<PlayerSnapshot> =
        invoke("add_to_queue") { put("track", track.toJson()) }.map(PlayerSnapshot::fromJson)

    suspend fun playUpcoming(index: Int): Result<PlayerSnapshot> =
        invoke("play_upcoming") { put("index", index) }.map(PlayerSnapshot::fromJson)

    suspend fun removeUpcoming(index: Int): Result<PlayerSnapshot> =
        invoke("remove_upcoming") { put("index", index) }.map(PlayerSnapshot::fromJson)

    suspend fun stop(): Result<PlayerSnapshot> =
        invoke("stop").map(PlayerSnapshot::fromJson)

    suspend fun loadAudioSettings(): Result<AudioSettings> =
        invoke("audio_settings").map(AudioSettings::fromJson)

    suspend fun setAudioQuality(quality: String): Result<String> =
        invoke("set_audio_quality") { put("quality", quality) }.map { it.optString("quality", quality) }

    suspend fun setNormalize(enabled: Boolean, level: String): Result<AudioSettings> =
        invoke("set_normalize") {
            put("enabled", enabled)
            put("level", level)
        }.map(AudioSettings::fromJson)

    suspend fun setEqualizer(
        enabled: Boolean,
        pro: Boolean,
        gains: List<Float>,
        autoPreamp: Boolean,
        preampDb: Float,
        effect: String,
        preset: String,
        persist: Boolean = true,
    ): Result<AudioSettings> =
        invoke("set_equalizer") {
            put("enabled", enabled)
            put("pro", pro)
            put("gains", JSONArray(gains.map { it.toDouble() }))
            put("auto_preamp", autoPreamp)
            put("preamp_db", preampDb.toDouble())
            put("effect", effect)
            put("preset", preset)
            put("persist", persist)
        }.map(AudioSettings::fromJson)

    suspend fun loadConnectStatus(): Result<ConnectState> =
        invoke("connect_status").map(ConnectState::fromJson)

    suspend fun setConnect(enabled: Boolean, privateSession: Boolean): Result<ConnectState> =
        invoke("set_connect") {
            put("enabled", enabled)
            put("private_session", privateSession)
        }.map(ConnectState::fromJson)

    suspend fun refreshDevices(): Result<ConnectState> =
        invoke("refresh_devices").map(ConnectState::fromJson)

    suspend fun transferPlayback(deviceId: String): Result<ConnectState> =
        invoke("transfer_playback") { put("device_id", deviceId) }.map(ConnectState::fromJson)

    suspend fun setRemoteVolume(deviceId: String, volume: Float): Result<ConnectState> =
        invoke("set_remote_volume") {
            put("device_id", deviceId)
            put("volume", volume.toDouble())
        }.map(ConnectState::fromJson)

    suspend fun saveSession(): Result<Unit> =
        invoke("save_session").map { }

    suspend fun loadRecentSearches(): Result<List<RecentItem>> =
        invoke("recent_searches").map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).map { RecentItem.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun saveRecentSearch(item: RecentItem): Result<Unit> =
        invoke("save_recent_search") { put("item", item.toJson()) }.map { }

    suspend fun removeRecentSearch(uri: String): Result<Unit> =
        invoke("remove_recent_search") { put("uri", uri) }.map { }

    suspend fun clearRecentSearches(): Result<Unit> =
        invoke("clear_recent_searches").map { }

    suspend fun loadEqResponse(): Result<List<Float>> =
        invoke("eq_response").map { o ->
            val arr = o.optJSONArray("values") ?: JSONArray()
            (0 until arr.length()).map { arr.optDouble(it, 0.0).toFloat() }
        }

    suspend fun saveEqPreset(name: String): Result<AudioSettings> =
        invoke("save_eq_preset") { put("name", name) }.map(AudioSettings::fromJson)

    suspend fun deleteEqPreset(name: String): Result<AudioSettings> =
        invoke("delete_eq_preset") { put("name", name) }.map(AudioSettings::fromJson)

    suspend fun loadThemes(): Result<List<ColorThemeData>> =
        invoke("themes").map { data ->
            val arr = data.optJSONArray("themes") ?: JSONArray()
            (0 until arr.length()).map { ColorThemeData.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun loadBrowse(): Result<List<BrowseCard>> =
        invoke("browse").map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).map { BrowseCard.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun loadGenre(uri: String): Result<GenrePage> =
        invoke("genre") { put("uri", uri) }.map(GenrePage::fromJson)

    suspend fun loadRecents(): Result<List<RecentItem>> =
        invoke("recents").map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).map { RecentItem.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun loadWhatsNew(): Result<List<WhatsNewItem>> =
        invoke("whats_new").map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).map { WhatsNewItem.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun loadShow(uri: String): Result<ShowPage> =
        invoke("show") { put("uri", uri) }.map(ShowPage::fromJson)

    suspend fun loadTrackTempo(trackUri: String): Result<TrackTempo> =
        invoke("track_tempo") { put("track_uri", trackUri) }.map(TrackTempo::fromJson)

    suspend fun playNext(track: Track): Result<PlayerSnapshot> =
        invoke("play_next") { put("track", track.toJson()) }.map(PlayerSnapshot::fromJson)

    suspend fun moveUpcoming(from: Int, to: Int): Result<PlayerSnapshot> =
        invoke("move_upcoming") {
            put("from", from)
            put("to", to)
        }.map(PlayerSnapshot::fromJson)

    suspend fun clearQueue(): Result<PlayerSnapshot> =
        invoke("clear_queue").map(PlayerSnapshot::fromJson)

    suspend fun loadEqSpectrum(pro: Boolean): Result<List<Float>> =
        invoke("eq_spectrum") { put("pro", pro) }.map { o ->
            val arr = o.optJSONArray("bars") ?: JSONArray()
            (0 until arr.length()).map { arr.optDouble(it, 0.0).toFloat() }
        }

    suspend fun loadPlaybackExtras(): Result<PlaybackExtras> =
        invoke("playback_extras").map(PlaybackExtras::fromJson)

    suspend fun setPlaybackToggles(smartShuffle: Boolean, autoAdvance: Boolean, autoplay: Boolean): Result<PlaybackExtras> =
        invoke("set_playback_toggles") {
            put("smart_shuffle", smartShuffle)
            put("auto_advance", autoAdvance)
            put("autoplay", autoplay)
        }.map(PlaybackExtras::fromJson)

    suspend fun setTranspose(all: Int, trackUri: String? = null, songSemitones: Int? = null): Result<PlaybackExtras> =
        invoke("set_transpose") {
            put("all", all)
            if (trackUri != null) put("track_uri", trackUri)
            if (songSemitones != null) put("song_semitones", songSemitones)
        }.map(PlaybackExtras::fromJson)

    suspend fun setTempo(
        unit: String? = null,
        all: Float? = null,
        allBpm: Float? = null,
        clearAllBpm: Boolean = false,
        vinyl: Boolean? = null,
        trackUri: String? = null,
        songPace: Float? = null,
        persist: Boolean = true,
    ): Result<PlaybackExtras> =
        invoke("set_tempo") {
            if (unit != null) put("unit", unit)
            if (all != null) put("all", all.toDouble())
            if (allBpm != null) put("all_bpm", allBpm.toDouble())
            if (clearAllBpm) put("clear_all_bpm", true)
            if (vinyl != null) put("vinyl", vinyl)
            if (trackUri != null) put("track_uri", trackUri)
            if (songPace != null) put("song_pace", songPace.toDouble())
            put("persist", persist)
        }.map(PlaybackExtras::fromJson)

    suspend fun setPodcastPace(pace: Float): Result<PlayerSnapshot> =
        invoke("set_podcast_pace") { put("pace", pace.toDouble()) }.map(PlayerSnapshot::fromJson)

    suspend fun setAbRepeat(action: String): Result<PlayerSnapshot> =
        invoke("set_ab_repeat") { put("action", action) }.map(PlayerSnapshot::fromJson)

    suspend fun setMix(
        contextUri: String,
        enabled: Boolean,
        preset: String,
        bars: Int,
        fx: String,
        loopStyle: String,
    ): Result<PlaybackExtras> =
        invoke("set_mix") {
            put("context_uri", contextUri)
            put("enabled", enabled)
            put("preset", preset)
            put("bars", bars)
            put("fx", fx)
            put("loop_style", loopStyle)
        }.map(PlaybackExtras::fromJson)

    suspend fun setDownloadQuality(quality: String): Result<String> =
        invoke("set_download_quality") { put("quality", quality) }.map { it.optString("download_quality", quality) }

    suspend fun loadStorageInfo(): Result<StorageInfo> =
        invoke("storage_info").map(StorageInfo::fromJson)

    suspend fun setCacheLimit(mb: Long): Result<Long> =
        invoke("set_cache_limit") { put("mb", mb) }.map { it.optLong("cache_limit_mb", mb) }

    suspend fun clearCache(): Result<Long> =
        invoke("clear_cache").map { it.optLong("cache_bytes", 0L) }

    suspend fun downloadContext(uri: String, title: String, kind: String): Result<DownloadProgress> =
        invoke("download_context") {
            put("uri", uri)
            put("title", title)
            put("kind", kind)
        }.map(DownloadProgress::fromJson)

    suspend fun loadDownloadStatus(): Result<DownloadProgress> =
        invoke("download_status").map(DownloadProgress::fromJson)

    suspend fun removeDownload(uri: String): Result<Unit> =
        invoke("remove_download") { put("uri", uri) }.map { }

    suspend fun loadDownloadedLibrary(): Result<List<LibraryItem>> =
        invoke("downloaded_library").map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).map { LibraryItem.fromJson(arr.getJSONObject(it)) }
        }

    suspend fun exportTrack(track: Track, folder: String): Result<Pair<String, String>> =
        invoke("export_track") {
            put("track", track.toJson())
            put("folder", folder)
        }.map { o ->
            val path = o.optString("path")
            val name = o.optString("file_name").ifBlank { File(path).name }
            name to path
        }

    private fun parseLocalFilesResponse(data: JSONObject): Pair<List<Track>, Map<String, String>> {
        val tracks = Track.listFromJson(data.optJSONArray("tracks"))
        val pathsObj = data.optJSONObject("paths")
        val paths = HashMap<String, String>()
        if (pathsObj != null) {
            val keys = pathsObj.keys()
            while (keys.hasNext()) {
                val uri = keys.next()
                val p = pathsObj.optString(uri)
                if (p.isNotBlank()) paths[uri] = p
            }
        }
        return tracks to paths
    }

    suspend fun loadLocalFiles(): Result<Pair<List<Track>, Map<String, String>>> =
        invoke("local_files").map(::parseLocalFilesResponse)

    suspend fun scanLocalFiles(folders: List<String>): Result<Pair<List<Track>, Map<String, String>>> =
        invoke("scan_local_files") {
            put("folders", JSONArray(folders))
        }.map(::parseLocalFilesResponse)

    suspend fun loadProxySettings(): Result<ProxyConfig> =
        invoke("proxy_settings").map(ProxyConfig::fromJson)

    suspend fun setProxy(config: ProxyConfig): Result<ProxyConfig> =
        invoke("set_proxy") {
            put("mode", config.mode)
            put("host", config.host)
            put("port", config.port)
            put("username", config.username)
            put("password", config.password)
        }.map(ProxyConfig::fromJson)

    suspend fun createPlaylist(name: String): Result<String> =
        invoke("create_playlist") { put("name", name) }.map { it.optString("uri") }

    suspend fun addToPlaylist(playlistUri: String, trackUri: String): Result<Unit> =
        invoke("add_to_playlist") {
            put("playlist_uri", playlistUri)
            put("track_uri", trackUri)
        }.map { }

    suspend fun setLibrarySaved(uri: String, saved: Boolean): Result<Boolean> =
        invoke("set_library_saved") {
            put("uri", uri)
            put("saved", saved)
        }.map { it.optBoolean("saved", saved) }

    suspend fun setPinned(uri: String, pinned: Boolean): Result<Boolean> =
        invoke("set_pinned") {
            put("uri", uri)
            put("pinned", pinned)
        }.map { it.optBoolean("pinned", pinned) }

    suspend fun loadRadio(seedUri: String): Result<String> =
        invoke("radio") { put("seed_uri", seedUri) }.map { it.optString("uri") }
}
