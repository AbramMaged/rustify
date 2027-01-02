//! Platform-independent mobile engine wrapping `rustify-core` and `rustify-player`.
//!
//! Uses Rustify's single audio engine (`rustify_player::Player`) and exposes a
//! JSON command/response boundary so the Android UI stays decoupled from desktop UI code.

use crate::connect::{self, ConnectHandle};
use crate::dto::{
    eq_config_from_parts, eq_effect_from_str, eq_effect_to_str, normalize_eq_gains,
    proxy_mode_from_str, quality_from_str, quality_to_str, volume_level_from_str,
    volume_level_to_str, AlbumDto, ApiResponse, ArtistDto, AudioSettingsDto, BrowseCardDto,
    CardDto, ConnectStateDto, DeviceCodeDto, DownloadProgressDto, GenrePageDto, HomeDto,
    LibraryDto, LoginStatusDto, LyricsDto, PlaybackExtrasDto, PlayerSnapshotDto, PlaylistDto,
    ProfileDto, ProxyDto, RecentItemDto, SavedEqPresetDto, SearchDto, ShowPageDto, StorageInfoDto,
    TrackDto, TrackTempoDto,
};
use crate::themes;
use rustify_core::actions::{PlaylistPosition, RootlistPosition};
use rustify_core::catalog::{self, Track};
use rustify_core::downloads::{self, OfflineManifest, OfflinePlaylist};
use rustify_core::login::{self, DevicePoll};
use rustify_core::mix::{self, FxStyle, LoopStyle, Preset, Song, Transition};
use rustify_core::proxy::{self, ProxySettings};
use rustify_core::{
    actions, local_files, lyrics, podcast, readings, spclient, user_data, ApiClient, AudioCache,
    AuthSession, Pathfinder, SpClient,
};
use rustify_player::{
    AbRepeatAction, EqConfig, Paces, Player, PlayerCommand, RepeatMode, Spectrum, TempoUnit,
    Transpose, VolumeLevel, BASIC, MAX_TRANSPOSE, PRO_FREQ,
};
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

fn default_mix_preset() -> String {
    "Auto".into()
}

fn default_mix_bars() -> u8 {
    4
}

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(default)]
pub(crate) struct MobileAudioPrefs {
    #[serde(default = "default_quality")]
    pub quality: String,
    #[serde(default = "default_quality")]
    pub download_quality: String,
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
    #[serde(default)]
    pub eq_saved: Vec<SavedEqPresetDto>,
    #[serde(default = "default_true")]
    pub connect_enabled: bool,
    pub private_session: bool,
    pub smart_shuffle: bool,
    #[serde(default = "default_true")]
    pub auto_advance: bool,
    #[serde(default = "default_true")]
    pub autoplay: bool,
    pub transpose: Transpose,
    pub paces: Paces,
    pub mix_enabled: bool,
    #[serde(default = "default_mix_preset")]
    pub mix_preset: String,
    #[serde(default = "default_mix_bars")]
    pub mix_bars: u8,
    #[serde(default = "default_effect")]
    pub mix_fx: String,
    #[serde(default = "default_effect")]
    pub mix_loop: String,
}

impl Default for MobileAudioPrefs {
    fn default() -> Self {
        Self {
            quality: default_quality(),
            download_quality: default_quality(),
            normalize: true,
            volume_level: default_volume_level(),
            eq_enabled: false,
            eq_pro: false,
            eq_gains: vec![0.0; 12],
            eq_auto_preamp: true,
            eq_preamp_db: 0.0,
            eq_effect: default_effect(),
            eq_preset: default_preset(),
            eq_saved: Vec::new(),
            connect_enabled: true,
            private_session: false,
            smart_shuffle: false,
            auto_advance: true,
            autoplay: true,
            transpose: Transpose::default(),
            paces: Paces::default(),
            mix_enabled: false,
            mix_preset: default_mix_preset(),
            mix_bars: default_mix_bars(),
            mix_fx: default_effect(),
            mix_loop: default_effect(),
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
            saved_presets: self.eq_saved.clone(),
        }
    }
}

#[derive(Clone, Debug, Default, Serialize, Deserialize)]
#[serde(default)]
pub(crate) struct MobileLastSession {
    pub account: String,
    pub context_uri: String,
    pub context_label: String,
    pub tracks: Vec<TrackDto>,
    pub index: usize,
    pub position_ms: u64,
}

#[derive(Clone, Debug, Default, Serialize, Deserialize)]
#[serde(default)]
pub(crate) struct LocalSearchHistory {
    pub items: Vec<RecentItemDto>,
    pub hidden: Vec<String>,
}

fn mobile_last_session_path() -> PathBuf {
    user_data::data_dir().join("mobile_last_session.json")
}

fn mobile_search_history_path() -> PathBuf {
    user_data::data_dir().join("mobile_search_history.json")
}

pub(crate) fn load_last_session(path: &Path) -> Option<MobileLastSession> {
    user_data::read_json_settings::<MobileLastSession>(path)
        .filter(|s| !s.tracks.is_empty() && s.index < s.tracks.len())
}

pub(crate) fn save_last_session(path: &Path, session: &MobileLastSession) {
    if let Ok(bytes) = serde_json::to_vec(session) {
        let _ = user_data::write_settings(path, &bytes);
    }
}

fn load_search_history(path: &Path) -> LocalSearchHistory {
    user_data::read_json_settings(path).unwrap_or_default()
}

fn save_search_history(path: &Path, history: &LocalSearchHistory) {
    if let Ok(bytes) = serde_json::to_vec(history) {
        let _ = user_data::write_settings(path, &bytes);
    }
}

