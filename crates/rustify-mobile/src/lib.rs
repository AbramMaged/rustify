//! Android mobile bridge crate wrapping `rustify-core` and `rustify-player`.
//!
//! Keeps all Spotify protocol, caching, PlayPlay decryption, and playback state
//! inside Rustify's single `rustify_player::Player` engine while exposing a small
//! JSON command/snapshot interface for the Kotlin/Jetpack Compose Android app.

pub mod connect;
pub mod dto;
pub mod engine;
pub mod themes;
#[cfg(target_os = "android")]
mod android;

#[cfg(test)]
mod tests {
    use crate::dto::{
        eq_effect_from_str, eq_effect_to_str, normalize_eq_gains, quality_from_str, quality_to_str,
        volume_level_from_str, volume_level_to_str, PlayerSnapshotDto, TrackDto,
    };
    use crate::engine::MobileEngine;
    use rustify_core::spclient::AudioQuality;
    use rustify_player::{EqEffect, VolumeLevel, BASIC};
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
            normalize: false,
            volume_level: "loud".into(),
            eq_enabled: true,
            eq_pro: true,
            eq_gains: vec![3.0, 2.0, 1.0, 0.0, -1.0, -2.0, 0.0, 1.0, 2.0, 3.0, 2.0, 1.0],
            eq_auto_preamp: false,
            eq_preamp_db: -2.5,
            eq_effect: "reverb".into(),
            eq_preset: "Deep".into(),
            connect_enabled: true,
            private_session: false,
            ..Default::default()
        };
        crate::engine::save_mobile_audio_prefs(&path, &prefs);
        let loaded = crate::engine::load_mobile_audio_prefs(&path);
        assert_eq!(loaded.quality, "very_high");
        assert!(!loaded.normalize);
        assert_eq!(loaded.volume_level, "loud");
        assert!(loaded.eq_enabled);
        assert!(loaded.eq_pro);
        assert_eq!(loaded.gains_12(), [3.0, 2.0, 1.0, 0.0, -1.0, -2.0, 0.0, 1.0, 2.0, 3.0, 2.0, 1.0]);
        assert!(!loaded.eq_auto_preamp);
        assert_eq!(loaded.eq_preamp_db, -2.5);
        assert_eq!(loaded.eq_effect, "reverb");
        assert_eq!(loaded.eq_preset, "Deep");
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn eq_handles_both_6_band_basic_and_12_band_pro_with_clamping() {
        let from_six = normalize_eq_gains(&[10.0, 2.0, 0.0, 1.0, 3.0, -12.0]);
        assert_eq!(from_six[BASIC[0]], 6.0);
        assert_eq!(from_six[BASIC[1]], 2.0);
        assert_eq!(from_six[BASIC[5]], -6.0);
        assert_eq!(from_six[0], 0.0);

        let engine = MobileEngine::new();
        let raw = engine.dispatch_json(
            r#"{"op":"set_equalizer","enabled":true,"pro":true,"gains":[1,2,3,4,5,6,-1,-2,-3,-4,-5,-6],"auto_preamp":true,"effect":"Lo-Fi","preset":"Custom","persist":false}"#,
        );
        let parsed: Value = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed["ok"], true);
        assert_eq!(parsed["data"]["eq_enabled"], true);
        assert_eq!(parsed["data"]["eq_pro"], true);
        assert_eq!(parsed["data"]["eq_effect"], "lo_fi");
        assert_eq!(parsed["data"]["eq_gains"].as_array().unwrap().len(), 12);
    }

    #[test]
    fn eq_effects_and_volume_levels_roundtrip() {
        for e in EqEffect::ALL {
            assert_eq!(eq_effect_from_str(eq_effect_to_str(e)), e);
            assert_eq!(eq_effect_from_str(e.label()), e);
        }
        for v in VolumeLevel::ALL {
            assert_eq!(volume_level_from_str(volume_level_to_str(v)), Some(v));
        }
    }

    #[test]
    fn themes_command_and_mix_transition_presets_work_offline() {
        let engine = MobileEngine::new();
        let raw = engine.dispatch_json(r#"{"op":"themes"}"#);
        let parsed: Value = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed["ok"], true);
        assert_eq!(parsed["data"]["themes"].as_array().unwrap().len(), 13);

        let tr = crate::engine::build_mix_transition("Rise", 8, "reverb_out_centre", "two_beat");
        assert_eq!(tr.bars, 8);
    }

    #[test]
    fn desktop_spectrum_edges_align_for_basic_30_and_pro_60_bars() {
        let basic_edges = crate::engine::desktop_spectrum_edges(&BASIC, 30);
        assert_eq!(basic_edges.len(), 31);
        assert!(basic_edges.windows(2).all(|w| w[0] <= w[1]));
        assert!(basic_edges[0] < basic_edges[27] && basic_edges[27] <= 22_000.0);
        assert!(*basic_edges.first().unwrap() >= 16.0);
        assert!(*basic_edges.last().unwrap() <= 22_000.0);

        let pro_indices = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11];
        let pro_edges = crate::engine::desktop_spectrum_edges(&pro_indices, 60);
        assert_eq!(pro_edges.len(), 61);
        assert!(pro_edges.windows(2).all(|w| w[0] <= w[1]));
        assert!(pro_edges[0] < pro_edges[55]);
    }

    #[test]
    fn transient_cache_bytes_ignores_pinned_offline_downloads() {
        let dir = std::env::temp_dir().join(format!("rustify-cache-bytes-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        let pinned = dir.join("pinned");
        std::fs::create_dir_all(&pinned).unwrap();
        std::fs::write(dir.join("track1.auto.ogg"), vec![1u8; 1024]).unwrap();
        std::fs::write(dir.join("track1.auto.fmt"), b"1").unwrap();
        std::fs::write(pinned.join("offline_track.ogg"), vec![2u8; 8192]).unwrap();
        assert_eq!(crate::engine::transient_cache_bytes(&dir), 1025);
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn offline_playlist_and_album_fallbacks_work_without_network() {
        use rustify_core::downloads::{OfflineKind, OfflineManifest, OfflinePlaylist};
        let mut manifest = OfflineManifest::default();
        manifest.insert(OfflinePlaylist {
            uri: "spotify:album:abc123".into(),
            title: "Offline Album".into(),
            owner: "Artist".into(),
            kind: OfflineKind::Album,
            ..Default::default()
        });
        let album = crate::engine::offline_album_fallback_from(&manifest, "spotify:album:abc123").unwrap();
        assert_eq!(album.title, "Offline Album");
        assert!(crate::engine::offline_playlist_fallback_from(&manifest, "spotify:playlist:missing").is_none());
    }

    #[test]
    fn lyrics_not_found_detection_and_local_files_command_work_offline() {
        assert!(crate::engine::is_lyrics_not_found("HTTP status 404 Not Found"));
        assert!(crate::engine::is_lyrics_not_found("No lyrics available"));
        assert!(!crate::engine::is_lyrics_not_found("connection reset by peer"));

        let engine = MobileEngine::new();
        let raw = engine.dispatch_json(r#"{"op":"local_files"}"#);
        let parsed: Value = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed["ok"], true);
        assert!(parsed["data"]["tracks"].is_array());
        assert!(parsed["data"]["paths"].is_object());

        let local_art_uri = "rustify-local-art://audio?id=42&album=7&path=%2Fstorage%2Fsong.mp3";
        let local_dto = TrackDto {
            uri: "spotify:local:A:B:C:1000".into(),
            title: "Song".into(),
            artists: "Artist".into(),
            artist_uri: None,
            album_name: None,
            album_uri: None,
            duration_ms: 1000,
            art_url: Some(local_art_uri.into()),
            color: None,
            playable: true,
            explicit: false,
        };
        let roundtripped = TrackDto::from(&local_dto.into_track());
        assert_eq!(roundtripped.art_url.as_deref(), Some(local_art_uri));
    }

    #[test]
    fn last_session_roundtrip_and_recent_search_merge_work() {
        let dir = std::env::temp_dir().join(format!("rustify-last-session-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        let path = dir.join("mobile_last_session.json");
        let track = TrackDto {
            uri: "spotify:track:abc".into(),
            title: "Time Bend".into(),
            artists: "Artist".into(),
            artist_uri: None,
            album_name: None,
            album_uri: None,
            duration_ms: 210_000,
            art_url: None,
            color: None,
            playable: true,
            explicit: false,
        };
        let saved = crate::engine::MobileLastSession {
            account: "user1".into(),
            context_uri: "spotify:playlist:pl1".into(),
            context_label: "My Playlist".into(),
            tracks: vec![track],
            index: 0,
            position_ms: 42_500,
        };
        crate::engine::save_last_session(&path, &saved);
        let loaded = crate::engine::load_last_session(&path).expect("saved session");
        assert_eq!(loaded.context_label, "My Playlist");
        assert_eq!(loaded.position_ms, 42_500);
        assert_eq!(loaded.tracks[0].uri, "spotify:track:abc");
        let _ = std::fs::remove_dir_all(&dir);

        let local = vec![crate::dto::RecentItemDto {
            uri: "spotify:artist:1".into(),
            kind: "artist".into(),
            title: "Opeth".into(),
            subtitle: "Artist".into(),
            art_url: None,
            color: None,
            added_at: String::new(),
        }];
        let server = vec![
            local[0].clone(),
            crate::dto::RecentItemDto {
                uri: "spotify:track:2".into(),
                kind: "track".into(),
                title: "Hidden".into(),
                subtitle: "Artist".into(),
                art_url: None,
                color: None,
                added_at: String::new(),
            },
        ];
        let merged = crate::engine::merge_recent_searches(&local, &server, &["spotify:track:2".into()]);
        assert_eq!(merged.len(), 1);
        assert_eq!(merged[0].title, "Opeth");
    }

    #[test]
    fn eq_response_and_css_themes_have_no_davidonchik_author() {
        let cfg = crate::dto::eq_config_from_parts(
            true,
            true,
            [0.0, 5.5, 0.0, 2.0, 0.0, 0.0, 0.0, 1.0, 3.0, 0.0, 0.0, 2.0],
            true,
            0.0,
            EqEffect::None,
        );
        let curve = crate::engine::desktop_eq_response_db(&cfg, 48_000.0, 64);
        assert_eq!(curve.len(), 65);
        assert!(curve.iter().all(|v| v.is_finite()));

        for t in crate::themes::all_color_themes() {
            assert!(
                !t.author.eq_ignore_ascii_case("davidonchik"),
                "theme {} still carries Davidonchik author",
                t.id
            );
        }
        let tb = crate::themes::all_color_themes()
            .into_iter()
            .find(|t| t.id == "true-black")
            .expect("true-black theme");
        assert_eq!(tb.bg_glow, 0);
        assert_eq!(crate::themes::parse_css_color("transparent"), Some(0));
        assert_eq!(crate::themes::parse_css_color("#éa"), None);
    }

    #[test]
    fn ab_repeat_mix_no_transition_device_id_and_session_restore_contracts() {
        use rustify_core::mix::Preset;
        use rustify_player::AbRepeatAction;
        use std::collections::HashSet;

        assert_eq!(crate::engine::parse_ab_repeat_action("a"), AbRepeatAction::SetStart);
        assert_eq!(crate::engine::parse_ab_repeat_action("set_a"), AbRepeatAction::SetStart);
        assert_eq!(crate::engine::parse_ab_repeat_action("b"), AbRepeatAction::SetEnd);
        assert_eq!(crate::engine::parse_ab_repeat_action("set_b"), AbRepeatAction::SetEnd);
        assert_eq!(crate::engine::parse_ab_repeat_action("clear"), AbRepeatAction::Clear);

        let no_tr = crate::engine::build_mix_transition("No Transition", 4, "none", "none");
        assert_eq!(no_tr.preset, Some(Preset::NoTransition));
        assert_eq!(
            crate::engine::build_mix_transition("no_transition", 4, "none", "none").preset,
            Some(Preset::NoTransition)
        );

        assert!(crate::connect::is_valid_device_id("abc-123_DEF"));
        assert!(!crate::connect::is_valid_device_id(""));
        assert!(!crate::connect::is_valid_device_id("../etc/passwd"));
        assert!(!crate::connect::is_valid_device_id("dev/1?x=2"));

        let mk = |uri: &str| TrackDto {
            uri: uri.into(),
            title: uri.into(),
            artists: "A".into(),
            artist_uri: None,
            album_name: None,
            album_uri: None,
            duration_ms: 180_000,
            art_url: None,
            color: None,
            playable: true,
            explicit: false,
        };
        let saved = crate::engine::MobileLastSession {
            account: "user1".into(),
            context_uri: "rustify:local".into(),
            context_label: "Local Files".into(),
            tracks: vec![
                mk("spotify:local:deleted0"),
                mk("spotify:local:keep1"),
                mk("spotify:local:keep2"),
            ],
            index: 2,
            position_ms: 55_000,
        };
        let valid: HashSet<String> = ["spotify:local:keep1".into(), "spotify:local:keep2".into()].into();
        let (tracks, idx, pos) =
            crate::engine::filter_restored_session_tracks(&saved, &valid).expect("restored");
        assert_eq!(tracks.len(), 2);
        assert_eq!(idx, 1);
        assert_eq!(tracks[idx].uri, "spotify:local:keep2");
        assert_eq!(pos, 55_000);

        // If the previously playing track itself was deleted, reset position to 0.
        let valid_without_target: HashSet<String> = ["spotify:local:keep1".into()].into();
        let (tracks2, idx2, pos2) =
            crate::engine::filter_restored_session_tracks(&saved, &valid_without_target)
                .expect("fallback");
        assert_eq!(tracks2[idx2].uri, "spotify:local:keep1");
        assert_eq!(pos2, 0);
    }

    #[test]
    fn concurrent_write_settings_never_corrupts_json() {
        let dir = std::env::temp_dir().join(format!("rustify-write-race-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&dir);
        let path = dir.join("prefs.json");
        let handles: Vec<_> = (0..6)
            .map(|tid| {
                let p = path.clone();
                std::thread::spawn(move || {
                    for iter in 0..15 {
                        let body = format!(r#"{{"tid":{tid},"iter":{iter}}}"#);
                        rustify_core::user_data::write_settings(&p, body.as_bytes()).unwrap();
                    }
                })
            })
            .collect();
        for h in handles {
            h.join().unwrap();
        }
        let raw = std::fs::read_to_string(&path).unwrap();
        let parsed: Value = serde_json::from_str(&raw).expect("valid final JSON");
        assert!(parsed["tid"].is_number());
        let _ = std::fs::remove_dir_all(&dir);
    }
}
