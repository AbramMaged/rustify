//! Platform-independent mobile engine wrapping `rustify-core` and `rustify-player`.
//!
//! Uses Rustify's single audio engine (`rustify_player::Player`) and exposes a
//! JSON command/response boundary so the Android UI stays decoupled from desktop UI code.

use crate::connect::{self, ConnectHandle};
use crate::dto::{
    eq_config_from_parts, eq_effect_from_str, eq_effect_to_str, normalize_eq_gains,
    quality_from_str, quality_to_str, volume_level_from_str, volume_level_to_str, AlbumDto,
    ApiResponse, ArtistDto, AudioSettingsDto, ConnectStateDto, DeviceCodeDto, HomeDto, LibraryDto,
    LoginStatusDto, LyricsDto, PlayerSnapshotDto, PlaylistDto, ProfileDto, SearchDto, TrackDto,
};
use rustify_core::catalog::{self, Track};
use rustify_core::login::{self, DevicePoll};
use rustify_core::{actions, lyrics, spclient, user_data, ApiClient, AuthSession, Pathfinder, SpClient};
use rustify_player::{EqConfig, Player, PlayerCommand, RepeatMode, VolumeLevel};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex, OnceLock, RwLock};
use std::time::Duration;

const NETWORK_TIMEOUT: Duration = Duration::from_secs(30);

fn default_true() -> bool {
    true
}

fn default_quality() -> String {
    "auto".into()
}

fn default_volume_level() -> String {
    "normal".into()
}

fn default_effect() -> String {
    "none".into()
}

fn default_preset() -> String {
    "Flat".into()
}

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(default)]
pub(crate) struct MobileAudioPrefs {
    #[serde(default = "default_quality")]
    pub quality: String,
    #[serde(default = "default_true")]
    pub normalize: bool,
    #[serde(default = "default_volume_level")]
    pub volume_level: String,
    pub eq_enabled: bool,
    pub eq_pro: bool,
    /// Stored as Vec<f32> so legacy 6-band files upgrade smoothly to 12-band DSP.
    pub eq_gains: Vec<f32>,
    #[serde(default = "default_true")]
    pub eq_auto_preamp: bool,
    pub eq_preamp_db: f32,
    #[serde(default = "default_effect")]
    pub eq_effect: String,
    #[serde(default = "default_preset")]
    pub eq_preset: String,
    #[serde(default = "default_true")]
    pub connect_enabled: bool,
    pub private_session: bool,
}

impl Default for MobileAudioPrefs {
    fn default() -> Self {
        Self {
            quality: default_quality(),
            normalize: true,
            volume_level: default_volume_level(),
            eq_enabled: false,
            eq_pro: false,
            eq_gains: vec![0.0; 12],
            eq_auto_preamp: true,
            eq_preamp_db: 0.0,
            eq_effect: default_effect(),
            eq_preset: default_preset(),
            connect_enabled: true,
            private_session: false,
        }
    }
}

impl MobileAudioPrefs {
    pub fn gains_12(&self) -> [f32; 12] {
        normalize_eq_gains(&self.eq_gains)
    }

    pub fn to_eq_config(&self) -> EqConfig {
        eq_config_from_parts(
            self.eq_enabled,
            self.eq_pro,
            self.gains_12(),
            self.eq_auto_preamp,
            self.eq_preamp_db,
            eq_effect_from_str(&self.eq_effect),
        )
    }

    pub fn normalize_option(&self) -> Option<VolumeLevel> {
        if self.normalize {
            Some(volume_level_from_str(&self.volume_level).unwrap_or(VolumeLevel::Normal))
        } else {
            None
        }
    }

