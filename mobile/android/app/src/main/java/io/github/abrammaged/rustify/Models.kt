package io.github.abrammaged.rustify

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONObject.optLongOrNull(key: String): Long? =
    if (isNull(key) || !has(key)) null else optLong(key)

private fun JSONObject.optIntOrNull(key: String): Int? =
    if (isNull(key) || !has(key)) null else optInt(key)

@Immutable
data class DeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val expiresIn: Long,
    val interval: Long,
) {
    companion object {
        fun fromJson(o: JSONObject) = DeviceCode(
            deviceCode = o.optString("device_code"),
            userCode = o.optString("user_code"),
            verificationUri = o.optString("verification_uri"),
            verificationUriComplete = o.optString("verification_uri_complete"),
            expiresIn = o.optLong("expires_in", 300),
            interval = o.optLong("interval", 5),
        )
    }
}

@Immutable
data class LoginStatus(
    val state: String,
    val username: String?,
    val message: String?,
) {
    companion object {
        fun fromJson(o: JSONObject) = LoginStatus(
            state = o.optString("state", "signed_out"),
            username = o.optStringOrNull("username"),
            message = o.optStringOrNull("message"),
        )
    }
}

@Immutable
data class Profile(
    val username: String,
    val name: String,
    val avatarUrl: String?,
) {
    companion object {
        fun fromJson(o: JSONObject) = Profile(
            username = o.optString("username"),
            name = o.optString("name"),
            avatarUrl = o.optStringOrNull("avatar_url"),
        )
    }
}

@Immutable
data class Track(
    val uri: String,
    val title: String,
    val artists: String,
    val artistUri: String?,
    val albumName: String?,
    val albumUri: String?,
    val durationMs: Long,
    val artUrl: String?,
    val color: Int?,
    val playable: Boolean,
    val explicit: Boolean,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("uri", uri)
        put("title", title)
        put("artists", artists)
        put("artist_uri", artistUri ?: JSONObject.NULL)
        put("album_name", albumName ?: JSONObject.NULL)
        put("album_uri", albumUri ?: JSONObject.NULL)
        put("duration_ms", durationMs)
        put("art_url", artUrl ?: JSONObject.NULL)
        put("color", color ?: JSONObject.NULL)
        put("playable", playable)
        put("explicit", explicit)
    }

    companion object {
        fun fromJson(o: JSONObject) = Track(
            uri = o.optString("uri"),
            title = o.optString("title"),
            artists = o.optString("artists"),
            artistUri = o.optStringOrNull("artist_uri"),
            albumName = o.optStringOrNull("album_name"),
            albumUri = o.optStringOrNull("album_uri"),
            durationMs = o.optLong("duration_ms"),
            artUrl = o.optStringOrNull("art_url"),
            color = o.optIntOrNull("color"),
            playable = o.optBoolean("playable", true),
            explicit = o.optBoolean("explicit", false),
        )

        fun listFromJson(arr: JSONArray?): List<Track> =
            if (arr == null) emptyList()
            else (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
    }
}

