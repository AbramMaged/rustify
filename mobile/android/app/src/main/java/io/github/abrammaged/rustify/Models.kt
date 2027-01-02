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
data class LyricLine(val startMs: Long, val endMs: Long?, val words: String)

@Immutable
data class LyricsData(
    val syncType: String,
    val provider: String?,
    val isRtl: Boolean,
    val lines: List<LyricLine>,
) {
    companion object {
        fun fromJson(o: JSONObject): LyricsData {
            val arr = o.optJSONArray("lines") ?: JSONArray()
            val lines = (0 until arr.length()).map {
                val l = arr.getJSONObject(it)
                LyricLine(
                    startMs = l.optLong("start_ms"),
                    endMs = l.optLongOrNull("end_ms"),
                    words = l.optString("words"),
                )
            }
            return LyricsData(
                syncType = o.optString("sync_type"),
                provider = o.optStringOrNull("provider"),
                isRtl = o.optBoolean("is_rtl", false),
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
    val repeat: String,
    val formatLabel: String,
    val sampleRate: Int,
    val error: String?,
    val notice: String?,
    val upcoming: List<UpcomingItem>,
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
            repeat = "off",
            formatLabel = "",
            sampleRate = 0,
            error = null,
            notice = null,
            upcoming = emptyList(),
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
                repeat = o.optString("repeat", "off"),
                formatLabel = o.optString("format_label"),
                sampleRate = o.optInt("sample_rate"),
                error = o.optStringOrNull("error"),
                notice = o.optStringOrNull("notice"),
                upcoming = upcoming,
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
            )
        }
    }
}