    pub fn to_dto(&self, live_preamp_db: Option<f32>) -> AudioSettingsDto {
        AudioSettingsDto {
            quality: quality_to_str(spclient::audio_quality()).into(),
            normalize: self.normalize,
            volume_level: volume_level_to_str(
                volume_level_from_str(&self.volume_level).unwrap_or(VolumeLevel::Normal),
            )
            .into(),
            eq_enabled: self.eq_enabled,
            eq_pro: self.eq_pro,
            eq_gains: self.gains_12(),
            eq_auto_preamp: self.eq_auto_preamp,
            eq_preamp_db: if self.eq_auto_preamp {
                live_preamp_db.unwrap_or(self.eq_preamp_db)
            } else {
                self.eq_preamp_db.clamp(-18.0, 6.0)
            },
            eq_effect: eq_effect_to_str(eq_effect_from_str(&self.eq_effect)).into(),
            eq_preset: if self.eq_preset.trim().is_empty() {
                "Custom".into()
            } else {
                self.eq_preset.clone()
            },
        }
    }
}

pub(crate) fn load_mobile_audio_prefs(path: &Path) -> MobileAudioPrefs {
    user_data::read_json_settings(path).unwrap_or_default()
}

pub(crate) fn save_mobile_audio_prefs(path: &Path, prefs: &MobileAudioPrefs) {
    if let Ok(bytes) = serde_json::to_vec_pretty(prefs) {
        let _ = user_data::write_settings(path, &bytes);
    }
}

fn mobile_audio_prefs_path() -> PathBuf {
    user_data::data_dir().join("mobile_audio.json")
}

static ENGINE: OnceLock<MobileEngine> = OnceLock::new();
static ANDROID_TZ: RwLock<Option<String>> = RwLock::new(None);

fn read_android_tz() -> Option<String> {
    ANDROID_TZ.read().ok().and_then(|g| g.clone())
}

/// Configures process-wide data directory, time zone lookup, and Connect device display name once at app startup.
pub fn configure_platform(
    data_dir: PathBuf,
    time_zone: Option<String>,
    device_name: Option<String>,
) -> bool {
    connect::set_device_name(device_name);
    if let Some(tz) = time_zone.filter(|t| !t.trim().is_empty()) {
        if let Ok(mut slot) = ANDROID_TZ.write() {
            *slot = Some(tz);
        }
        rustify_core::time_zone::set_platform_lookup(read_android_tz);
    }
    user_data::set_data_dir(data_dir)
}

#[derive(Deserialize)]
#[serde(tag = "op", rename_all = "snake_case")]
pub enum Command {
    RestoreSession,
    StartLogin,
    PollLogin { device_code: String },
    Logout,
    Profile,
    Home { #[serde(default)] facet: String },
    Search { query: String },
    Library,
    LikedSongs,
    Playlist { uri: String },
    Album { uri: String },
    Artist { uri: String },
    Lyrics { track_uri: String },
    CheckSaved { uris: Vec<String> },
    SetLiked { track_uri: String, liked: bool },
    PlayContext {
        label: String,
        uri: String,
        #[serde(default)]
        tracks: Vec<TrackDto>,
        #[serde(default)]
        start: usize,
    },
    PlayTrack { track: TrackDto },
    TogglePause,
    SetPaused { paused: bool },
    Next,
    Previous,
    SeekMs { position_ms: u64 },
    SetVolume { volume: f32 },
    ToggleShuffle,
    CycleRepeat,
    AddToQueue { track: TrackDto },
    PlayUpcoming { index: usize },
    RemoveUpcoming { index: usize },
    Stop,
    AudioSettings,
    SetAudioQuality { quality: String },
    SetNormalize { enabled: bool, level: String },
    SetEqualizer {
        enabled: bool,
        #[serde(default)]
        pro: bool,
        gains: Vec<f32>,
        #[serde(default = "default_true")]
        auto_preamp: bool,
        #[serde(default)]
        preamp_db: f32,
        #[serde(default = "default_effect")]
        effect: String,
        #[serde(default = "default_preset")]
        preset: String,
        #[serde(default = "default_true")]
        persist: bool,
    },
    ConnectStatus,
    SetConnect {
        enabled: bool,
        #[serde(default)]
        private_session: bool,
    },
    RefreshDevices,
    TransferPlayback { device_id: String },
}

struct SignedIn {
    api: ApiClient,
    sp: SpClient,
    pf: Pathfinder,
    player: Player,
    connect: ConnectHandle,
    username: Option<String>,
    /// Tracks cached per context URI so Android can start playback by context URI + index
    /// without re-serializing large track lists back across JNI.
    contexts: HashMap<String, Vec<Track>>,
    audio_prefs: MobileAudioPrefs,
}

pub struct MobileEngine {
    rt: tokio::runtime::Runtime,
    signed_in: Mutex<Option<SignedIn>>,
    on_change: RwLock<Option<Arc<dyn Fn() + Send + Sync>>>,
}

impl MobileEngine {
    pub fn global() -> &'static Self {
        ENGINE.get_or_init(Self::new)
    }