pub(crate) fn merge_recent_searches(
    local: &[RecentItemDto],
    server: &[RecentItemDto],
    hidden: &[String],
) -> Vec<RecentItemDto> {
    let hidden_set: std::collections::HashSet<&str> = hidden.iter().map(String::as_str).collect();
    let mut seen = std::collections::HashSet::new();
    let mut out = Vec::new();
    for item in local.iter().chain(server.iter()) {
        if item.uri.is_empty()
            || hidden_set.contains(item.uri.as_str())
            || !seen.insert(item.uri.clone())
        {
            continue;
        }
        out.push(item.clone());
        if out.len() >= 50 {
            break;
        }
    }
    out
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
    Themes,
    Browse,
    Genre { uri: String },
    Recents,
    WhatsNew,
    Search { query: String },
    RecentSearches,
    SaveRecentSearch { item: RecentItemDto },
    RemoveRecentSearch { uri: String },
    ClearRecentSearches,
    SaveSession,
    Library,
    LikedSongs,
    Playlist { uri: String },
    Album { uri: String },
    Artist { uri: String },
    Show { uri: String },
    Lyrics { track_uri: String },
    TrackTempo { track_uri: String },
    CheckSaved { uris: Vec<String> },
    SetLiked { track_uri: String, liked: bool },
    SetLibrarySaved { uri: String, saved: bool },
    SetPinned { uri: String, pinned: bool },
    CreatePlaylist { name: String },
    AddToPlaylist { playlist_uri: String, track_uri: String },
    Radio { seed_uri: String },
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
    PlayNext { track: TrackDto },
    AddToQueue { track: TrackDto },
    MoveUpcoming { from: usize, to: usize },
    PlayUpcoming { index: usize },
    RemoveUpcoming { index: usize },
    ClearQueue,
    Stop,
    AudioSettings,
    EqSpectrum {
        #[serde(default)]
        pro: Option<bool>,
    },
    EqResponse,
    SaveEqPreset { name: String },
    DeleteEqPreset { name: String },
    SetAudioQuality { quality: String },
    SetDownloadQuality { quality: String },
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
    PlaybackExtras,
    SetPlaybackToggles {
        smart_shuffle: bool,
        auto_advance: bool,
        autoplay: bool,
    },
    SetTranspose {
        all: i8,
        #[serde(default)]
        track_uri: Option<String>,
        #[serde(default)]
        song_semitones: Option<i8>,
    },
    SetTempo {
        #[serde(default)]
        unit: Option<String>,
        #[serde(default)]
        all: Option<f32>,
        #[serde(default)]
        all_bpm: Option<f32>,
        #[serde(default)]
        clear_all_bpm: bool,
        #[serde(default)]
        vinyl: Option<bool>,
        #[serde(default)]
        track_uri: Option<String>,
        #[serde(default)]
        song_pace: Option<f32>,
    },
    SetPodcastPace { pace: f32 },
    SetAbRepeat { action: String },
    SetMix {
        context_uri: String,
        enabled: bool,
        #[serde(default = "default_mix_preset")]
        preset: String,
        #[serde(default = "default_mix_bars")]
        bars: u8,
        #[serde(default = "default_effect")]
        fx: String,
        #[serde(default = "default_effect")]
        loop_style: String,
    },
    StorageInfo,
    SetCacheLimit { mb: u64 },
    ClearCache,
    DownloadContext { uri: String, title: String, kind: String },
    DownloadStatus,
    RemoveDownload { uri: String },
    DownloadedLibrary,
    ExportTrack { track: TrackDto, folder: String },
    LocalFiles,
    ScanLocalFiles { folders: Vec<String> },
    ProxySettings,
    SetProxy {
        mode: String,
        #[serde(default)]
        host: String,
        #[serde(default)]
        port: u16,
        #[serde(default)]
        username: String,
        #[serde(default)]
        password: String,
    },
    ConnectStatus,
    SetConnect {
        enabled: bool,
        #[serde(default)]
        private_session: bool,
    },
    RefreshDevices,
    TransferPlayback { device_id: String },
    SetRemoteVolume { device_id: String, volume: f32 },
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
    spectrum: Mutex<(Spectrum, Vec<f32>)>,
    download_progress: Arc<Mutex<DownloadProgressDto>>,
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
    /// Mirrors active remote Spotify Connect devices (like desktop PC) when local isn't playing.
    /// Clears the one-shot notifier latch before reading so future transport changes still wake Android.
    pub fn snapshot(&self) -> PlayerSnapshotDto {
        let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
        match guard.as_ref() {
            Some(s) => {
                s.player.acknowledge_playback_change();
                let local = s.player.snapshot();
                if let Some(remote) = s.connect.remote_snapshot(&local) {
                    return remote;
                }
                PlayerSnapshotDto::from_state(&local)
            }
            None => PlayerSnapshotDto::signed_out(),
        }
    }

    fn persist_current_session(&self) {
        let payload = {
            let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
            let Some(s) = guard.as_ref() else { return };
            let snap = s.player.snapshot();
            let Some(cur) = snap.now_playing.as_ref() else { return };
            let mut tracks: Vec<TrackDto> = Vec::new();
            let mut index = 0usize;
            if let Some(ctx_list) = s.contexts.get(&snap.context_uri) {
                if let Some(pos) = ctx_list.iter().position(|t| t.uri == cur.uri) {
                    let start = pos.saturating_sub(15);
                    let end = (start + 50).min(ctx_list.len());
                    tracks = ctx_list[start..end].iter().map(TrackDto::from).collect();
                    index = pos - start;
                }
            }
            if tracks.is_empty() {
                tracks.push(TrackDto::from(cur));
                for up in snap.upcoming.iter().take(30) {
                    tracks.push(TrackDto::from(&up.track));
                }
                index = 0;
            }
            let position_ms = if snap.duration_ms > 0 && snap.position_ms >= snap.duration_ms {
                0
            } else {
                snap.position_ms
            };
            let account = s.username.clone().unwrap_or_default();
            let ctx_uri = if snap.context_uri.is_empty() {
                cur.uri.clone()
            } else {
                snap.context_uri.clone()
            };
            let ctx_label = if snap.context_label.is_empty() {
                cur.title.clone()
            } else {
                snap.context_label.clone()
            };
            Some((
                MobileLastSession {
                    account: account.clone(),
                    context_uri: ctx_uri.clone(),
                    context_label: ctx_label.clone(),
                    tracks,
                    index,
                    position_ms,
                },
                account,
                cur.uri.clone(),
                ctx_uri,
                ctx_label,
                position_ms,
            ))
        };
        if let Some((session, account, track_uri, ctx_uri, ctx_label, position_ms)) = payload {
            save_last_session(&mobile_last_session_path(), &session);
            let mut prefs = user_data::load_preferences();
            if !account.is_empty() {
                prefs.last_account = account;
            }
            prefs.last_track_uri = track_uri;
            prefs.last_context_uri = ctx_uri;
            prefs.last_context_label = ctx_label;
            prefs.last_position_ms = position_ms;
            let _ = user_data::save_preferences(&prefs);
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
        let prefs = user_data::load_preferences();
        let cache_limit_bytes = prefs.audio_cache_limit_mb.clamp(64, 16384) * 1024 * 1024;
        let cache = AudioCache::new(AudioCache::default_dir().dir(), cache_limit_bytes);
        let player = Player::spawn_with(session.clone(), cache);
        let on_change_cb = self.on_change.read().ok().and_then(|g| g.clone());
        if let Some(cb) = on_change_cb.clone() {
            player.on_playback_change(move || cb());
        }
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
        player.set_smart_shuffle(audio_prefs.smart_shuffle);
        player.set_auto_advance(audio_prefs.auto_advance);
        player.set_autoplay(audio_prefs.autoplay);
        player.normalize(audio_prefs.normalize_option());
        player.equalizer().configure(audio_prefs.to_eq_config());
        player.set_transpose(audio_prefs.transpose.clone());
        player.set_paces(audio_prefs.paces.clone());

        let mut restored_contexts: HashMap<String, Vec<Track>> = HashMap::new();
        if let Some(saved) = load_last_session(&mobile_last_session_path()) {
            let current_acct = username.as_deref().unwrap_or("");
            let account_ok = saved.account.is_empty()
                || current_acct.is_empty()
                || saved.account.eq_ignore_ascii_case(current_acct);
            if account_ok {
                let tracks: Vec<Track> = saved
                    .tracks
                    .into_iter()
                    .map(TrackDto::into_track)
                    .filter(|t| {
                        !local_files::is_local_uri(&t.uri)
                            || local_files::path_for_uri(&t.uri).is_some_and(|p| p.is_file())
                    })
                    .collect();
                if !tracks.is_empty() {
                    let idx = saved.index.min(tracks.len() - 1);
                    let pos = if tracks[idx].duration_ms > 0 {
                        saved.position_ms.min(tracks[idx].duration_ms.saturating_sub(1))
                    } else {
                        saved.position_ms
                    };
                    let uri = if saved.context_uri.is_empty() {
                        tracks[idx].uri.clone()
                    } else {
                        saved.context_uri.clone()
                    };
                    let label = if saved.context_label.is_empty() {
                        tracks[idx].title.clone()
                    } else {
                        saved.context_label.clone()
                    };
                    restored_contexts.insert(uri.clone(), tracks.clone());
                    player.send(PlayerCommand::Transfer {
                        label,
                        uri,
                        tracks,
                        index: idx,
                        position_ms: pos,
                        paused: true,
                    });
                }
            }
        }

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
            contexts: restored_contexts,
            audio_prefs,
            spectrum: Mutex::new((Spectrum::default(), Vec::new())),
            download_progress: Arc::new(Mutex::new(DownloadProgressDto::default())),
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
            Command::Themes => to_val(json!({ "themes": themes::all_color_themes() })),
            Command::Browse => {
                let (_, _, pf, _) = self.require_clients()?;
                let cards = self.run_async(catalog::load_browse(&pf))?;
                let out: Vec<BrowseCardDto> = cards.iter().map(BrowseCardDto::from).collect();
                to_val(json!({ "items": out }))
            }
            Command::Genre { uri } => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = self.run_async(catalog::load_genre(&pf, &uri))?;
                to_val(GenrePageDto::from(&page))
            }
            Command::Recents => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = self.run_async(catalog::load_recents(&pf, 0, 50))?;
                let items: Vec<RecentItemDto> = page.items.iter().map(RecentItemDto::from).collect();
                to_val(json!({ "items": items }))
            }
            Command::WhatsNew => {
                let (_, _, pf, _) = self.require_clients()?;
                let rows = self.run_async(catalog::load_whats_new(&pf))?;
                let items: Vec<Value> = rows
                    .iter()
                    .map(|(card, date)| json!({ "card": CardDto::from(card), "date": date }))
                    .collect();
                to_val(json!({ "items": items }))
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
            Command::RecentSearches => {
                let local = load_search_history(&mobile_search_history_path());
                let server: Vec<RecentItemDto> = match self.require_clients() {
                    Ok((_, _, pf, _)) => self
                        .run_async(catalog::load_recent_searches(&pf))
                        .unwrap_or_default()
                        .iter()
                        .map(RecentItemDto::from)
                        .collect(),
                    Err(_) => Vec::new(),
                };
                let items = merge_recent_searches(&local.items, &server, &local.hidden);
                Ok(json!({ "items": items }))
            }
            Command::SaveRecentSearch { item } => {
                if !item.uri.is_empty() && !local_files::is_local_uri(&item.uri) {
                    let path = mobile_search_history_path();
                    let mut hist = load_search_history(&path);
                    hist.hidden.retain(|u| u != &item.uri);
                    hist.items.retain(|x| x.uri != item.uri);
                    hist.items.insert(0, item.clone());
                    hist.items.truncate(50);
                    save_search_history(&path, &hist);
                    if let Ok((_, _, pf, _)) = self.require_clients() {
                        let uri = item.uri.clone();
                        self.rt.spawn(async move {
                            let _ = catalog::save_recent_searches(&pf, &[uri]).await;
                        });
                    }
                }
                Ok(json!({ "saved": true }))
            }
            Command::RemoveRecentSearch { uri } => {
                let path = mobile_search_history_path();
                let mut hist = load_search_history(&path);
                hist.items.retain(|x| x.uri != uri);
                if !uri.is_empty() && !hist.hidden.contains(&uri) {
                    hist.hidden.push(uri.clone());
                    if hist.hidden.len() > 200 {
                        let drop_n = hist.hidden.len() - 200;
                        hist.hidden.drain(0..drop_n);
                    }
                }
                save_search_history(&path, &hist);
                if !uri.is_empty() {
                    if let Ok((_, _, pf, _)) = self.require_clients() {
                        self.rt.spawn(async move {
                            let _ = catalog::remove_recent_searches(&pf, &[uri]).await;
                        });
                    }
                }
                Ok(json!({ "removed": true }))
            }
            Command::ClearRecentSearches => {
                let path = mobile_search_history_path();
                let mut hist = load_search_history(&path);
                let mut uris: Vec<String> = hist.items.iter().map(|i| i.uri.clone()).collect();
                if let Ok((_, _, pf, _)) = self.require_clients() {
                    if let Ok(server) = self.run_async(catalog::load_recent_searches(&pf)) {
                        for it in server {
                            if !uris.contains(&it.uri) {
                                uris.push(it.uri);
                            }
                        }
                    }
                    let remove_list = uris.clone();
                    if !remove_list.is_empty() {
                        self.rt.spawn(async move {
                            let _ = catalog::remove_recent_searches(&pf, &remove_list).await;
                        });
                    }
                }
                for u in uris {
                    if !u.is_empty() && !hist.hidden.contains(&u) {
                        hist.hidden.push(u);
                    }
                }
                hist.items.clear();
                save_search_history(&path, &hist);
                Ok(json!({ "cleared": true }))
            }
            Command::SaveSession => {
                self.persist_current_session();
                Ok(json!({ "saved": true }))
            }
            Command::Library => {
                let (_, _, pf, viewer) = self.require_clients()?;
                let lib = self.run_async(catalog::load_library_v3(&pf, viewer.as_deref()))?;
                to_val(LibraryDto::from(&lib))
            }
            Command::LikedSongs => {
                let (api, sp, _, viewer) = self.require_clients()?;
                let page = match self.run_async(catalog::load_liked_songs_for(&sp, &api, viewer.as_deref())) {
                    Ok(p) => p,
                    Err(e) => offline_playlist_fallback(catalog::COLLECTION_TRACKS_URI).ok_or(e)?,
                };
                self.cache_context(catalog::COLLECTION_TRACKS_URI, &page.tracks);
                self.cache_context(&page.uri, &page.tracks);
                to_val(PlaylistDto::from(&page))
            }
            Command::Playlist { uri } => {
                let (api, sp, _, viewer) = self.require_clients()?;
                let net_res = if uri == catalog::COLLECTION_TRACKS_URI || uri == catalog::LIKED_SONGS_URI {
                    self.run_async(catalog::load_liked_songs_for(&sp, &api, viewer.as_deref()))
                } else {
                    self.run_async(catalog::load_playlist_for(&sp, &api, &uri, viewer.as_deref()))
                };
                let page = match net_res {
                    Ok(p) => p,
                    Err(e) => offline_playlist_fallback(&uri).ok_or(e)?,
                };
                self.cache_context(&uri, &page.tracks);
                self.cache_context(&page.uri, &page.tracks);
                to_val(PlaylistDto::from(&page))
            }
            Command::Album { uri } => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = match self.run_async(catalog::load_album(&pf, &uri)) {
                    Ok(a) => a,
                    Err(e) => offline_album_fallback(&uri).ok_or(e)?,
                };
                self.cache_context(&uri, &page.tracks);
                to_val(AlbumDto::from(&page))
            }
            Command::Artist { uri } => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = self.run_async(catalog::load_artist(&pf, &uri))?;
                self.cache_context(&uri, &page.top_tracks);
                to_val(ArtistDto::from(&page))
            }
            Command::Show { uri } => {
                let (_, _, pf, _) = self.require_clients()?;
                let page = self.run_async(podcast::load_show(&pf, &uri, 0, 50))?;
                let tracks: Vec<Track> = page.episodes.iter().map(|e| e.as_track()).collect();
                self.cache_context(&uri, &tracks);
                to_val(ShowPageDto::from(&page))
            }
            Command::Lyrics { track_uri } => {
                if local_files::is_local_uri(&track_uri) {
                    if let Some(data) = local_files::path_for_uri(&track_uri)
                        .and_then(|p| local_files::lyrics(&p))
                    {
                        return to_val(LyricsDto::from_with_readings(&data, &[], false, false));
                    }
                    return to_val(empty_lyrics_dto());
                }
                let (api, _, _, _) = self.require_clients()?;
                let data = match self.run_async(lyrics::load_lyrics(&api, &track_uri)) {
                    Ok(d) => d,
                    Err(e) if is_lyrics_not_found(&e) => return to_val(empty_lyrics_dto()),
                    Err(e) => return Err(e),
                };
                let raw_lines: Vec<String> = data.lines.iter().map(|l| l.words.clone()).collect();
                let (want_furi, want_roman) =
                    readings::wanted(raw_lines.iter().map(String::as_str));
                let computed = if want_furi || want_roman {
                    readings::read(&raw_lines)
                } else {
                    Vec::new()
                };
                to_val(LyricsDto::from_with_readings(&data, &computed, want_furi, want_roman))
            }
            Command::TrackTempo { track_uri } => {
                let (_, sp, _, _) = self.require_clients()?;
                let map = self.run_async(sp.tempos(std::slice::from_ref(&track_uri)))?;
                let tempo = map.get(&track_uri).cloned().unwrap_or_default();
                if tempo.bpm > 0.0 {
                    let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    if let Some(s) = guard.as_mut() {
                        if s.audio_prefs.paces.record_bpm(&track_uri, tempo.bpm) {
                            s.player.set_paces(s.audio_prefs.paces.clone());
                        }
                    }
                }
                to_val(TrackTempoDto::from_tempo(track_uri, &tempo))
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
            Command::SetLibrarySaved { uri, saved } => {
                let (api, _, _, _) = self.require_clients()?;
                let uris = vec![uri];
                if saved {
                    self.run_async(actions::add_to_library(&api, &uris, None))?;
                } else {
                    self.run_async(actions::remove_from_library(&api, &uris))?;
                }
                Ok(json!({ "saved": saved }))
            }
            Command::SetPinned { uri, pinned } => {
                let (api, _, _, _) = self.require_clients()?;
                if pinned {
                    self.run_async(actions::pin_library_item(&api, &uri))?;
                } else {
                    self.run_async(actions::unpin_library_item(&api, &uri))?;
                }
                Ok(json!({ "pinned": pinned }))
            }
            Command::CreatePlaylist { name } => {
                let (api, _, _, viewer) = self.require_clients()?;
                let username = viewer.ok_or_else(|| "username unavailable".to_string())?;
                let clean = name.trim();
                if clean.is_empty() {
                    return Err("playlist name cannot be empty".into());
                }
                let uri = self.run_async(actions::create_playlist(
                    &api,
                    &username,
                    clean,
                    RootlistPosition::Top,
                ))?;
                Ok(json!({ "uri": uri, "name": clean }))
            }
            Command::AddToPlaylist { playlist_uri, track_uri } => {
                let (api, _, _, _) = self.require_clients()?;
                self.run_async(actions::add_to_playlist(
                    &api,
                    &playlist_uri,
                    &[track_uri],
                    PlaylistPosition::Bottom,
                    None,
                ))?;
                Ok(json!({ "added": true }))
            }
            Command::Radio { seed_uri } => {
                let (_, sp, _, _) = self.require_clients()?;
                let playlist_uri = self.run_async(sp.radio_playlist(&seed_uri))?;
                Ok(json!({ "uri": playlist_uri }))
            }
            Command::PlayContext { label, uri, tracks, start } => {
                // Prefer the full cached tracks in Rust to avoid large JNI copies and keep all artist URIs,
                // except for local files where Kotlin supplies filtered slices and Android MediaStore art URIs.
                let cached = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    guard.as_ref().and_then(|s| s.contexts.get(&uri).cloned())
                };
                let incoming: Vec<Track> = tracks.into_iter().map(TrackDto::into_track).collect();
                let resolved_tracks = if uri == "rustify:local" && !incoming.is_empty() {
                    incoming
                } else {
                    match cached {
                        Some(mut list) if !list.is_empty() => {
                            if !incoming.is_empty() {
                                let incoming_art: HashMap<&str, &rustify_core::catalog::ImageSet> =
                                    incoming
                                        .iter()
                                        .filter(|t| !t.art.sources.is_empty())
                                        .map(|t| (t.uri.as_str(), &t.art))
                                        .collect();
                                for t in &mut list {
                                    if t.art.sources.is_empty() {
                                        if let Some(art) = incoming_art.get(t.uri.as_str()) {
                                            t.art = (*art).clone();
                                        }
                                    }
                                }
                            }
                            list
                        }
                        _ => incoming,
                    }
                };
                if resolved_tracks.is_empty() {
                    return Err("no tracks available for context".into());
                }
                self.cache_context(&uri, &resolved_tracks);
                let player = self.require_player()?;
                player.play_context(label, uri, resolved_tracks, start);
                self.persist_current_session();
                to_val(self.snapshot())
            }
            Command::PlayTrack { track } => {
                let player = self.require_player()?;
                player.play_track(track.into_track());
                self.persist_current_session();
                to_val(self.snapshot())
            }
            Command::TogglePause => {
                let remote = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        let is_paused = s
                            .connect
                            .remote_snapshot(&local)
                            .is_some_and(|r| r.paused);
                        s.connect.set_paused(&target, !is_paused)?;
                        true
                    } else {
                        s.player.toggle_pause();
                        false
                    }
                };
                if !remote {
                    self.persist_current_session();
                }
                to_val(self.snapshot())
            }
            Command::SetPaused { paused } => {
                let remote = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        s.connect.set_paused(&target, paused)?;
                        true
                    } else {
                        s.player.send(PlayerCommand::SetPaused(paused));
                        false
                    }
                };
                if !remote {
                    self.persist_current_session();
                }
                to_val(self.snapshot())
            }
            Command::Next => {
                let remote = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        s.connect.skip(&target, 1)?;
                        true
                    } else {
                        s.player.next();
                        false
                    }
                };
                if !remote {
                    self.persist_current_session();
                }
                to_val(self.snapshot())
            }
            Command::Previous => {
                let remote = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        s.connect.skip(&target, -1)?;
                        true
                    } else {
                        s.player.previous();
                        false
                    }
                };
                if !remote {
                    self.persist_current_session();
                }
                to_val(self.snapshot())
            }
            Command::SeekMs { position_ms } => {
                let remote = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        s.connect.seek(&target, position_ms)?;
                        true
                    } else {
                        s.player.seek_ms(position_ms);
                        false
                    }
                };
                if !remote {
                    self.persist_current_session();
                }
                to_val(self.snapshot())
            }
            Command::SetVolume { volume } => {
                let clamped = volume.clamp(0.0, 1.0);
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                let local = s.player.snapshot();
                if let Some(target) = s.connect.active_remote_id(&local) {
                    s.connect.set_volume(&target, clamped)?;
                } else {
                    s.player.set_volume(clamped);
                }
                drop(guard);
                to_val(self.snapshot())
            }
            Command::ToggleShuffle => {
                let (remote, next) = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        let cur = s
                            .connect
                            .remote_snapshot(&local)
                            .is_some_and(|r| r.shuffle);
                        s.connect.set_shuffle(&target, !cur)?;
                        (true, !cur)
                    } else {
                        let next = !local.shuffle;
                        s.player.set_shuffle(next);
                        (false, next)
                    }
                };
                if !remote {
                    let mut prefs = user_data::load_preferences();
                    prefs.shuffle = next;
                    let _ = user_data::save_preferences(&prefs);
                }
                to_val(self.snapshot())
            }
            Command::CycleRepeat => {
                let (remote, next_str) = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    let local = s.player.snapshot();
                    if let Some(target) = s.connect.active_remote_id(&local) {
                        let cur = s
                            .connect
                            .remote_snapshot(&local)
                            .map(|r| r.repeat)
                            .unwrap_or_else(|| "off".into());
                        let (track, ctx, label) = match cur.as_str() {
                            "off" => (false, true, "context"),
                            "context" => (true, false, "track"),
                            _ => (false, false, "off"),
                        };
                        s.connect.set_repeat(&target, track, ctx)?;
                        (true, label)
                    } else {
                        let next = match local.repeat {
                            RepeatMode::Off => RepeatMode::Context,
                            RepeatMode::Context => RepeatMode::Track,
                            RepeatMode::Track => RepeatMode::Off,
                        };
                        s.player.set_repeat(next);
                        let label = match next {
                            RepeatMode::Off => "off",
                            RepeatMode::Context => "context",
                            RepeatMode::Track => "track",
                        };
                        (false, label)
                    }
                };
                if !remote {
                    let mut prefs = user_data::load_preferences();
                    prefs.repeat = next_str.into();
                    let _ = user_data::save_preferences(&prefs);
                }
                to_val(self.snapshot())
            }
            Command::PlayNext { track } => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                let local = s.player.snapshot();
                if let Some(target) = s.connect.active_remote_id(&local) {
                    s.connect.queue(&target, &track.uri, true)?;
                } else {
                    s.player.play_next(track.into_track());
                }
                drop(guard);
                to_val(self.snapshot())
            }
            Command::AddToQueue { track } => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                let local = s.player.snapshot();
                if let Some(target) = s.connect.active_remote_id(&local) {
                    s.connect.queue(&target, &track.uri, false)?;
                } else {
                    s.player.add_to_queue(track.into_track());
                }
                drop(guard);
                to_val(self.snapshot())
            }
            Command::MoveUpcoming { from, to } => {
                self.require_player()?.move_upcoming(from, to);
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
            Command::ClearQueue => {
                self.require_player()?.send(PlayerCommand::ClearQueue);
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
            Command::EqSpectrum { pro } => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let bars = if let Some(s) = guard.as_ref() {
                    let use_pro = pro.unwrap_or(s.audio_prefs.eq_pro);
                    let indices: &[usize] = if use_pro {
                        &[0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11]
                    } else {
                        &BASIC
                    };
                    let count = indices.len() * 5;
                    let edges = desktop_spectrum_edges(indices, count);
                    let mut sp = s.spectrum.lock().unwrap_or_else(|e| e.into_inner());
                    let (fft, levels) = &mut *sp;
                    if levels.len() != count {
                        levels.resize(count, 0.0);
                    }
                    fft.read(s.player.equalizer(), &edges, levels);
                    levels.clone()
                } else {
                    vec![0.0; if pro.unwrap_or(false) { 60 } else { 30 }]
                };
                Ok(json!({ "bars": bars }))
            }
            Command::EqResponse => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (cfg, rate) = match guard.as_ref() {
                    Some(s) => (s.audio_prefs.to_eq_config(), s.player.equalizer().sample_rate()),
                    None => (load_mobile_audio_prefs(&mobile_audio_prefs_path()).to_eq_config(), 48000),
                };
                drop(guard);
                let values = desktop_eq_response_db(&cfg, rate as f32, 128);
                Ok(json!({ "values": values }))
            }
            Command::SaveEqPreset { name } => {
                let clean = name.trim();
                if clean.is_empty() || clean.chars().count() > 24 || clean.chars().any(char::is_control) {
                    return Err("Enter a preset name of 1–24 characters".into());
                }
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    let entry = SavedEqPresetDto {
                        name: clean.to_string(),
                        pro: s.audio_prefs.eq_pro,
                        gains: s.audio_prefs.gains_12(),
                        auto_preamp: s.audio_prefs.eq_auto_preamp,
                        preamp_db: s.audio_prefs.eq_preamp_db,
                        effect: s.audio_prefs.eq_effect.clone(),
                    };
                    if let Some(slot) = s
                        .audio_prefs
                        .eq_saved
                        .iter_mut()
                        .find(|p| p.name.eq_ignore_ascii_case(clean))
                    {
                        *slot = entry;
                    } else {
                        s.audio_prefs.eq_saved.push(entry);
                    }
                    s.audio_prefs.eq_preset = clean.to_string();
                    let live = s.player.equalizer().preamp_db();
                    (s.audio_prefs.clone(), s.audio_prefs.to_dto(Some(live)))
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    let entry = SavedEqPresetDto {
                        name: clean.to_string(),
                        pro: p.eq_pro,
                        gains: p.gains_12(),
                        auto_preamp: p.eq_auto_preamp,
                        preamp_db: p.eq_preamp_db,
                        effect: p.eq_effect.clone(),
                    };
                    if let Some(slot) = p.eq_saved.iter_mut().find(|x| x.name.eq_ignore_ascii_case(clean)) {
                        *slot = entry;
                    } else {
                        p.eq_saved.push(entry);
                    }
                    p.eq_preset = clean.to_string();
                    let dto = p.to_dto(None);
                    (p, dto)
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                to_val(dto)
            }
            Command::DeleteEqPreset { name } => {
                let clean = name.trim();
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    s.audio_prefs
                        .eq_saved
                        .retain(|p| !p.name.eq_ignore_ascii_case(clean));
                    if s.audio_prefs.eq_preset.eq_ignore_ascii_case(clean) {
                        s.audio_prefs.eq_preset = "Custom".into();
                    }
                    let live = s.player.equalizer().preamp_db();
                    (s.audio_prefs.clone(), s.audio_prefs.to_dto(Some(live)))
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.eq_saved.retain(|x| !x.name.eq_ignore_ascii_case(clean));
                    if p.eq_preset.eq_ignore_ascii_case(clean) {
                        p.eq_preset = "Custom".into();
                    }
                    let dto = p.to_dto(None);
                    (p, dto)
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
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
            Command::SetDownloadQuality { quality } => {
                let q = quality_from_str(&quality)
                    .ok_or_else(|| format!("unknown download quality: {quality}"))?;
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let prefs = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.download_quality = quality_to_str(q).into();
                    s.audio_prefs.clone()
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.download_quality = quality_to_str(q).into();
                    p
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                Ok(json!({ "download_quality": quality_to_str(q) }))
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
            Command::PlaybackExtras => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let dto = match guard.as_ref() {
                    Some(s) => build_playback_extras(&s.audio_prefs, &s.player.snapshot()),
                    None => {
                        let p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                        build_playback_extras(&p, &rustify_player::PlayerState::default())
                    }
                };
                to_val(dto)
            }
            Command::SetPlaybackToggles { smart_shuffle, auto_advance, autoplay } => {
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.smart_shuffle = smart_shuffle;
                    s.audio_prefs.auto_advance = auto_advance;
                    s.audio_prefs.autoplay = autoplay;
                    s.player.set_smart_shuffle(smart_shuffle);
                    s.player.set_auto_advance(auto_advance);
                    s.player.set_autoplay(autoplay);
                    let dto = build_playback_extras(&s.audio_prefs, &s.player.snapshot());
                    (s.audio_prefs.clone(), dto)
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.smart_shuffle = smart_shuffle;
                    p.auto_advance = auto_advance;
                    p.autoplay = autoplay;
                    let dto = build_playback_extras(&p, &rustify_player::PlayerState::default());
                    (p, dto)
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                to_val(dto)
            }
            Command::SetTranspose { all, track_uri, song_semitones } => {
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    s.audio_prefs.transpose.all = all.clamp(-MAX_TRANSPOSE, MAX_TRANSPOSE);
                    if let (Some(uri), Some(semi)) = (track_uri.as_deref(), song_semitones) {
                        s.audio_prefs
                            .transpose
                            .set(uri, semi.clamp(-MAX_TRANSPOSE, MAX_TRANSPOSE));
                    }
                    s.player.set_transpose(s.audio_prefs.transpose.clone());
                    let dto = build_playback_extras(&s.audio_prefs, &s.player.snapshot());
                    (s.audio_prefs.clone(), dto)
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    p.transpose.all = all.clamp(-MAX_TRANSPOSE, MAX_TRANSPOSE);
                    let dto = build_playback_extras(&p, &rustify_player::PlayerState::default());
                    (p, dto)
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                to_val(dto)
            }
            Command::SetTempo { unit, all, all_bpm, clear_all_bpm, vinyl, track_uri, song_pace } => {
                let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let (prefs, dto) = if let Some(s) = guard.as_mut() {
                    let cur_uri = s.player.snapshot().now_playing.as_ref().map(|t| t.uri.clone());
                    let own_bpm = cur_uri
                        .as_deref()
                        .and_then(|u| s.audio_prefs.paces.bpms.get(u).copied());
                    if let Some(u) = unit.as_deref() {
                        let target = if u.eq_ignore_ascii_case("percent") {
                            TempoUnit::Percent
                        } else {
                            TempoUnit::Bpm
                        };
                        s.audio_prefs.paces.switch_unit(target, own_bpm);
                    }
                    if let Some(a) = all {
                        s.audio_prefs.paces.all = a.clamp(0.5, 1.5);
                    }
                    if clear_all_bpm {
                        s.audio_prefs.paces.all_bpm = None;
                    } else if let Some(b) = all_bpm {
                        s.audio_prefs.paces.all_bpm = Some(b.clamp(40.0, 240.0));
                    }
                    if let Some(v) = vinyl {
                        s.audio_prefs.paces.vinyl = v;
                    }
                    if let (Some(uri), Some(pace)) = (track_uri.as_deref(), song_pace) {
                        s.audio_prefs.paces.set(uri, pace);
                    }
                    s.player.set_paces(s.audio_prefs.paces.clone());
                    let dto = build_playback_extras(&s.audio_prefs, &s.player.snapshot());
                    (s.audio_prefs.clone(), dto)
                } else {
                    let mut p = load_mobile_audio_prefs(&mobile_audio_prefs_path());
                    if let Some(v) = vinyl {
                        p.paces.vinyl = v;
                    }
                    let dto = build_playback_extras(&p, &rustify_player::PlayerState::default());
                    (p, dto)
                };
                drop(guard);
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);
                to_val(dto)
            }
            Command::SetPodcastPace { pace } => {
                let p = pace.clamp(0.5, 3.0);
                self.require_player()?.send(PlayerCommand::SetPace(p));
                to_val(self.snapshot())
            }
            Command::SetAbRepeat { action } => {
                let player = self.require_player()?;
                let gen = player.snapshot().playback_generation;
                let act = match action.as_str() {
                    "set_a" => AbRepeatAction::SetStart,
                    "set_b" => AbRepeatAction::SetEnd,
                    _ => AbRepeatAction::Clear,
                };
                player.send(PlayerCommand::SetAbRepeat { generation: gen, action: act });
                to_val(self.snapshot())
            }
            Command::SetMix { context_uri, enabled, preset, bars, fx, loop_style } => {
                let (_, sp, _, _) = self.require_clients()?;
                let player = self.require_player()?;
                let snap = player.snapshot();
                let target_ctx = if context_uri.trim().is_empty() {
                    snap.context_uri.clone()
                } else {
                    context_uri
                };
                let (prefs, tracks) = {
                    let mut guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_mut().ok_or_else(|| "not signed in".to_string())?;
                    s.audio_prefs.mix_enabled = enabled;
                    s.audio_prefs.mix_preset = preset.clone();
                    s.audio_prefs.mix_bars = bars;
                    s.audio_prefs.mix_fx = fx.clone();
                    s.audio_prefs.mix_loop = loop_style.clone();
                    let list = s.contexts.get(&target_ctx).cloned().unwrap_or_default();
                    (s.audio_prefs.clone(), list)
                };
                save_mobile_audio_prefs(&mobile_audio_prefs_path(), &prefs);

                if !enabled {
                    player.send(PlayerCommand::SetMix {
                        context_uri: target_ctx,
                        blends: HashMap::new(),
                    });
                } else {
                    let is_auto = preset.trim().eq_ignore_ascii_case("auto");
                    let chosen = (!is_auto).then(|| build_mix_transition(&preset, bars, &fx, &loop_style));
                    let mut pairs: Vec<(Track, Track)> = Vec::new();
                    if let Some(cur) = snap.now_playing.clone() {
                        if let Some(next) = snap.upcoming.first() {
                            pairs.push((cur, next.track.clone()));
                        }
                    }
                    for win in tracks.windows(2).take(12) {
                        if !pairs
                            .iter()
                            .any(|(a, b)| a.uri == win[0].uri && b.uri == win[1].uri)
                        {
                            pairs.push((win[0].clone(), win[1].clone()));
                        }
                    }
                    let blends = self.rt.block_on(async {
                        let mut uris: Vec<String> = Vec::new();
                        for (a, b) in &pairs {
                            if !uris.contains(&a.uri) {
                                uris.push(a.uri.clone());
                            }
                            if !uris.contains(&b.uri) {
                                uris.push(b.uri.clone());
                            }
                        }
                        let tempos = tokio::time::timeout(
                            Duration::from_secs(10),
                            sp.tempos(&uris),
                        )
                        .await
                        .ok()
                        .and_then(Result::ok)
                        .unwrap_or_default();
                        let mut grids = HashMap::new();
                        for uri in uris.iter().take(6) {
                            if let Ok(Ok(g)) =
                                tokio::time::timeout(Duration::from_secs(6), sp.grid(uri)).await
                            {
                                grids.insert(uri.clone(), g);
                            }
                        }
                        let mut out = HashMap::new();
                        for (a, b) in &pairs {
                            let sa = Song {
                                duration_ms: a.duration_ms,
                                bpm: tempos.get(&a.uri).map_or(0.0, |t| t.bpm),
                                grid: grids.get(&a.uri),
                            };
                            let sb = Song {
                                duration_ms: b.duration_ms,
                                bpm: tempos.get(&b.uri).map_or(0.0, |t| t.bpm),
                                grid: grids.get(&b.uri),
                            };
                            if let Some(blend) = mix::plan(&sa, &sb, chosen.as_ref()) {
                                out.insert((a.uri.clone(), b.uri.clone()), blend);
                            }
                        }
                        out
                    });
                    player.send(PlayerCommand::SetMix {
                        context_uri: target_ctx,
                        blends,
                    });
                }
                to_val(build_playback_extras(&prefs, &player.snapshot()))
            }
            Command::StorageInfo => {
                let cache = AudioCache::default_dir();
                let cache_bytes = transient_cache_bytes(cache.dir());
                let prefs = user_data::load_preferences();
                let manifest = OfflineManifest::load_default();
                let mut uris: Vec<String> = manifest.playlists.keys().cloned().collect();
                uris.sort();
                to_val(StorageInfoDto {
                    cache_bytes,
                    cache_limit_mb: prefs.audio_cache_limit_mb,
                    downloaded_count: manifest.track_count(),
                    downloaded_uris: uris,
                })
            }
            Command::SetCacheLimit { mb } => {
                let clamped = mb.clamp(64, 8192);
                let mut prefs = user_data::load_preferences();
                prefs.audio_cache_limit_mb = clamped;
                let _ = user_data::save_preferences(&prefs);
                Ok(json!({ "cache_limit_mb": clamped }))
            }
            Command::ClearCache => {
                let cache = AudioCache::default_dir();
                // Remove only top-level transient `.ogg` / `.fmt` cache entries; keep `pinned/` intact.
                if let Ok(entries) = std::fs::read_dir(cache.dir()) {
                    for entry in entries.flatten() {
                        let p = entry.path();
                        if !p.is_file() {
                            continue;
                        }
                        let ext = p.extension().and_then(|e| e.to_str());
                        if matches!(ext, Some("ogg" | "fmt" | "tmp")) {
                            let _ = std::fs::remove_file(&p);
                        }
                    }
                }
                Ok(json!({ "cache_bytes": transient_cache_bytes(cache.dir()) }))
            }
            Command::DownloadContext { uri, title, kind } => {
                let (api, sp, pf, viewer) = self.require_clients()?;
                let (progress, dl_quality) = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                    (
                        s.download_progress.clone(),
                        quality_from_str(&s.audio_prefs.download_quality)
                            .unwrap_or(spclient::AudioQuality::Auto),
                    )
                };
                {
                    let mut p = progress.lock().unwrap_or_else(|e| e.into_inner());
                    if p.active {
                        return Err("A download is already in progress".into());
                    }
                    *p = DownloadProgressDto {
                        active: true,
                        uri: uri.clone(),
                        title: title.clone(),
                        done: 0,
                        total: 0,
                        error: None,
                    };
                }
                let prog_bg = progress.clone();
                let uri_bg = uri.clone();
                self.rt.spawn(async move {
                    let res = async {
                        let snapshot = if kind == "album" || uri_bg.starts_with("spotify:album:") {
                            let a = catalog::load_album(&pf, &uri_bg).await?;
                            OfflinePlaylist::from_album(&a)
                        } else if uri_bg == catalog::COLLECTION_TRACKS_URI
                            || uri_bg == catalog::LIKED_SONGS_URI
                        {
                            let p = catalog::load_liked_songs_for(&sp, &api, viewer.as_deref())
                                .await?;
                            OfflinePlaylist::from(&p)
                        } else {
                            let p = catalog::load_playlist_for(
                                &sp,
                                &api,
                                &uri_bg,
                                viewer.as_deref(),
                            )
                            .await?;
                            OfflinePlaylist::from(&p)
                        };
                        let uris = snapshot.download_uris();
                        {
                            let mut p = prog_bg.lock().unwrap_or_else(|e| e.into_inner());
                            p.title = snapshot.title.clone();
                            p.total = uris.len();
                        }
                        let cache = AudioCache::default_dir();
                        let dl_sp = SpClient::new(api.clone()).with_quality(dl_quality);
                        let mut saved = 0usize;
                        let mut failed = 0usize;
                        let mut last_err: Option<rustify_core::SpotifyError> = None;
                        for t_uri in &uris {
                            let track_res = if cache.is_pinned(t_uri) {
                                Ok(())
                            } else if let Some((fmt, data)) = cache.get_for_download(t_uri, dl_quality)
                            {
                                cache.put_pinned(t_uri, fmt, downloads::playable_ogg(&data))
                            } else {
                                match dl_sp.fetch_decrypted_ogg(t_uri).await {
                                    Ok((fmt, data)) => {
                                        cache.put_pinned(t_uri, fmt, downloads::playable_ogg(&data))
                                    }
                                    Err(e) => Err(e),
                                }
                            };
                            match track_res {
                                Ok(()) => saved += 1,
                                Err(e) => {
                                    failed += 1;
                                    last_err = Some(e);
                                }
                            }
                            let mut p = prog_bg.lock().unwrap_or_else(|e| e.into_inner());
                            p.done = saved + failed;
                        }
                        let mut manifest = OfflineManifest::load_default();
                        if saved == 0 && !uris.is_empty() {
                            // Prune any orphaned pins not belonging to existing saved manifests.
                            let keep: std::collections::HashSet<String> = manifest
                                .playlists
                                .values()
                                .flat_map(|pl| pl.download_uris())
                                .map(|u| AudioCache::pin_key(&u))
                                .collect();
                            cache.remove_pins_not_in(&keep);
                            return Err(last_err.unwrap_or_else(|| {
                                rustify_core::SpotifyError::Io(std::io::Error::other(
                                    "Could not download any tracks",
                                ))
                            }));
                        }
                        manifest.insert(snapshot);
                        manifest.save_default()?;
                        if failed > 0 {
                            let mut p = prog_bg.lock().unwrap_or_else(|e| e.into_inner());
                            p.error = Some(format!(
                                "Downloaded {saved} tracks ({failed} unavailable)"
                            ));
                        }
                        Ok::<(), rustify_core::SpotifyError>(())
                    }
                    .await;
                    let mut p = prog_bg.lock().unwrap_or_else(|e| e.into_inner());
                    p.active = false;
                    if let Err(e) = res {
                        p.error = Some(e.to_string());
                    }
                });
                let snap = progress.lock().unwrap_or_else(|e| e.into_inner()).clone();
                to_val(snap)
            }
            Command::DownloadStatus => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let snap = guard
                    .as_ref()
                    .map(|s| s.download_progress.lock().unwrap_or_else(|e| e.into_inner()).clone())
                    .unwrap_or_default();
                to_val(snap)
            }
            Command::RemoveDownload { uri } => {
                let cache = AudioCache::default_dir();
                let mut manifest = OfflineManifest::load_default();
                manifest
                    .remove_and_save(&uri, &cache, &OfflineManifest::default_path())
                    .map_err(|e| e.to_string())?;
                Ok(json!({ "removed": true }))
            }
            Command::DownloadedLibrary => {
                let manifest = OfflineManifest::load_default();
                to_val(LibraryDto::from(&manifest.library()))
            }
            Command::ExportTrack { track, folder } => {
                let (api, _, _, _) = self.require_clients()?;
                let dl_quality = {
                    let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                    guard
                        .as_ref()
                        .and_then(|s| quality_from_str(&s.audio_prefs.download_quality))
                        .unwrap_or(spclient::AudioQuality::Auto)
                };
                let core_track = track.into_track();
                if local_files::is_local_uri(&core_track.uri) {
                    return Err("Track is already a local file".into());
                }
                let dir = PathBuf::from(folder.trim());
                if dir.as_os_str().is_empty() {
                    return Err("Download folder is empty".into());
                }
                std::fs::create_dir_all(&dir).map_err(|e| format!("Could not create folder: {e}"))?;
                let cache = AudioCache::default_dir();
                let dl_sp = SpClient::new(api).with_quality(dl_quality);
                let (format, raw) = self.run_async(async {
                    if let Some(hit) = cache.get_for_download(&core_track.uri, dl_quality) {
                        Ok(hit)
                    } else {
                        dl_sp.fetch_decrypted_ogg(&core_track.uri).await
                    }
                })?;
                let clean = downloads::playable_ogg(&raw);
                let out_path = downloads::export_file_path(&dir, &core_track, format);
                downloads::write_export(&out_path, clean).map_err(|e| e.to_string())?;
                // Also register into local_files so the user can play exported tracks offline immediately.
                let _ = local_files::scan_and_register(&[dir]);
                Ok(json!({
                    "path": out_path.to_string_lossy(),
                    "file_name": out_path.file_name().and_then(|n| n.to_str()).unwrap_or(""),
                }))
            }
            Command::LocalFiles => {
                let entries = local_files::load_registry();
                let paths: HashMap<String, String> = entries
                    .iter()
                    .map(|f| (f.uri.clone(), f.path.to_string_lossy().into_owned()))
                    .collect();
                let tracks: Vec<Track> = entries.iter().map(local_files::LocalFile::as_track).collect();
                self.cache_context("rustify:local", &tracks);
                let dtos: Vec<TrackDto> = tracks.iter().map(TrackDto::from).collect();
                Ok(json!({ "tracks": dtos, "paths": paths }))
            }
            Command::ScanLocalFiles { folders } => {
                let scan_paths: Vec<PathBuf> = folders
                    .into_iter()
                    .map(|f| PathBuf::from(f.trim()))
                    .filter(|p| !p.as_os_str().is_empty() && p.exists())
                    .collect();
                if !scan_paths.is_empty() {
                    let _ = local_files::scan_and_register(&scan_paths);
                }
                let entries = local_files::load_registry();
                let paths: HashMap<String, String> = entries
                    .iter()
                    .map(|f| (f.uri.clone(), f.path.to_string_lossy().into_owned()))
                    .collect();
                let tracks: Vec<Track> = entries.iter().map(local_files::LocalFile::as_track).collect();
                self.cache_context("rustify:local", &tracks);
                let dtos: Vec<TrackDto> = tracks.iter().map(TrackDto::from).collect();
                Ok(json!({ "tracks": dtos, "paths": paths }))
            }
            Command::ProxySettings => to_val(ProxyDto::from(&proxy::current())),
            Command::SetProxy { mode, host, port, username, password } => {
                let settings = ProxySettings {
                    mode: proxy_mode_from_str(&mode),
                    host: host.trim().into(),
                    port,
                    username: username.trim().into(),
                    password,
                };
                proxy::set(settings.clone()).map_err(|e| e.to_string())?;
                // Rebuild active HTTP clients, Player loader, and Connect socket so traffic never bypasses the new proxy.
                let was_signed_in = self
                    .signed_in
                    .lock()
                    .unwrap_or_else(|e| e.into_inner())
                    .is_some();
                if was_signed_in {
                    if let Ok(session) = self.run_async(AuthSession::from_default()) {
                        self.activate_session(session);
                    }
                }
                to_val(ProxyDto::from(&settings))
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
                let local_paused = s.player.snapshot().paused;
                s.connect.transfer_to(device_id, local_paused)?;
                to_val(s.connect.snapshot())
            }
            Command::SetRemoteVolume { device_id, volume } => {
                let guard = self.signed_in.lock().unwrap_or_else(|e| e.into_inner());
                let s = guard.as_ref().ok_or_else(|| "not signed in".to_string())?;
                s.connect.set_volume(&device_id, volume)?;
                to_val(s.connect.snapshot())
            }
        }
    }
}