@Immutable
data class Card(
    val uri: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val artUrl: String?,
    val color: Int?,
    val round: Boolean,
    val track: Track?,
) {
    companion object {
        fun fromJson(o: JSONObject) = Card(
            uri = o.optString("uri"),
            kind = o.optString("kind"),
            title = o.optString("title"),
            subtitle = o.optString("subtitle"),
            artUrl = o.optStringOrNull("art_url"),
            color = o.optIntOrNull("color"),
            round = o.optBoolean("round", false),
            track = o.optJSONObject("track")?.let(Track::fromJson),
        )

        fun listFromJson(arr: JSONArray?): List<Card> =
            if (arr == null) emptyList()
            else (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
    }
}

@Immutable
data class HomeChip(val id: String, val label: String)

@Immutable
data class HomeSection(
    val title: String,
    val subtitle: String,
    val uri: String,
    val recent: Boolean,
    val cards: List<Card>,
)

@Immutable
data class HomeData(
    val greeting: String,
    val chips: List<HomeChip>,
    val sections: List<HomeSection>,
) {
    companion object {
        fun fromJson(o: JSONObject): HomeData {
            val chipsArr = o.optJSONArray("chips") ?: JSONArray()
            val chips = (0 until chipsArr.length()).map {
                val c = chipsArr.getJSONObject(it)
                HomeChip(c.optString("id"), c.optString("label"))
            }
            val secArr = o.optJSONArray("sections") ?: JSONArray()
            val sections = (0 until secArr.length()).map {
                val s = secArr.getJSONObject(it)
                HomeSection(
                    title = s.optString("title"),
                    subtitle = s.optString("subtitle"),
                    uri = s.optString("uri"),
                    recent = s.optBoolean("recent"),
                    cards = Card.listFromJson(s.optJSONArray("cards")),
                )
            }
            return HomeData(
                greeting = o.optString("greeting"),
                chips = chips,
                sections = sections,
            )
        }
    }
}

@Immutable
data class SearchData(
    val query: String,
    val tracks: List<Track>,
    val albums: List<Card>,
    val artists: List<Card>,
    val playlists: List<Card>,
) {
    companion object {
        fun fromJson(o: JSONObject) = SearchData(
            query = o.optString("query"),
            tracks = Track.listFromJson(o.optJSONArray("tracks")),
            albums = Card.listFromJson(o.optJSONArray("albums")),
            artists = Card.listFromJson(o.optJSONArray("artists")),
            playlists = Card.listFromJson(o.optJSONArray("playlists")),
        )
    }
}

@Immutable
data class LibraryItem(
    val uri: String,
    val kind: String,
    val name: String,
    val subtitle: String,
    val artUrl: String?,
    val color: Int?,
    val pinned: Boolean,
    val count: Long?,
) {
    companion object {
        fun fromJson(o: JSONObject) = LibraryItem(
            uri = o.optString("uri"),
            kind = o.optString("kind"),
            name = o.optString("name"),
            subtitle = o.optString("subtitle"),
            artUrl = o.optStringOrNull("art_url"),
            color = o.optIntOrNull("color"),
            pinned = o.optBoolean("pinned", false),
            count = o.optLongOrNull("count"),
        )
    }
}

@Immutable
data class PlaylistPage(
    val uri: String,
    val title: String,
    val description: String,
    val owner: String,
    val artUrl: String?,
    val color: Int?,
    val totalTracks: Long,
    val tracks: List<Track>,
) {
    companion object {
        fun fromJson(o: JSONObject) = PlaylistPage(
            uri = o.optString("uri"),
            title = o.optString("title"),
            description = o.optString("description"),
            owner = o.optString("owner"),
            artUrl = o.optStringOrNull("art_url"),
            color = o.optIntOrNull("color"),
            totalTracks = o.optLong("total_tracks"),
            tracks = Track.listFromJson(o.optJSONArray("tracks")),
        )
    }
}

@Immutable
data class AlbumPage(
    val uri: String,
    val title: String,
    val artists: String,
    val year: String,
    val albumType: String,
    val artUrl: String?,
    val color: Int?,
    val tracks: List<Track>,
) {
    companion object {
        fun fromJson(o: JSONObject) = AlbumPage(
            uri = o.optString("uri"),
            title = o.optString("title"),
            artists = o.optString("artists"),
            year = o.optString("year"),
            albumType = o.optString("album_type"),
            artUrl = o.optStringOrNull("art_url"),
            color = o.optIntOrNull("color"),
            tracks = Track.listFromJson(o.optJSONArray("tracks")),
        )
    }
}

@Immutable
data class ArtistPage(
    val uri: String,
    val name: String,
    val bio: String,
    val monthlyListeners: Long,
    val followers: Long,
    val verified: Boolean,
    val artUrl: String?,
    val headerUrl: String?,
    val color: Int?,
    val topTracks: List<Track>,
    val albums: List<Card>,
    val singles: List<Card>,
) {
    companion object {
        fun fromJson(o: JSONObject) = ArtistPage(
            uri = o.optString("uri"),
            name = o.optString("name"),
            bio = o.optString("bio"),
            monthlyListeners = o.optLong("monthly_listeners"),
            followers = o.optLong("followers"),
            verified = o.optBoolean("verified", false),
            artUrl = o.optStringOrNull("art_url"),
            headerUrl = o.optStringOrNull("header_url"),
            color = o.optIntOrNull("color"),
            topTracks = Track.listFromJson(o.optJSONArray("top_tracks")),
            albums = Card.listFromJson(o.optJSONArray("albums")),
            singles = Card.listFromJson(o.optJSONArray("singles")),
        )
    }
}

@Immutable
data class LyricSyllable(val start: Int, val startMs: Long, val endMs: Long?)

@Immutable
data class LyricRuby(val start: Int, val end: Int, val text: String)

@Immutable
data class LyricLine(
    val startMs: Long,
    val endMs: Long?,
    val words: String,
    val syllables: List<LyricSyllable> = emptyList(),
    val ruby: List<LyricRuby> = emptyList(),
    val roman: String = "",
)

@Immutable
data class LyricsData(
    val syncType: String,
    val provider: String?,
    val isRtl: Boolean,
    val hasSyllables: Boolean = false,
    val hasFurigana: Boolean = false,
    val hasRoman: Boolean = false,
    val lines: List<LyricLine>,
) {
    companion object {
        fun fromJson(o: JSONObject): LyricsData {
            val arr = o.optJSONArray("lines") ?: JSONArray()
            val lines = (0 until arr.length()).map {
                val l = arr.getJSONObject(it)
                val sylArr = l.optJSONArray("syllables") ?: JSONArray()
                val syllables = (0 until sylArr.length()).map { sIdx ->
                    val s = sylArr.getJSONObject(sIdx)
                    LyricSyllable(s.optInt("start"), s.optLong("start_ms"), s.optLongOrNull("end_ms"))
                }
                val rubyArr = l.optJSONArray("ruby") ?: JSONArray()
                val ruby = (0 until rubyArr.length()).map { rIdx ->
                    val r = rubyArr.getJSONObject(rIdx)
                    LyricRuby(r.optInt("start"), r.optInt("end"), r.optString("text"))
                }
                LyricLine(
                    startMs = l.optLong("start_ms"),
                    endMs = l.optLongOrNull("end_ms"),
                    words = l.optString("words"),
                    syllables = syllables,
                    ruby = ruby,
                    roman = l.optString("roman", ""),
                )
            }
            return LyricsData(
                syncType = o.optString("sync_type"),
                provider = o.optStringOrNull("provider"),
                isRtl = o.optBoolean("is_rtl", false),
                hasSyllables = o.optBoolean("has_syllables", false),
                hasFurigana = o.optBoolean("has_furigana", false),
                hasRoman = o.optBoolean("has_roman", false),
                lines = lines,
            )
        }
    }
}

@Immutable
data class UpcomingItem(val source: String, val track: Track)

@Immutable
data class PlayerSnapshot(
    val signedIn: Boolean,
    val nowPlaying: Track?,
    val contextUri: String,
    val contextLabel: String,
    val isPlaying: Boolean,
    val isOn: Boolean,
    val paused: Boolean,
    val audioLoading: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val volume: Float,
    val shuffle: Boolean,
    val smartShuffle: Boolean = false,
    val autoAdvance: Boolean = true,
    val autoplay: Boolean = true,
    val repeat: String,
    val pace: Float = 1f,
    val abAMs: Long? = null,
    val abBMs: Long? = null,
    val formatLabel: String,
    val sampleRate: Int,
    val error: String?,
    val notice: String?,
    val upcoming: List<UpcomingItem>,
    val isRemote: Boolean = false,
    val remoteDeviceName: String? = null,
) {
    companion object {
        fun empty() = PlayerSnapshot(
            signedIn = false,
            nowPlaying = null,
            contextUri = "",
            contextLabel = "",
            isPlaying = false,
            isOn = false,
            paused = false,
            audioLoading = false,
            positionMs = 0,
            durationMs = 0,
            volume = 1f,
            shuffle = false,
            smartShuffle = false,
            autoAdvance = true,
            autoplay = true,
            repeat = "off",
            pace = 1f,
            abAMs = null,
            abBMs = null,
            formatLabel = "",
            sampleRate = 0,
            error = null,
            notice = null,
            upcoming = emptyList(),
            isRemote = false,
            remoteDeviceName = null,
        )

        fun fromJson(o: JSONObject): PlayerSnapshot {
            val upArr = o.optJSONArray("upcoming") ?: JSONArray()
            val upcoming = (0 until upArr.length()).map {
                val u = upArr.getJSONObject(it)
                UpcomingItem(
                    source = u.optString("source"),
                    track = Track.fromJson(u.getJSONObject("track")),
                )
            }
            return PlayerSnapshot(
                signedIn = o.optBoolean("signed_in"),
                nowPlaying = o.optJSONObject("now_playing")?.let(Track::fromJson),
                contextUri = o.optString("context_uri"),
                contextLabel = o.optString("context_label"),
                isPlaying = o.optBoolean("is_playing"),
                isOn = o.optBoolean("is_on"),
                paused = o.optBoolean("paused"),
                audioLoading = o.optBoolean("audio_loading"),
                positionMs = o.optLong("position_ms"),
                durationMs = o.optLong("duration_ms"),
                volume = o.optDouble("volume", 1.0).toFloat(),
                shuffle = o.optBoolean("shuffle"),
                smartShuffle = o.optBoolean("smart_shuffle", false),
                autoAdvance = o.optBoolean("auto_advance", true),
                autoplay = o.optBoolean("autoplay", true),
                repeat = o.optString("repeat", "off"),
                pace = o.optDouble("pace", 1.0).toFloat(),
                abAMs = o.optLongOrNull("ab_a_ms"),
                abBMs = o.optLongOrNull("ab_b_ms"),
                formatLabel = o.optString("format_label"),
                sampleRate = o.optInt("sample_rate"),
                error = o.optStringOrNull("error"),
                notice = o.optStringOrNull("notice"),
                upcoming = upcoming,
                isRemote = o.optBoolean("is_remote", false),
                remoteDeviceName = o.optStringOrNull("remote_device_name"),
            )
        }
    }
}

object EqConstants {
    // Matches `rustify_audio::eq::BASIC` and `PRO_FREQ` exactly.
    val BASIC_INDICES = listOf(1, 3, 5, 7, 8, 11)
    val BASIC_LABELS = listOf("60 Hz", "150 Hz", "400 Hz", "1 kHz", "2.4 kHz", "15 kHz")
    val PRO_LABELS = listOf(
        "30 Hz", "60 Hz", "95 Hz", "150 Hz", "250 Hz", "400 Hz",
        "630 Hz", "1 kHz", "2.4 kHz", "4.8 kHz", "8 kHz", "15 kHz",
    )
    const val MAX_DB = 6f

    // Exact 22 desktop presets from `crates/rustify/src/model.rs::EQ_PRESETS`.
    val PRESETS: List<Pair<String, List<Float>>> = listOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f),
        "Acoustic" to listOf(4f, 3f, 1f, 1.5f, 2.5f, 2f),
        "Bass Booster" to listOf(5f, 4f, 3f, 1f, 0f, 0f),
        "Bass Reducer" to listOf(-3f, -3f, -1f, 0f, 0f, 0f),
        "Classical" to listOf(4f, 3f, 0f, 0f, 0f, 3f),
        "Dance" to listOf(5f, 3f, 0f, 1f, 3f, 4f),
        "Deep" to listOf(4f, 2f, 0f, 1f, 3f, 2f),
        "Electronic" to listOf(4f, 2f, 0f, 0f, 3f, 5f),
        "Hip-Hop" to listOf(5f, 3f, 0f, 1f, 2f, 1f),
        "Jazz" to listOf(3f, 1f, 0f, 1f, 2f, 3f),
        "Latin" to listOf(3f, 0f, 0f, 1f, 3f, 4f),
        "Loudness" to listOf(5f, 3f, 0f, 0f, 3f, 4f),
        "Lounge" to listOf(3f, 0f, 0f, 0f, 2f, 3f),
        "Piano" to listOf(3f, 1f, 0f, 1f, 2f, 3f),
        "Pop" to listOf(-1f, -1f, 2f, 3f, 2f, 0f),
        "R&B" to listOf(4f, 2f, 0f, 1f, 2f, 1f),
        "Rock" to listOf(4f, 2f, 0f, 1f, 3f, 4f),
        "Small Speakers" to listOf(4f, 2f, 0f, -1f, -2f, -2f),
        "Spoken Word" to listOf(-2f, -1f, 0f, 2f, 3f, 1f),
        "Treble Booster" to listOf(0f, 0f, 0f, 1f, 3f, 5f),
        "Treble Reducer" to listOf(0f, 0f, 0f, -2f, -3f, -3f),
        "Vocal Booster" to listOf(-1f, -2f, 0f, 3f, 3f, 2f),
    )

    val EFFECTS: List<Pair<String, String>> = listOf(
        "none" to "None",
        "underwater" to "Underwater",
        "underwater_wave" to "Underwater Wave",
        "lo_fi" to "Lo-Fi",
        "telephone" to "Telephone",
        "echo" to "Echo",
        "chorus" to "Chorus",
        "reverb" to "Reverb",
    )

    fun expandBasicTo12(basic6: List<Float>): List<Float> {
        val out = MutableList(12) { 0f }
        BASIC_INDICES.forEachIndexed { idx, bandIdx ->
            out[bandIdx] = basic6.getOrElse(idx) { 0f }.coerceIn(-MAX_DB, MAX_DB)
        }
        return out
    }
}

