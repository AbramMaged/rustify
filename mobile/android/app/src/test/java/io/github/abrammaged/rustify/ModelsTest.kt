package io.github.abrammaged.rustify

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    @Test
    fun playerSnapshotParsesRustJsonContract() {
        val sample = JSONObject(
            """
            {
              "signed_in": true,
              "now_playing": {
                "uri": "spotify:track:abc",
                "title": "Midnight City",
                "artists": "M83",
                "artist_uri": "spotify:artist:1",
                "album_name": "Hurry Up",
                "album_uri": "spotify:album:2",
                "duration_ms": 243000,
                "art_url": "https://i.scdn.co/image/123",
                "color": 112233,
                "playable": true,
                "explicit": false
              },
              "context_uri": "spotify:playlist:xyz",
              "context_label": "Favorites",
              "is_playing": true,
              "is_on": true,
              "paused": false,
              "audio_loading": false,
              "position_ms": 42000,
              "duration_ms": 243000,
              "volume": 0.8,
              "shuffle": true,
              "repeat": "context",
              "format_label": "OGG 320",
              "sample_rate": 44100,
              "error": null,
              "notice": null,
              "upcoming": [
                {
                  "source": "queue",
                  "track": {
                    "uri": "spotify:track:def",
                    "title": "Wait",
                    "artists": "M83",
                    "duration_ms": 343000,
                    "playable": true,
                    "explicit": false
                  }
                }
              ]
            }
            """.trimIndent()
        )
        val snap = PlayerSnapshot.fromJson(sample)
        assertTrue(snap.signedIn)
        assertTrue(snap.isPlaying)
        assertEquals("context", snap.repeat)
        assertEquals(42000L, snap.positionMs)
        assertEquals("OGG 320", snap.formatLabel)
        assertNotNull(snap.nowPlaying)
        assertEquals("Midnight City", snap.nowPlaying!!.title)
        assertFalse(snap.nowPlaying!!.explicit)
        assertEquals(1, snap.upcoming.size)
        assertEquals("queue", snap.upcoming[0].source)
        assertEquals("Wait", snap.upcoming[0].track.title)
    }

    @Test
    fun trackRoundTripPreservesFields() {
        val track = Track(
            uri = "spotify:track:1",
            title = "Track",
            artists = "Artist",
            artistUri = "spotify:artist:1",
            albumName = "Album",
            albumUri = "spotify:album:1",
            durationMs = 120000L,
            artUrl = "https://example.com/a.jpg",
            color = 0x112233,
            playable = true,
            explicit = true,
        )
        val parsed = Track.fromJson(track.toJson())
        assertEquals(track, parsed)
    }

    @Test
    fun audioSettingsParses12BandProEqAndNormalizeContract() {
        val sample = JSONObject(
            """
            {
              "quality": "lossless",
              "normalize": true,
              "volume_level": "loud",
              "eq_enabled": true,
              "eq_pro": true,
              "eq_gains": [0, 4, 0, 2, 0, 0, 0, 1, 3, 0, 0, 2],
              "eq_auto_preamp": true,
              "eq_preamp_db": -3.2,
              "eq_effect": "reverb",
              "eq_preset": "Deep"
            }
            """.trimIndent()
        )
        val settings = AudioSettings.fromJson(sample)
        assertEquals("lossless", settings.quality)
        assertTrue(settings.normalize)
        assertEquals("loud", settings.volumeLevel)
        assertTrue(settings.eqEnabled)
        assertTrue(settings.eqPro)
        assertEquals(12, settings.eqGains.size)
        assertEquals(4f, settings.eqGains[1], 0.001f)
        assertEquals(2f, settings.eqGains[11], 0.001f)
        assertEquals("reverb", settings.eqEffect)
        assertEquals("Deep", settings.eqPreset)
        assertEquals(-3.2f, settings.eqPreampDb, 0.001f)

        val expanded = EqConstants.expandBasicTo12(listOf(4f, 2f, 0f, 1f, 3f, 2f))
        assertEquals(12, expanded.size)
        assertEquals(4f, expanded[EqConstants.BASIC_INDICES[0]], 0.001f)
        assertEquals(2f, expanded[EqConstants.BASIC_INDICES[5]], 0.001f)
        assertEquals(0f, expanded[0], 0.001f)
    }

    @Test
    fun connectStateParsesDevicesAndSyncStatus() {
        val sample = JSONObject(
            """
            {
              "enabled": true,
              "private_session": false,
              "connected": true,
              "status": "Connected · Syncing with Spotify",
              "local_device_id": "phone-1",
              "active_device_id": "phone-1",
              "devices": [
                {
                  "id": "phone-1",
                  "name": "Rustify (Pixel 8)",
                  "kind": "smartphone",
                  "is_active": true,
                  "is_self": true,
                  "can_transfer": true,
                  "volume": 0.85
                },
                {
                  "id": "pc-2",
                  "name": "DESKTOP-PC",
                  "kind": "computer",
                  "is_active": false,
                  "is_self": false,
                  "can_transfer": true,
                  "volume": 0.5
                }
              ]
            }
            """.trimIndent()
        )
        val state = ConnectState.fromJson(sample)
        assertTrue(state.enabled)
        assertFalse(state.privateSession)
        assertTrue(state.connected)
        assertEquals("phone-1", state.localDeviceId)
        assertEquals(2, state.devices.size)
        assertTrue(state.devices[0].isSelf)
        assertEquals("computer", state.devices[1].kind)
    }

    @Test
    fun colorThemeAndPlaybackExtrasParseRustJsonContract() {
        val themeJson = JSONObject(
            """
            {
              "id": "rose_pine",
              "name": "Rosé Pine",
              "author": "",
              "description": "Soft rose dark palette",
              "bg_top": 4280229172,
              "bg_bottom": 4279834919,
              "bg_glow": 652979642,
              "accent": 4293640122,
              "text": 4292926708,
              "muted": 4287662762,
              "faint": 4285426310,
              "ink": 4279834919,
              "surface_bg": 4280690234,
              "surface_border": 452984831,
              "play_bg": 4293640122,
              "play_color": 4279834919,
              "button_bg": 4281413194,
              "button_active_bg": 4293640122,
              "button_active_color": 4279834919,
              "glass_tint": 0.35,
              "wallpaper_opacity": 0.1
            }
            """.trimIndent()
        )
        val theme = ColorThemeData.fromJson(themeJson)
        assertEquals("rose_pine", theme.id)
        assertEquals("Rosé Pine", theme.name)
        assertEquals(0.35f, theme.glassTint, 0.001f)

        val extrasJson = JSONObject(
            """
            {
              "smart_shuffle": true,
              "auto_advance": true,
              "autoplay": false,
              "transpose_all": -2,
              "transpose_song": 3,
              "pace_unit": "bpm",
              "pace_all": 1.1,
              "pace_all_bpm": 124.0,
              "pace_song": 0.95,
              "vinyl": true,
              "podcast_pace": 1.5,
              "mix_enabled": true,
              "mix_preset": "Wave",
              "mix_bars": 8,
              "mix_fx": "reverb_center",
              "mix_loop": "beat2",
              "download_quality": "very_high"
            }
            """.trimIndent()
        )
        val extras = PlaybackExtras.fromJson(extrasJson)
        assertTrue(extras.smartShuffle)
        assertFalse(extras.autoplay)
        assertEquals(-2, extras.transposeAll)
        assertEquals(3, extras.transposeSong)
        assertEquals(124f, extras.paceAllBpm!!, 0.01f)
        assertTrue(extras.mixEnabled)
        assertEquals("Wave", extras.mixPreset)
        assertEquals(8, extras.mixBars)
        assertEquals("very_high", extras.downloadQuality)
    }

    @Test
    fun lyricsSyllablesFuriganaShowAndStorageParseCleanly() {
        val lyricsJson = JSONObject(
            """
            {
              "sync_type": "SYLLABLE_SYNCED",
              "provider": "Musixmatch",
              "is_rtl": false,
              "has_syllables": true,
              "has_furigana": true,
              "has_roman": true,
              "lines": [
                {
                  "start_ms": 1000,
                  "end_ms": 3000,
                  "words": "夢を見る",
                  "syllables": [{"start": 0, "start_ms": 1000, "end_ms": 1500}],
                  "ruby": [{"start": 0, "end": 1, "text": "ゆめ"}],
                  "roman": "yume wo miru"
                }
              ]
            }
            """.trimIndent()
        )
        val lyrics = LyricsData.fromJson(lyricsJson)
        assertTrue(lyrics.hasSyllables)
        assertTrue(lyrics.hasFurigana)
        assertTrue(lyrics.hasRoman)
        assertEquals("ゆめ", lyrics.lines[0].ruby[0].text)
        assertEquals("yume wo miru", lyrics.lines[0].roman)

        val storage = StorageInfo.fromJson(
            JSONObject("""{"cache_bytes": 52428800, "cache_limit_mb": 1024, "downloaded_count": 2, "downloaded_uris": ["spotify:album:1"]}""")
        )
        assertEquals(52428800L, storage.cacheBytes)
        assertEquals(1024L, storage.cacheLimitMb)
        assertEquals(1, storage.downloadedUris.size)

        val proxy = ProxyConfig.fromJson(
            JSONObject("""{"mode": "socks5", "host": "127.0.0.1", "port": 1080, "username": "u", "password": "p"}""")
        )
        assertEquals("socks5", proxy.mode)
        assertEquals(1080, proxy.port)

        val (keyName, camelot) = io.github.abrammaged.rustify.ui.KeyTheory.format("Am", 0)
        assertEquals("A minor", keyName)
        assertEquals("8A", camelot)
        val (upKey, upCamelot) = io.github.abrammaged.rustify.ui.KeyTheory.format("Am", 3)
        assertEquals("C minor", upKey)
        assertEquals("5A", upCamelot)

        // Spotify extended-metadata returns Camelot notation directly ("8A", "5B", "11A").
        val (cam8aName, cam8a) = io.github.abrammaged.rustify.ui.KeyTheory.format("8A", 0)
        assertEquals("A minor", cam8aName)
        assertEquals("8A", cam8a)
        val (cam5bName, cam5b) = io.github.abrammaged.rustify.ui.KeyTheory.format("5B", 0)
        assertEquals("E♭ major", cam5bName)
        assertEquals("5B", cam5b)
        val (cam11aShifted, cam1a) = io.github.abrammaged.rustify.ui.KeyTheory.format("11A", 2)
        assertEquals("G♯ minor", cam11aShifted)
        assertEquals("1A", cam1a)

        val remoteSnap = PlayerSnapshot.fromJson(
            JSONObject("""{"signed_in": true, "is_remote": true, "remote_device_name": "COMPUTA"}""")
        )
        assertTrue(remoteSnap.isRemote)
        assertEquals("COMPUTA", remoteSnap.remoteDeviceName)

        val savedEq = AudioSettings.fromJson(
            JSONObject(
                """{"eq_enabled": true, "eq_pro": true, "eq_gains": [0,5.5,0,2,0,0,0,1,3,0,0,2], "saved_presets": [{"name": "Headphones", "pro": true, "gains": [0,5.5,0,2,0,0,0,1,3,0,0,2], "auto_preamp": true, "preamp_db": 0, "effect": "none"}]}"""
            )
        )
        assertEquals(1, savedEq.savedPresets.size)
        assertEquals("Headphones", savedEq.savedPresets[0].name)
        assertEquals(5.5f, savedEq.savedPresets[0].gains[1], 0.001f)
    }

    @Test
    fun utf8SyllableSlicingLocaleSpeedAndKeyEdgeCasesWork() {
        // Japanese: 4 chars, 12 UTF-8 bytes ("夢"=3, "を"=3, "見"=3, "る"=3)
        val jpWords = "夢を見る"
        val jpSyls = listOf(
            LyricSyllable(start = 0, startMs = 0, endMs = 300),
            LyricSyllable(start = 3, startMs = 300, endMs = 600),
            LyricSyllable(start = 6, startMs = 600, endMs = 900),
            LyricSyllable(start = 9, startMs = 900, endMs = 1200),
        )
        val jpChunks = io.github.abrammaged.rustify.ui.sliceUtf8Syllables(jpWords, jpSyls)
        assertEquals(listOf("夢", "を", "見", "る"), jpChunks.map { it.first })

        // Curly apostrophe is 3 UTF-8 bytes ("Don’t " = 8 bytes before "stop")
        val enWords = "Don’t stop"
        val stopByte = "Don’t ".toByteArray(Charsets.UTF_8).size
        val enChunks = io.github.abrammaged.rustify.ui.sliceUtf8Syllables(
            enWords,
            listOf(LyricSyllable(0, 0, 500), LyricSyllable(stopByte, 500, 1000)),
        )
        assertEquals(listOf("Don’t ", "stop"), enChunks.map { it.first })

        // Leading text before first syllable is preserved
        val prefixChunks = io.github.abrammaged.rustify.ui.sliceUtf8Syllables(
            "Oh yeah",
            listOf(LyricSyllable(3, 200, 800)),
        )
        assertEquals(listOf("Oh ", "yeah"), prefixChunks.map { it.first })
        assertNull(prefixChunks[0].second)

        // Comma-decimal locale must still format speed labels with '.' and clean integers
        val prevLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals("1", io.github.abrammaged.rustify.ui.formatSpeedLabel(1.0f))
            assertEquals("1.25", io.github.abrammaged.rustify.ui.formatSpeedLabel(1.25f))
            assertEquals("1.5", io.github.abrammaged.rustify.ui.formatSpeedLabel(1.5f))
            assertEquals("2", io.github.abrammaged.rustify.ui.formatSpeedLabel(2.0f))
        } finally {
            java.util.Locale.setDefault(prevLocale)
        }

        // KeyTheory edge cases
        assertNull(io.github.abrammaged.rustify.ui.KeyTheory.parse("0A"))
        assertNull(io.github.abrammaged.rustify.ui.KeyTheory.parse("13B"))
        assertEquals(1, io.github.abrammaged.rustify.ui.KeyTheory.shortestDelta(11, 0))
        assertEquals(-1, io.github.abrammaged.rustify.ui.KeyTheory.shortestDelta(0, 11))
    }
}
