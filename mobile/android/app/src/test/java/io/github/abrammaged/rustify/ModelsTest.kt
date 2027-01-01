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
}