@Immutable
data class ConnectDevice(
    val id: String,
    val name: String,
    val kind: String,
    val isActive: Boolean,
    val isSelf: Boolean,
    val canTransfer: Boolean,
    val volume: Float,
) {
    companion object {
        fun fromJson(o: JSONObject) = ConnectDevice(
            id = o.optString("id"),
            name = o.optString("name"),
            kind = o.optString("kind", "other"),
            isActive = o.optBoolean("is_active", false),
            isSelf = o.optBoolean("is_self", false),
            canTransfer = o.optBoolean("can_transfer", true),
            volume = o.optDouble("volume", 1.0).toFloat(),
        )
    }
}

@Immutable
data class ConnectState(
    val enabled: Boolean = true,
    val privateSession: Boolean = false,
    val connected: Boolean = false,
    val status: String = "Connecting…",
    val localDeviceId: String = "",
    val activeDeviceId: String = "",
    val devices: List<ConnectDevice> = emptyList(),
) {
    companion object {
        fun fromJson(o: JSONObject): ConnectState {
            val arr = o.optJSONArray("devices") ?: JSONArray()
            val list = (0 until arr.length()).map { ConnectDevice.fromJson(arr.getJSONObject(it)) }
            return ConnectState(
                enabled = o.optBoolean("enabled", true),
                privateSession = o.optBoolean("private_session", false),
                connected = o.optBoolean("connected", false),
                status = o.optString("status", ""),
                localDeviceId = o.optString("local_device_id", ""),
                activeDeviceId = o.optString("active_device_id", ""),
                devices = list,
            )
        }
    }
}