fn to_val<T: serde::Serialize>(value: T) -> Result<Value, String> {
    serde_json::to_value(value).map_err(|e| e.to_string())
}

pub(crate) fn is_lyrics_not_found(err: &str) -> bool {
    let lower = err.to_ascii_lowercase();
    lower.contains("404") || lower.contains("not found") || lower.contains("no lyrics")
}

fn empty_lyrics_dto() -> LyricsDto {
    LyricsDto {
        sync_type: "NONE".into(),
        provider: None,
        is_rtl: false,
        has_syllables: false,
        has_furigana: false,
        has_roman: false,
        lines: Vec::new(),
    }
}

pub(crate) fn offline_playlist_fallback_from(
    manifest: &OfflineManifest,
    uri: &str,
) -> Option<catalog::PlaylistPage> {
    let canon = downloads::canonical_uri(uri);
    manifest.playlists.get(&canon).map(|p| p.to_page())
}

pub(crate) fn offline_album_fallback_from(
    manifest: &OfflineManifest,
    uri: &str,
) -> Option<catalog::AlbumPage> {
    let canon = downloads::canonical_uri(uri);
    manifest.playlists.get(&canon).map(|p| p.to_album())
}

fn offline_playlist_fallback(uri: &str) -> Option<catalog::PlaylistPage> {
    offline_playlist_fallback_from(&OfflineManifest::load_default(), uri)
}