    pub fn new() -> Self {
        let rt = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(4)
            .enable_all()
            .build()
            .expect("mobile tokio runtime");
        Self {
            rt,
            signed_in: Mutex::new(None),
            on_change: RwLock::new(None),
        }
    }

    /// Registers a callback invoked whenever the player transport state changes.
    pub fn set_on_playback_change(&self, cb: Arc<dyn Fn() + Send + Sync>) {
        if let Ok(mut slot) = self.on_change.write() {
            *slot = Some(cb.clone());
        }
        if let Ok(guard) = self.signed_in.lock() {
            if let Some(s) = guard.as_ref() {
                s.player.on_playback_change(move || cb());
            }
        }
    }

    /// Cheap snapshot of current playback state for UI & MediaSession.
    /// Clears the one-shot notifier latch before reading so future transport changes still wake Android.
    pub fn snapshot(&self) -> PlayerSnapshotDto {
        let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
        match guard.as_ref() {
            Some(s) => {
                s.player.acknowledge_playback_change();
                PlayerSnapshotDto::from_state(&s.player.snapshot())
            }
            None => PlayerSnapshotDto::signed_out(),
        }
    }

    pub fn snapshot_json(&self) -> String {
        serde_json::to_string(&ApiResponse::ok(self.snapshot()))
            .unwrap_or_else(|e| err_json(e.to_string()))
    }

    /// Executes a JSON-encoded [`Command`] and returns a JSON-encoded [`ApiResponse`].
    pub fn dispatch_json(&self, command_json: &str) -> String {
        let cmd: Command = match serde_json::from_str(command_json) {
            Ok(c) => c,
            Err(e) => return err_json(format!("invalid command: {e}")),
        };
        match self.execute(cmd) {
            Ok(val) => serde_json::to_string(&ApiResponse::ok(val))
                .unwrap_or_else(|e| err_json(format!("serialize failed: {e}"))),
            Err(msg) => err_json(msg),
        }
    }

    fn activate_session(&self, session: AuthSession) -> LoginStatusDto {
        let username = session.username();
        let api = ApiClient::from_session(&session);
        let sp = SpClient::new(api.clone());
        let pf = Pathfinder::new(api.clone());
        let player = Player::spawn(session.clone());
        let on_change_cb = self.on_change.read().ok().and_then(|g| g.clone());
        if let Some(cb) = on_change_cb.clone() {
            player.on_playback_change(move || cb());
        }
        let prefs = user_data::load_preferences();
        player.set_volume(prefs.volume.clamp(0.0, 1.0));
        player.set_shuffle(prefs.shuffle);
        player.set_repeat(match prefs.repeat.as_str() {
            "context" => RepeatMode::Context,
            "track" => RepeatMode::Track,
            _ => RepeatMode::Off,
        });
        player.set_autoplay(prefs.autoplay);

        let mut audio_prefs = load_mobile_audio_prefs(&mobile_audio_prefs_path());
        audio_prefs.eq_gains = audio_prefs.gains_12().to_vec();
        if let Some(q) = quality_from_str(&audio_prefs.quality) {
            spclient::set_audio_quality(q);
        }
        player.normalize(audio_prefs.normalize_option());
        player.equalizer().configure(audio_prefs.to_eq_config());

        let connect = ConnectHandle::spawn(
            self.rt.handle(),
            session,
            api.clone(),
            sp.clone(),
            pf.clone(),
            player.clone(),
            audio_prefs.connect_enabled,
            audio_prefs.private_session,
            on_change_cb,
        );

        let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
        if let Some(old) = guard.take() {
            old.connect.stop();
            old.player.stop();
        }
        *guard = Some(SignedIn {
            api,
            sp,
            pf,
            player,
            connect,
            username: username.clone(),
            contexts: HashMap::new(),
            audio_prefs,
        });
        LoginStatusDto {
            state: "signed_in".into(),
            username,
            message: None,
        }
    }