@Immutable
data class SavedEqPreset(
    val name: String,
    val pro: Boolean = false,
    val gains: List<Float> = List(12) { 0f },
    val autoPreamp: Boolean = true,
    val preampDb: Float = 0f,
    val effect: String = "none",
) {
    companion object {
        fun fromJson(o: JSONObject): SavedEqPreset {
            val arr = o.optJSONArray("gains") ?: JSONArray()
            val raw = (0 until arr.length()).map { arr.optDouble(it, 0.0).toFloat() }
            val gains = when (raw.size) {
                12 -> raw
                6 -> EqConstants.expandBasicTo12(raw)
                else -> List(12) { raw.getOrElse(it) { 0f } }
            }
            return SavedEqPreset(
                name = o.optString("name", "Custom"),
                pro = o.optBoolean("pro", false),
                gains = gains,
                autoPreamp = o.optBoolean("auto_preamp", true),
                preampDb = o.optDouble("preamp_db", 0.0).toFloat(),
                effect = o.optString("effect", "none"),
            )
        }
    }
}

@Immutable
data class AudioSettings(
    val quality: String = "auto",
    val normalize: Boolean = true,
    val volumeLevel: String = "normal",
    val eqEnabled: Boolean = false,
    val eqPro: Boolean = false,
    val eqGains: List<Float> = List(12) { 0f },
    val eqAutoPreamp: Boolean = true,
    val eqPreampDb: Float = 0f,
    val eqEffect: String = "none",
    val eqPreset: String = "Flat",
    val savedPresets: List<SavedEqPreset> = emptyList(),
) {
    companion object {
        fun fromJson(o: JSONObject): AudioSettings {
            val arr = o.optJSONArray("eq_gains") ?: JSONArray()
            val raw = (0 until arr.length()).map { arr.optDouble(it, 0.0).toFloat() }
            val gains = when (raw.size) {
                12 -> raw
                6 -> EqConstants.expandBasicTo12(raw)
                else -> List(12) { raw.getOrElse(it) { 0f } }
            }
            val savedArr = o.optJSONArray("saved_presets") ?: JSONArray()
            val saved = (0 until savedArr.length()).map { SavedEqPreset.fromJson(savedArr.getJSONObject(it)) }
            return AudioSettings(
                quality = o.optString("quality", "auto"),
                normalize = o.optBoolean("normalize", true),
                volumeLevel = o.optString("volume_level", "normal"),
                eqEnabled = o.optBoolean("eq_enabled", false),
                eqPro = o.optBoolean("eq_pro", false),
                eqGains = gains,
                eqAutoPreamp = o.optBoolean("eq_auto_preamp", true),
                eqPreampDb = o.optDouble("eq_preamp_db", 0.0).toFloat(),
                eqEffect = o.optString("eq_effect", "none"),
                eqPreset = o.optString("eq_preset", "Flat"),
                savedPresets = saved,
            )
        }
    }
}

