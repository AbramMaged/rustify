//! Android mobile bridge crate wrapping `rustify-core` and `rustify-player`.
//!
//! Keeps all Spotify protocol, caching, PlayPlay decryption, and playback state
//! inside Rustify's single `rustify_player::Player` engine while exposing a small
//! JSON command/snapshot interface for the Kotlin/Jetpack Compose Android app.

pub mod dto;
pub mod engine;
#[cfg(target_os = "android")]
mod android;

#[cfg(test)]
mod tests {
    use crate::dto::{quality_from_str, quality_to_str, PlayerSnapshotDto, TrackDto};
    use crate::engine::MobileEngine;
    use rustify_core::spclient::AudioQuality;
    use serde_json::Value;

    #[test]
    fn signed_out_snapshot_and_commands_fail_cleanly() {
        let engine = MobileEngine::new();
        let snap = engine.snapshot();
        assert!(!snap.signed_in);
        assert!(snap.now_playing.is_none());
        assert_eq!(snap.repeat, "off");

        let raw = engine.dispatch_json(r#"{"op":"toggle_pause"}"#);
        let parsed: Value = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed["ok"], false);
        assert!(parsed["error"].as_str().unwrap().contains("not signed in"));
    }

    #[test]
    fn invalid_command_returns_structured_error() {
        let engine = MobileEngine::new();
        let raw = engine.dispatch_json(r#"{"op":"does_not_exist"}"#);
        let parsed: Value = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed["ok"], false);
        assert!(parsed["error"].as_str().unwrap().contains("invalid command"));
    }

    #[test]
    fn empty_search_returns_empty_results_without_network() {
        let engine = MobileEngine::new();
        let raw = engine.dispatch_json(r#"{"op":"search","query":"   "}"#);
        let parsed: Value = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed["ok"], true);
        assert_eq!(parsed["data"]["tracks"].as_array().unwrap().len(), 0);
    }

    #[test]
    fn audio_quality_roundtrips_all_variants() {
        for q in [
            AudioQuality::Auto,
            AudioQuality::Lossless,
            AudioQuality::VeryHigh,
            AudioQuality::High,
            AudioQuality::Normal,
            AudioQuality::Low,
        ] {
            let label = quality_to_str(q);
            assert_eq!(quality_from_str(label), Some(q));
        }
        assert_eq!(quality_from_str("bogus"), None);
    }

    #[test]
    fn track_dto_roundtrip_preserves_playback_fields() {
        let dto = TrackDto {
            uri: "spotify:track:123".into(),
            title: "Song".into(),
            artists: "Artist".into(),
            artist_uri: Some("spotify:artist:1".into()),
            album_name: Some("Album".into()),
            album_uri: Some("spotify:album:2".into()),
            duration_ms: 185_000,
            art_url: Some("https://i.scdn.co/image/test".into()),
            color: Some(0x112233),
            playable: true,
            explicit: true,
        };
        let track = dto.clone().into_track();
        let back = TrackDto::from(&track);
        assert_eq!(back.uri, dto.uri);
        assert_eq!(back.title, dto.title);
        assert_eq!(back.artists, dto.artists);
        assert_eq!(back.artist_uri, dto.artist_uri);
        assert_eq!(back.album_name, dto.album_name);
        assert_eq!(back.album_uri, dto.album_uri);
        assert_eq!(back.duration_ms, dto.duration_ms);
        assert_eq!(back.art_url, dto.art_url);
        assert_eq!(back.explicit, dto.explicit);
    }

    #[test]
    fn player_snapshot_defaults_are_clean() {
        let snap = PlayerSnapshotDto::signed_out();
        assert!(!snap.is_playing);
        assert!(!snap.is_on);
        assert!(snap.upcoming.is_empty());
    }

    #[test]
    fn snapshot_json_is_always_valid_json() {
        let engine = MobileEngine::new();
        let parsed: Value = serde_json::from_str(&engine.snapshot_json()).unwrap();
        assert_eq!(parsed["ok"], true);
        assert_eq!(parsed["data"]["signed_in"], false);
    }

    #[test]
    fn mobile_audio_prefs_roundtrip() {
        let dir = std::env::temp_dir().join(format!("rustify-mobile-prefs-{}", std::process::id()));
        let path = dir.join("mobile_audio.json");
        let _ = std::fs::remove_dir_all(&dir);
        let prefs = crate::engine::MobileAudioPrefs {
            quality: "very_high".into(),
            eq_enabled: true,
            eq_gains: [3.0, 2.0, 1.0, 0.0, -1.0, -2.0],
        };
        crate::engine::save_mobile_audio_prefs(&path, &prefs);
        let loaded = crate::engine::load_mobile_audio_prefs(&path);
        assert_eq!(loaded.quality, "very_high");
        assert!(loaded.eq_enabled);
        assert_eq!(loaded.eq_gains, prefs.eq_gains);
        let _ = std::fs::remove_dir_all(&dir);
    }
}