fn offline_album_fallback(uri: &str) -> Option<catalog::AlbumPage> {
    offline_album_fallback_from(&OfflineManifest::load_default(), uri)
}

/// Exact desktop frequency edge mapping (`crates/rustify/src/equalizer.rs::frequency`):
/// 5 reactive capsule bars per EQ band (30 in Basic, 60 in Pro).
pub(crate) fn desktop_spectrum_edges(indices: &[usize], bars: usize) -> Vec<f32> {
    let freq_at = |x: f32| -> f32 {
        let i = (x.floor().max(0.0) as usize).min(indices.len() - 2);
        let a = PRO_FREQ[indices[i]];
        let b = PRO_FREQ[indices[i + 1]];
        (a * (b / a).powf(x - i as f32)).clamp(16.0, 22000.0)
    };
    (0..=bars)
        .map(|k| freq_at(k as f32 / 5.0 - 0.5))
        .collect()
}

fn build_playback_extras(p: &MobileAudioPrefs, snap: &rustify_player::PlayerState) -> PlaybackExtrasDto {
    let cur_uri = snap.now_playing.as_ref().map(|t| t.uri.as_str()).unwrap_or("");
    PlaybackExtrasDto {
        smart_shuffle: p.smart_shuffle,
        auto_advance: p.auto_advance,
        autoplay: p.autoplay,
        transpose_all: p.transpose.all,
        transpose_song: if cur_uri.is_empty() { p.transpose.all } else { p.transpose.of(cur_uri) },
        pace_unit: if p.paces.unit == TempoUnit::Percent { "percent".into() } else { "bpm".into() },
        pace_all: p.paces.all,
        pace_all_bpm: p.paces.all_bpm,
        pace_song: if cur_uri.is_empty() { p.paces.all } else { p.paces.of(cur_uri) },
        vinyl: p.paces.vinyl,
        podcast_pace: snap.pace,
        mix_enabled: p.mix_enabled,
        mix_preset: p.mix_preset.clone(),
        mix_bars: p.mix_bars,
        mix_fx: p.mix_fx.clone(),
        mix_loop: p.mix_loop.clone(),
        download_quality: p.download_quality.clone(),
    }
}