@Immutable
data class ColorThemeData(
    val id: String,
    val name: String,
    val author: String,
    val description: String,
    val bgTop: Long,
    val bgBottom: Long,
    val bgGlow: Long,
    val accent: Long,
    val text: Long,
    val muted: Long,
    val faint: Long,
    val ink: Long,
    val surfaceBg: Long,
    val surfaceBorder: Long,
    val playBg: Long,
    val playColor: Long,
    val buttonBg: Long,
    val buttonActiveBg: Long,
    val buttonActiveColor: Long,
    val glassTint: Float,
    val wallpaperOpacity: Float,
) {
    companion object {
        fun default() = ColorThemeData(
            id = "default",
            name = "Default",
            author = "Spotify",
            description = "Classic dark Spotify palette.",
            bgTop = 0xFF121212L,
            bgBottom = 0xFF000000L,
            bgGlow = 0x261ED760L,
            accent = 0xFF1ED760L,
            text = 0xFFFFFFFFL,
            muted = 0xFFB3B3B3L,
            faint = 0xFF7C7C7CL,
            ink = 0xFF000000L,
            surfaceBg = 0xFF1F1F1FL,
            surfaceBorder = 0x1AFFFFFFL,
            playBg = 0xFF1ED760L,
            playColor = 0xFF000000L,
            buttonBg = 0xFF2A2A2AL,
            buttonActiveBg = 0xFFFFFFFFL,
            buttonActiveColor = 0xFF000000L,
            glassTint = 0.22f,
            wallpaperOpacity = 0f,
        )

        fun fromJson(o: JSONObject) = ColorThemeData(
            id = o.optString("id", "default"),
            name = o.optString("name", "Default"),
            author = o.optString("author", ""),
            description = o.optString("description", ""),
            bgTop = o.optLong("bg_top", 0xFF121212L) and 0xFFFFFFFFL,
            bgBottom = o.optLong("bg_bottom", 0xFF000000L) and 0xFFFFFFFFL,
            bgGlow = o.optLong("bg_glow", 0x261ED760L) and 0xFFFFFFFFL,
            accent = o.optLong("accent", 0xFF1ED760L) and 0xFFFFFFFFL,
            text = o.optLong("text", 0xFFFFFFFFL) and 0xFFFFFFFFL,
            muted = o.optLong("muted", 0xFFB3B3B3L) and 0xFFFFFFFFL,
            faint = o.optLong("faint", 0xFF7C7C7CL) and 0xFFFFFFFFL,
            ink = o.optLong("ink", 0xFF000000L) and 0xFFFFFFFFL,
            surfaceBg = o.optLong("surface_bg", 0xFF1F1F1FL) and 0xFFFFFFFFL,
            surfaceBorder = o.optLong("surface_border", 0x1AFFFFFFL) and 0xFFFFFFFFL,
            playBg = o.optLong("play_bg", 0xFF1ED760L) and 0xFFFFFFFFL,
            playColor = o.optLong("play_color", 0xFF000000L) and 0xFFFFFFFFL,
            buttonBg = o.optLong("button_bg", 0xFF2A2A2AL) and 0xFFFFFFFFL,
            buttonActiveBg = o.optLong("button_active_bg", 0xFFFFFFFFL) and 0xFFFFFFFFL,
            buttonActiveColor = o.optLong("button_active_color", 0xFF000000L) and 0xFFFFFFFFL,
            glassTint = o.optDouble("glass_tint", 0.22).toFloat(),
            wallpaperOpacity = o.optDouble("wallpaper_opacity", 0.0).toFloat(),
        )
    }
}