    fn require_clients(&self) -> Result<(ApiClient, SpClient, Pathfinder, Option<String>), String> {
        let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
        let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
        Ok((s.api.clone(), s.sp.clone(), s.pf.clone(), s.username.clone()))
    }

    fn require_player(&self) -> Result<Player, String> {
        let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
        let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
        Ok(s.player.clone())
    }

    fn cache_context(&self, uri: &str, tracks: &[Track]) {
        if uri.is_empty() || tracks.is_empty() {
            return;
        }
        if let Ok(mut guard) = self.signed_in.lock() {
            if let Some(s) = guard.as_mut() {
                // Cap cached context count so memory stays bounded across long browsing sessions.
                if s.contexts.len() >= 16 && !s.contexts.contains_key(uri) {
                    if let Some(first) = s.contexts.keys().next().cloned() {
                        s.contexts.remove(&first);
                    }
                }
                s.contexts.insert(uri.to_string(), tracks.to_vec());
            }
        }
    }

    fn run_async<F, T>(&self, fut: F) -> Result<T, String>
    where
        F: std::future::Future<Output = Result<T, rustify_core::SpotifyError>>,
    {
        self.rt
            .block_on(async { tokio::time::timeout(NETWORK_TIMEOUT, fut).await })
            .map_err(|_| "request timed out".to_string())?
            .map_err(|e| e.to_string())
    }

