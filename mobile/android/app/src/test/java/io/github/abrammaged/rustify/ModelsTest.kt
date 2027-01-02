package io.github.abrammaged.rustify

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
}