@Immutable
data class BrowseCard(
    val uri: String,
    val title: String,
    val color: Int,
    val artUrl: String?,
) {
    companion object {
        fun fromJson(o: JSONObject) = BrowseCard(
            uri = o.optString("uri"),
            title = o.optString("title"),
            color = o.optInt("color", 0x282828),
            artUrl = o.optStringOrNull("art_url"),
        )
    }
}

@Immutable
data class GenrePage(
    val title: String,
    val subtitle: String,
    val color: Int?,
    val tiles: List<BrowseCard>,
    val sections: List<HomeSection>,
) {
    companion object {
        fun fromJson(o: JSONObject): GenrePage {
            val tArr = o.optJSONArray("tiles") ?: JSONArray()
            val tiles = (0 until tArr.length()).map { BrowseCard.fromJson(tArr.getJSONObject(it)) }
            val sArr = o.optJSONArray("sections") ?: JSONArray()
            val sections = (0 until sArr.length()).map {
                val s = sArr.getJSONObject(it)
                HomeSection(
                    title = s.optString("title"),
                    subtitle = s.optString("subtitle"),
                    uri = s.optString("uri"),
                    recent = s.optBoolean("recent"),
                    cards = Card.listFromJson(s.optJSONArray("cards")),
                )
            }
            return GenrePage(
                title = o.optString("title"),
                subtitle = o.optString("subtitle"),
                color = o.optIntOrNull("color"),
                tiles = tiles,
                sections = sections,
            )
        }
    }
}