    fn execute(&self, cmd: Command) -> Result<Value, String> {
        match cmd {
            Command::RestoreSession => {
                if let Ok(guard) = self.signed_in.lock() {
                    if let Some(s) = guard.as_ref() {
                        return to_val(LoginStatusDto {
                            state: "signed_in".into(),
                            username: s.username.clone(),
                            message: None,
                        });
                    }
                }
                if login::load_stored_session().is_none() {
                    return to_val(LoginStatusDto {
                        state: "signed_out".into(),
                        username: None,
                        message: None,
                    });
                }
                match self.run_async(AuthSession::from_default()) {
                    Ok(session) => to_val(self.activate_session(session)),
                    Err(e) => to_val(LoginStatusDto {
                        state: "signed_out".into(),
                        username: None,
                        message: Some(e),
                    }),
                }
            }
            Command::StartLogin => {
                let code = self.run_async(login::start_device_login(login::DEFAULT_SCOPES))?;
                to_val(DeviceCodeDto::from(code))
            }
            Command::PollLogin { device_code } => {
                match self.run_async(login::poll_device_token(&device_code))? {
                    DevicePoll::Pending => to_val(LoginStatusDto {
                        state: "pending".into(),
                        username: None,
                        message: None,
                    }),
                    DevicePoll::SlowDown => to_val(LoginStatusDto {
                        state: "slow_down".into(),
                        username: None,
                        message: None,
                    }),
                    DevicePoll::Expired => to_val(LoginStatusDto {
                        state: "expired".into(),
                        username: None,
                        message: Some("Login code expired. Please try again.".into()),
                    }),
                    DevicePoll::Denied => to_val(LoginStatusDto {
                        state: "denied".into(),
                        username: None,
                        message: Some("Login was declined.".into()),
                    }),
                    DevicePoll::Approved(mut stored) => {
                        if stored.username.is_none() {
                            stored.username = self
                                .rt
                                .block_on(async {
                                    tokio::time::timeout(
                                        NETWORK_TIMEOUT,
                                        login::fetch_current_username(&stored.access_token),
                                    )
                                    .await
                                })
                                .ok()
                                .flatten();
                        }
                        // shortcut: session.json relies on Android app-sandbox 0600 permissions;
                        // add Android Keystore AES-GCM hook in rustify-core::login before public distribution.
                        login::save_stored_session(&stored).map_err(|e| e.to_string())?;
                        let session = self.run_async(AuthSession::from_default())?;
                        to_val(self.activate_session(session))
                    }
                }
            }
            Command::Logout => {
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                if let Some(old) = guard.take() {
                    old.connect.stop();
                    old.player.stop();
                }
                drop(guard);
                let _ = login::logout();
                to_val(LoginStatusDto {
                    state: "signed_out".into(),
                    username: None,
                    message: None,
                })
            }
            Command::Profile => {
                let (api, _, _, _) = self.require_clients()?;
                let profile = self.run_async(actions::load_profile(&api))?;
                to_val(ProfileDto::from(profile))
            }
            Command::Home { facet } => {
                let (_, _, pf, _) = self.require_clients()?;
                let home = self.run_async(catalog::load_home(&pf, &facet))?;
                to_val(HomeDto::from(&home))
            }
            Command::Search { query } => {
                let trimmed = query.trim();
                if trimmed.is_empty() {
                    return to_val(SearchDto {
                        query: String::new(),
                        tracks: Vec::new(),
                        albums: Vec::new(),
                        artists: Vec::new(),
                        playlists: Vec::new(),
                    });
                }
                let (_, _, pf, _) = self.require_clients()?;
                let data = self.run_async(catalog::load_search(&pf, trimmed))?;
                self.cache_context(&format!("search:{trimmed}"), &data.tracks);
                to_val(SearchDto::from(&data))
            }
            Command::Library => {
                let (_, _, pf, viewer) = self.require_clients()?;
                let lib = self.run_async(catalog::load_library_v3(&pf, viewer.as_deref()))?;
                to_val(LibraryDto::from(&lib))
            }
            Command::LikedSongs => {
                let (api, sp, _, viewer) = self.require_clients()?;
                let page = self.run_async(catalog::load_liked_songs_for(&sp, &api, viewer.as_deref()))?;
                self.cache_context(catalog::COLLECTION_TRACKS_URI, &page.tracks);
                self.cache_context(&page.uri, &page.tracks);
                to_val(PlaylistDto::from(&page))
            }
            Command::Playlist { uri } => {
                let (api, sp, _, viewer) = self.require_clients()?;
                let page = if uri == catalog::COLLECTION_TRACKS_URI || uri == catalog::LIKED_SONGS_URI {
                    self.run_async(catalog::load_liked_songs_for(&sp, &api, viewer.as_deref()))?
                } else {
                    self.run_async(catalog::load_playlist_for(&sp, &api, &uri, viewer.as_deref()))?
                };
                self.cache_context(&uri, &page.tracks);
                self.cache_context(&page.uri, &page.tracks);
                to_val(PlaylistDto::from(&page))
            }
            Command::Album { uri } => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = self.run_async(catalog::load_album(&pf, &uri))?;
                self.cache_context(&uri, &page.tracks);
                to_val(AlbumDto::from(&page))
            }
            Command::Artist { uri } => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = self.run_async(catalog::load_artist(&pf, &uri))?;
                self.cache_context(&uri, &page.top_tracks);
                to_val(ArtistDto::from(&page))
            }
            Command::Lyrics { track_uri } => {
                let (api, _, _, _) = self.require_clients()?;
                let data = self.run_async(lyrics::load_lyrics(&api, &track_uri))?;
                to_val(LyricsDto::from(&data))
            }
            Command::CheckSaved { uris } => {
                let (api, _, _, _) = self.require_clients()?;
                let rows = self.run_async(actions::are_in_library(&api, &uris))?;
                let map: HashMap<String, bool> = rows.into_iter().collect();
                to_val(map)
            }
            Command::SetLiked { track_uri, liked } => {
                let (api, _, _, _) = self.require_clients()?;
                let uris = vec![track_uri];
                if liked {
                    self.run_async(actions::like_tracks(&api, &uris))?;
                } else {
                    self.run_async(actions::unlike_tracks(&api, &uris))?;
                }
                Ok(json!({ "liked": liked }))
            }
            Command::PlayContext { label, uri, tracks, start } => {
                // Prefer the full cached tracks in Rust to avoid large JNI copies and keep all artist URIs.
                let cached = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    guard.as_ref().and_then(|s| s.contexts.get(&uri).cloned())
                };
                let resolved_tracks = match cached {
                    Some(list) if !list.is_empty() => list,
                    _ => tracks.into_iter().map(TrackDto::into_track).collect(),
                };
                if resolved_tracks.is_empty() {
                    return Err("no tracks available for context".into());
                }
                let player = self.require_player()?;
                player.play_context(label, uri, resolved_tracks, start);
                to_val(self.snapshot())
            }
            Command::PlayTrack { track } => {
                let player = self.require_player()?;
                player.play_track(track.into_track());
                to_val(self.snapshot())
            }
            Command::TogglePause => {
                self.require_player()?.toggle_pause();
                to_val(self.snapshot())
            }
            Command::SetPaused { paused } => {
                self.require_player()?.send(PlayerCommand::SetPaused(paused));
                to_val(self.snapshot())
            }
            Command::Next => {
                self.require_player()?.next();
                to_val(self.snapshot())
            }
            Command::Previous => {
                self.require_player()?.previous();
                to_val(self.snapshot())
            }
            Command::SeekMs { position_ms } => {
                self.require_player()?.seek_ms(position_ms);
                to_val(self.snapshot())
            }
            Command::SetVolume { volume } => {
                self.require_player()?.set_volume(volume.clamp(0.0, 1.0));
                to_val(self.snapshot())
            }
            Command::ToggleShuffle => {
                let player = self.require_player()?;
                let next = !player.snapshot().shuffle;
                player.set_shuffle(next);
                let mut prefs = user_data::load_preferences();
                prefs.shuffle = next;
                let _ = user_data::save_preferences(&prefs);
                to_val(self.snapshot())
            }
            Command::CycleRepeat => {
                let player = self.require_player()?;
                let next = match player.snapshot().repeat {
                    RepeatMode::Off => RepeatMode::Context,
                    RepeatMode::Context => RepeatMode::Track,
                    RepeatMode::Track => RepeatMode::Off,
                };
                player.set_repeat(next);
                let mut prefs = user_data::load_preferences();
                prefs.repeat = match next {
                    RepeatMode::Off => "off",
                    RepeatMode::Context => "context",
                    RepeatMode::Track => "track",
                }
                .into();
                let _ = user_data::save_preferences(&prefs);
                to_val(self.snapshot())
            }
            Command::AddToQueue { track } => {
                self.require_player()?.add_to_queue(track.into_track());
                to_val(self.snapshot())
            }
            Command::PlayUpcoming { index } => {
                self.require_player()?.play_upcoming(index);
                to_val(self.snapshot())
            }
            Command::RemoveUpcoming { index } => {
                self.require_player()?.remove_upcoming(index);
                to_val(self.snapshot())
            }
            Command::Stop => {
                self.require_player()?.stop();
                to_val(self.snapshot())
            }
            Command::AudioSettings => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let dto = match guard.as_ref() {
                    Some(s) => s.audio_prefs.to_dto(Some(s.player.equalizer().preamp_db())),
                    None => load_mobile_audio_prefs(&mobile_audio_prefs_path()).to_dto(None),
                };
                to_val(dto)
            }
            Command::SetAudioQuality { quality } => {
                let q = quality_from_str(&quality)
                    .ok_or_else(|| format!("unknown audio quality: {quality}"))?;
                spclient::set_audio_quality(q);
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let prefs = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.quality = quality_to_str(q).into();
                    s.player.reload_audio();
                    s.audio_prefs.clone()
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.quality = quality_to_str(q).into();
                    p
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                Ok(json!({ "quality": quality_to_str(q) }))
            }
            Command::SetNormalize { enabled, level } => {
                let lvl = volume_level_from_str(&level)
                    .ok_or_else(|| format!("unknown volume level: {level}"))?;
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let dto = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.normalize = enabled;
                    s.audio_prefs.volume_level = volume_level_to_str(lvl).into();
                    s.player.normalize(s.audio_prefs.normalize_option());
                    let prefs = s.audio_prefs.clone();
                    let dto = s.audio_prefs.to_dto(Some(s.player.equalizer().preamp_db()));
                    drop(guard);
                    save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                    dto
                } else {
                    let mut prefs = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    prefs.normalize = enabled;
                    prefs.volume_level = volume_level_to_str(lvl).into();
                    save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                    prefs.to_dto(None)
                };
                to_val(dto)
            }
            Command::SetEqualizer {
                enabled,
                pro,
                gains,
                auto_preamp,
                preamp_db,
                effect,
                preset,
                persist,
            } => {
                let clamped = normalize_eq_gains(&gains);
                let parsed_effect = eq_effect_from_str(&effect);
                let clean_preamp = if preamp_db.is_finite() {
                    preamp_db.clamp(-18.0, 6.0)
                } else {
                    0.0
                };
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.eq_enabled = enabled;
                    s.audio_prefs.eq_pro = pro;
                    s.audio_prefs.eq_gains = clamped.to_vec();
                    s.audio_prefs.eq_auto_preamp = auto_preamp;
                    s.audio_prefs.eq_preamp_db = clean_preamp;
                    s.audio_prefs.eq_effect = eq_effect_to_str(parsed_effect).into();
                    s.audio_prefs.eq_preset = preset;
                    s.player.equalizer().configure(s.audio_prefs.to_eq_config());
                    let live_preamp = s.player.equalizer().preamp_db();
                    (s.audio_prefs.clone(), s.audio_prefs.to_dto(Some(live_preamp)))
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.eq_enabled = enabled;
                    p.eq_pro = pro;
                    p.eq_gains = clamped.to_vec();
                    p.eq_auto_preamp = auto_preamp;
                    p.eq_preamp_db = clean_preamp;
                    p.eq_effect = eq_effect_to_str(parsed_effect).into();
                    p.eq_preset = preset;
                    let dto = p.to_dto(None);
                    (p, dto)
                };
                drop(guard);
                if persist {
                    save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                }
                to_val(dto)
            }
            Command::ConnectStatus => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let dto = match guard.as_ref() {
                    Some(s) => s.connect.snapshot(),
                    None => {
                        let p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                        ConnectStateDto {
                            enabled: p.connect_enabled,
                            private_session: p.private_session,
                            connected: false,
                            status: "Signed out".into(),
                            local_device_id: user_data::stable_device_id(),
                            active_device_id: String::new(),
                            devices: Vec::new(),
                        }
                    }
                };
                to_val(dto)
            }
            Command::SetConnect { enabled, private_session } => {
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.connect_enabled = enabled;
                    s.audio_prefs.private_session = private_session;
                    s.connect.set_options(enabled, private_session);
                    (s.audio_prefs.clone(), s.connect.snapshot())
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.connect_enabled = enabled;
                    p.private_session = private_session;
                    let dto = ConnectStateDto {
                        enabled,
                        private_session,
                        connected: false,
                        status: if enabled { "Signed out".into() } else { "Off".into() },
                        local_device_id: user_data::stable_device_id(),
                        active_device_id: String::new(),
                        devices: Vec::new(),
                    };
                    (p, dto)
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                to_val(dto)
            }
            Command::RefreshDevices => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                if let Some(s) = guard.as_ref() {
                    s.connect.refresh_devices();
                    to_val(s.connect.snapshot())
                } else {
                    Err("not signed in".into())
                }
            }
            Command::TransferPlayback { device_id } => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                s.connect.transfer_to(device_id)?;
                to_val(s.connect.snapshot())
            }
        }
    }
}

fn to_val<T: serde::Serialize>(value: T) -> Result<Value, String> {
    serde_json::to_value(value).map_err(|e| e.to_string())
}

fn err_json(msg: String) -> String {
    serde_json::to_string(&ApiResponse::<Value>::err(msg))
        .unwrap_or_else(|_| r#"{"ok":false,"error":"internal serialization error"}"#.into())
}