pub(crate) fn build_mix_transition(preset: &str, bars: u8, fx: &str, loop_style: &str) -> Transition {
    let p = match preset.trim().to_ascii_lowercase().as_str() {
        "fade" => Preset::Fade,
        "rise" => Preset::Rise,
        "wave" => Preset::Wave,
        "melt" => Preset::Melt,
        "slam" => Preset::Slam,
        "dissolve" => Preset::Dissolve,
        "surge" => Preset::Surge,
        "afterglow" => Preset::Afterglow,
        "none" | "no_transition" => Preset::NoTransition,
        _ => Preset::Blend,
    };
    let mut t = p.transition();
    if matches!(bars, 2 | 4 | 8 | 16) {
        t.bars = bars;
    }
    t.effect = match fx.trim().to_ascii_lowercase().as_str() {
        "reverb_out_centre" | "reverb out center" | "reverb_center" => FxStyle::ReverbOutCentre,
        "reverb_cut_end" | "reverb cut end" | "reverb_cut" => FxStyle::ReverbCutEnd,
        _ => FxStyle::None,
    };
    t.looping = match loop_style.trim().to_ascii_lowercase().as_str() {
        "one_beat" | "1 beat loop" | "beat1" => LoopStyle::OneBeat,
        "two_beat" | "2 beat loop" | "beat2" => LoopStyle::TwoBeat,
        _ => LoopStyle::None,
    };
    t
}