@Immutable
data class RecentItem(
    val uri: String,
    val kind: String,
    val title: String,
    val subtitle: String,
    val artUrl: String?,
    val color: Int?,
    val addedAt: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("uri", uri)
        put("kind", kind)
        put("title", title)
        put("subtitle", subtitle)
        if (artUrl != null) put("art_url", artUrl)
        if (color != null) put("color", color)
        put("added_at", addedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = RecentItem(
            uri = o.optString("uri"),
            kind = o.optString("kind"),
            title = o.optString("title"),
            subtitle = o.optString("subtitle"),
            artUrl = o.optStringOrNull("art_url"),
            color = o.optIntOrNull("color"),
            addedAt = o.optString("added_at"),
        )
    }
}

@Immutable
data class WhatsNewItem(val card: Card, val date: String) {
    companion object {
        fun fromJson(o: JSONObject) = WhatsNewItem(
            card = Card.fromJson(o.getJSONObject("card")),
            date = o.optString("date"),
        )
    }
}

@Immutable
data class Episode(
    val uri: String,
    val name: String,
    val showUri: String,
    val showName: String,
    val description: String,
    val durationMs: Long,
    val releaseDate: String,
    val artUrl: String?,
    val playedMs: Long,
    val finished: Boolean,
    val track: Track,
) {
    companion object {
        fun fromJson(o: JSONObject) = Episode(
            uri = o.optString("uri"),
            name = o.optString("name"),
            showUri = o.optString("show_uri"),
            showName = o.optString("show_name"),
            description = o.optString("description"),
            durationMs = o.optLong("duration_ms"),
            releaseDate = o.optString("release_date"),
            artUrl = o.optStringOrNull("art_url"),
            playedMs = o.optLong("played_ms"),
            finished = o.optBoolean("finished"),
            track = Track.fromJson(o.getJSONObject("track")),
        )
    }
}

@Immutable
data class ShowPage(
    val uri: String,
    val name: String,
    val publisher: String,
    val description: String,
    val artUrl: String?,
    val color: Int?,
    val totalEpisodes: Long,
    val episodes: List<Episode>,
) {
    companion object {
        fun fromJson(o: JSONObject): ShowPage {
            val arr = o.optJSONArray("episodes") ?: JSONArray()
            val eps = (0 until arr.length()).map { Episode.fromJson(arr.getJSONObject(it)) }
            return ShowPage(
                uri = o.optString("uri"),
                name = o.optString("name"),
                publisher = o.optString("publisher"),
                description = o.optString("description"),
                artUrl = o.optStringOrNull("art_url"),
                color = o.optIntOrNull("color"),
                totalEpisodes = o.optLong("total_episodes"),
                episodes = eps,
            )
        }
    }
}

@Immutable
data class TrackTempo(
    val uri: String = "",
    val bpm: Float = 0f,
    val key: String = "",
    val color: Int? = null,
) {
    companion object {
        fun fromJson(o: JSONObject) = TrackTempo(
            uri = o.optString("uri"),
            bpm = o.optDouble("bpm", 0.0).toFloat(),
            key = o.optString("key"),
            color = o.optIntOrNull("color"),
        )
    }
}

@Immutable
data class PlaybackExtras(
    val smartShuffle: Boolean = false,
    val autoAdvance: Boolean = true,
    val autoplay: Boolean = true,
    val transposeAll: Int = 0,
    val transposeSong: Int = 0,
    val paceUnit: String = "bpm",
    val paceAll: Float = 1f,
    val paceAllBpm: Float? = null,
    val paceSong: Float = 1f,
    val vinyl: Boolean = true,
    val podcastPace: Float = 1f,
    val mixEnabled: Boolean = false,
    val mixPreset: String = "Blend",
    val mixBars: Int = 4,
    val mixFx: String = "none",
    val mixLoop: String = "none",
    val downloadQuality: String = "auto",
) {
    companion object {
        fun fromJson(o: JSONObject) = PlaybackExtras(
            smartShuffle = o.optBoolean("smart_shuffle", false),
            autoAdvance = o.optBoolean("auto_advance", true),
            autoplay = o.optBoolean("autoplay", true),
            transposeAll = o.optInt("transpose_all", 0),
            transposeSong = o.optInt("transpose_song", 0),
            paceUnit = o.optString("pace_unit", "bpm"),
            paceAll = o.optDouble("pace_all", 1.0).toFloat(),
            paceAllBpm = if (o.isNull("pace_all_bpm") || !o.has("pace_all_bpm")) null else o.optDouble("pace_all_bpm").toFloat(),
            paceSong = o.optDouble("pace_song", 1.0).toFloat(),
            vinyl = o.optBoolean("vinyl", true),
            podcastPace = o.optDouble("podcast_pace", 1.0).toFloat(),
            mixEnabled = o.optBoolean("mix_enabled", false),
            mixPreset = o.optString("mix_preset", "Blend"),
            mixBars = o.optInt("mix_bars", 4),
            mixFx = o.optString("mix_fx", "none"),
            mixLoop = o.optString("mix_loop", "none"),
            downloadQuality = o.optString("download_quality", "auto"),
        )
    }
}

@Immutable
data class StorageInfo(
    val cacheBytes: Long = 0L,
    val cacheLimitMb: Long = 512L,
    val downloadedCount: Int = 0,
    val downloadedUris: List<String> = emptyList(),
) {
    companion object {
        fun fromJson(o: JSONObject): StorageInfo {
            val arr = o.optJSONArray("downloaded_uris") ?: JSONArray()
            val uris = (0 until arr.length()).map { arr.optString(it) }
            return StorageInfo(
                cacheBytes = o.optLong("cache_bytes", 0L),
                cacheLimitMb = o.optLong("cache_limit_mb", 512L),
                downloadedCount = o.optInt("downloaded_count", 0),
                downloadedUris = uris,
            )
        }
    }
}

@Immutable
data class DownloadProgress(
    val active: Boolean = false,
    val uri: String = "",
    val title: String = "",
    val done: Int = 0,
    val total: Int = 0,
    val error: String? = null,
) {
    companion object {
        fun fromJson(o: JSONObject) = DownloadProgress(
            active = o.optBoolean("active", false),
            uri = o.optString("uri"),
            title = o.optString("title"),
            done = o.optInt("done", 0),
            total = o.optInt("total", 0),
            error = o.optStringOrNull("error"),
        )
    }
}

@Immutable
data class ProxyConfig(
    val mode: String = "auto",
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
) {
    companion object {
        fun fromJson(o: JSONObject) = ProxyConfig(
            mode = o.optString("mode", "auto"),
            host = o.optString("host"),
            port = o.optInt("port", 0),
            username = o.optString("username"),
            password = o.optString("password"),
        )
    }
}