/// Exact desktop frequency response curve (`crates/rustify/src/equalizer.rs::response_plot`)
/// across 20 Hz .. 20 kHz log-spaced points, including automatic or manual preamp gain.
pub(crate) fn desktop_eq_response_db(cfg: &EqConfig, sample_rate: f32, steps: usize) -> Vec<f32> {
    let n = steps.max(2);
    let freqs: Vec<f32> = (0..=n)
        .map(|k| 20.0 * 1000.0f32.powf(k as f32 / n as f32))
        .collect();
    let mut values = vec![0.0f32; freqs.len()];
    cfg.response_db(sample_rate.max(8000.0), &freqs, &mut values);
    values
}

/// Counts only clearable transient streaming cache files (`.ogg` / `.fmt`), excluding `pinned/` offline downloads.
pub(crate) fn transient_cache_bytes(path: &Path) -> u64 {
    let Ok(entries) = std::fs::read_dir(path) else {
        return 0;
    };
    let mut total = 0u64;
    for entry in entries.flatten() {
        let p = entry.path();
        if !p.is_file() {
            continue;
        }
        let ext = p.extension().and_then(|e| e.to_str());
        if matches!(ext, Some("ogg" | "fmt")) {
            total = total.saturating_add(entry.metadata().map_or(0, |m| m.len()));
        }
    }
    total
}

fn err_json(msg: String) -> String {
    serde_json::to_string(&ApiResponse::<Value>::err(msg))
        .unwrap_or_else(|_| r#"{"ok":false,"error":"internal serialization error"}"#.into())
}
