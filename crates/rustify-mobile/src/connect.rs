//! Spotify Connect receiver, controller, and playback history/presence sync for mobile.
//!
//! shortcut: keeps its own copy of the Connect protocol alongside `crates/rustify/src/connect/`
//! (sharing only `wire.proto`) so mobile PRs avoid touching desktop UI-coupled `crates/rustify`;
//! consolidate into a shared `rustify-connect` crate once upstream decouples desktop Connect.
//!
//! Implements:
//! 1. Play history (`gabo-receiver-service`), live social/Discord-Spotify presence (`presence2`),
//!    and Recently Played sync (`herodotus`).
//! 2. Live Spotify Connect via Dealer WebSocket + `connect-state/v1` (`DeviceType::SMARTPHONE`)
//!    so Rustify Android shows up in Spotify on PC/web/other devices and supports playback transfer.

use crate::dto::{ConnectDeviceDto, ConnectStateDto, PlayerSnapshotDto, TrackDto, UpcomingDto};
use base64::{engine::general_purpose::STANDARD, Engine};
use futures_util::{SinkExt, StreamExt};
use protobuf::{Message, MessageField};
use ring::digest::{digest, SHA1_FOR_LEGACY_USE_ONLY};
use rustify_core::catalog::{self, Track};
use rustify_core::{user_data, ApiClient, AuthSession, Pathfinder, SpClient};
use rustify_player::{Player, PlayerCommand, PlayerState, RepeatMode, UpcomingSource};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use std::collections::HashMap;
use std::io::Read;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, RwLock};
use std::time::{Duration, Instant};
use tokio::sync::{mpsc, watch};
use tokio::time::timeout;
use tokio_tungstenite::{
    tungstenite::{
        handshake::{client::generate_key, derive_accept_key},
        http::HeaderValue,
        protocol::Role,
        Message as Frame,
    },
    WebSocketStream,
};
use uuid::Uuid;

include!(concat!(env!("OUT_DIR"), "/connect/mod.rs"));
use wire::*;

const CONNECT_BASE: &str = "https://spclient.wg.spotify.com/connect-state/v1";
const EVENTS_URL: &str = "https://spclient.wg.spotify.com/gabo-receiver-service/v3/events/";
const PRESENCE_URL: &str = "https://spclient.wg.spotify.com/presence2/publish/user/";
const RESUME_URL: &str =
    "https://spclient.wg.spotify.com/herodotus/spotify.resumption.v1.ResumePointRevisionService/CreateResumePointRevision";

const CLIENT_ID_BYTES: [u8; 16] = [
    0x65, 0xb7, 0x08, 0x07, 0x3f, 0xc0, 0x48, 0x0e, 0xa9, 0x2a, 0x07, 0x72, 0x33, 0xca, 0x87, 0xbd,
];
const APP_ID_BYTES: [u8; 16] = [
    0x4c, 0x26, 0x9c, 0xe7, 0xad, 0xd4, 0x77, 0x76, 0xa4, 0x1a, 0xf1, 0x4c, 0xf6, 0x8d, 0x9c, 0xac,
];
const RETRY_WAIT: [Duration; 4] = [
    Duration::from_secs(2),
    Duration::from_secs(15),
    Duration::from_secs(60),
    Duration::from_secs(300),
];
const MAX_TICK: Duration = Duration::from_secs(2);

static DEVICE_NAME: RwLock<Option<String>> = RwLock::new(None);

pub fn set_device_name(name: Option<String>) {
    if let Some(clean) = name.map(|s| s.trim().to_string()).filter(|s| !s.is_empty()) {
        if let Ok(mut slot) = DEVICE_NAME.write() {
            *slot = Some(clean);
        }
    }
}

pub fn device_name() -> String {
    DEVICE_NAME
        .read()
        .ok()
        .and_then(|g| g.clone())
        .unwrap_or_else(|| "Rustify Android".into())
}

fn timestamp_ms() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_millis() as u64
}

type Socket = WebSocketStream<reqwest::Upgraded>;
type ConnectResult<T> = std::result::Result<T, &'static str>;

enum OutgoingReq {
    Refresh,
    Transfer {
        from_device_id: String,
        to_device_id: String,
        paused: bool,
    },
    Command {
        target: String,
        command: Value,
    },
    Volume {
        target: String,
        raw: u32,
    },
}

#[derive(Clone, Debug, Default)]
struct RemotePlaybackView {
    active_device_id: String,
    active_device_name: String,
    volume: f32,
    context_uri: String,
    context_label: String,
    now_playing: Option<TrackDto>,
    upcoming: Vec<UpcomingDto>,
    is_playing: bool,
    is_paused: bool,
    is_buffering: bool,
    timestamp_ms: i64,
    position_ms: i64,
    duration_ms: u64,
    playback_speed: f64,
    shuffle: bool,
    repeat_context: bool,
    repeat_track: bool,
}

impl RemotePlaybackView {
    fn position_at(&self, now_ms: u64) -> u64 {
        let mut pos = self.position_ms.max(0) as u64;
        if self.is_playing && !self.is_paused && !self.is_buffering && self.timestamp_ms > 0 {
            let elapsed = now_ms.saturating_sub(self.timestamp_ms as u64);
            let speed = if self.playback_speed > 0.0 { self.playback_speed } else { 1.0 };
            pos = pos.saturating_add((elapsed as f64 * speed) as u64);
        }
        if self.duration_ms > 0 {
            pos.min(self.duration_ms)
        } else {
            pos
        }
    }

    fn to_snapshot(&self) -> Option<PlayerSnapshotDto> {
        let track = self.now_playing.clone()?;
        let now = timestamp_ms();
        let is_active_playing = self.is_playing && !self.is_paused;
        let repeat = if self.repeat_track {
            "track"
        } else if self.repeat_context {
            "context"
        } else {
            "off"
        };
        Some(PlayerSnapshotDto {
            signed_in: true,
            now_playing: Some(track),
            context_uri: self.context_uri.clone(),
            context_label: self.context_label.clone(),
            is_playing: is_active_playing && !self.is_buffering,
            is_on: is_active_playing || self.is_buffering,
            paused: self.is_paused || !self.is_playing,
            audio_loading: self.is_buffering,
            position_ms: self.position_at(now),
            duration_ms: self.duration_ms,
            volume: self.volume,
            shuffle: self.shuffle,
            smart_shuffle: false,
            auto_advance: true,
            autoplay: true,
            repeat: repeat.into(),
            pace: 1.0,
            ab_a_ms: None,
            ab_b_ms: None,
            format_label: String::new(),
            sample_rate: 0,
            error: None,
            notice: None,
            upcoming: self.upcoming.clone(),
            is_remote: true,
            remote_device_name: (!self.active_device_name.is_empty())
                .then(|| self.active_device_name.clone()),
        })
    }
}

#[derive(Clone)]
struct Resolver {
    api: ApiClient,
    sp: SpClient,
    pf: Pathfinder,
    viewer: Option<String>,
}

pub(crate) fn is_valid_device_id(id: &str) -> bool {
    !id.is_empty()
        && id.len() <= 128
        && id
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_'))
}

pub struct ConnectHandle {
    enabled: watch::Sender<bool>,
    private: Arc<AtomicBool>,
    skip_delete: Arc<AtomicBool>,
    outgoing: mpsc::UnboundedSender<OutgoingReq>,
    state: watch::Receiver<ConnectStateDto>,
    state_tx: watch::Sender<ConnectStateDto>,
    remote: Arc<RwLock<Option<RemotePlaybackView>>>,
    device_id: String,
}

impl Drop for ConnectHandle {
    fn drop(&mut self) {
        self.stop();
    }
}

impl ConnectHandle {
    #[allow(clippy::too_many_arguments)]
    pub fn spawn(
        rt: &tokio::runtime::Handle,
        session: AuthSession,
        api: ApiClient,
        sp: SpClient,
        pf: Pathfinder,
        player: Player,
        enabled: bool,
        private_session: bool,
        on_change: Option<Arc<dyn Fn() + Send + Sync>>,
    ) -> Self {
        let device_id = user_data::stable_device_id();
        let (en_tx, en_rx) = watch::channel(enabled);
        let private = Arc::new(AtomicBool::new(private_session));
        let skip_delete = Arc::new(AtomicBool::new(false));
        let (out_tx, out_rx) = mpsc::unbounded_channel();
        let init_state = ConnectStateDto {
            enabled,
            private_session,
            connected: false,
            status: if enabled { "Connecting…".into() } else { "Off".into() },
            local_device_id: device_id.clone(),
            active_device_id: String::new(),
            devices: Vec::new(),
        };
        let (st_tx, st_rx) = watch::channel(init_state);
        let remote = Arc::new(RwLock::new(None));

        // 1. Always-on play history, Recently Played, and presence reporter while Connect is enabled.
        let ev_session = session.clone();
        let ev_player = player.clone();
        let ev_id = device_id.clone();
        let ev_on = en_rx.clone();
        let ev_priv = private.clone();
        rt.spawn(async move {
            run_event_sender(ev_session, ev_player, ev_id, ev_on, ev_priv).await;
        });

        // 2. Live Spotify Connect Dealer + state publisher loop.
        let resolver = Resolver {
            api,
            sp,
            pf,
            viewer: session.username(),
        };
        let loop_id = device_id.clone();
        let loop_priv = private.clone();
        let loop_skip_delete = skip_delete.clone();
        let loop_remote = remote.clone();
        let loop_st_tx = st_tx.clone();
        rt.spawn(async move {
            run_connect_loop(
                session,
                resolver,
                player,
                loop_id,
                en_rx,
                loop_priv,
                loop_skip_delete,
                out_rx,
                loop_st_tx,
                loop_remote,
                on_change,
            )
            .await;
        });

        Self {
            enabled: en_tx,
            private,
            skip_delete,
            outgoing: out_tx,
            state: st_rx,
            state_tx: st_tx,
            remote,
            device_id,
        }
    }

    pub fn snapshot(&self) -> ConnectStateDto {
        let mut dto = self.state.borrow().clone();
        dto.enabled = *self.enabled.borrow();
        dto.private_session = self.private.load(Ordering::Relaxed);
        dto.local_device_id = self.device_id.clone();
        dto
    }

    /// Returns the active remote Connect device ID (e.g. desktop PC) when Connect is online,
    /// local playback isn't active, and another device owns the cluster.
    pub fn active_remote_id(&self, local: &PlayerState) -> Option<String> {
        if !*self.enabled.borrow() || local.is_playing() || local.audio_loading {
            return None;
        }
        let st = self.state.borrow();
        if !st.connected || st.active_device_id.is_empty() || st.active_device_id == self.device_id {
            return None;
        }
        Some(st.active_device_id.clone())
    }

    pub fn remote_snapshot(&self, local: &PlayerState) -> Option<PlayerSnapshotDto> {
        let target = self.active_remote_id(local)?;
        let guard = self.remote.read().ok()?;
        let view = guard.as_ref()?;
        if view.active_device_id != target {
            return None;
        }
        view.to_snapshot()
    }

    pub fn set_options(&self, enabled: bool, private_session: bool) {
        self.private.store(private_session, Ordering::Relaxed);
        let _ = self.enabled.send(enabled);
    }

    pub fn refresh_devices(&self) {
        let _ = self.outgoing.send(OutgoingReq::Refresh);
    }

    fn send_remote_cmd(&self, target: &str, command: Value) -> Result<(), String> {
        if !*self.enabled.borrow() {
            return Err("Spotify Connect is turned off".into());
        }
        if !is_valid_device_id(target) {
            return Err("Invalid remote device".into());
        }
        self.outgoing
            .send(OutgoingReq::Command {
                target: target.into(),
                command,
            })
            .map_err(|_| "Connect service unavailable".to_string())
    }

    pub fn set_paused(&self, target: &str, paused: bool) -> Result<(), String> {
        self.send_remote_cmd(
            target,
            json!({"endpoint": if paused { "pause" } else { "resume" }}),
        )?;
        if let Ok(mut g) = self.remote.write() {
            if let Some(r) = g.as_mut().filter(|r| r.active_device_id == target) {
                let now = timestamp_ms();
                r.position_ms = r.position_at(now) as i64;
                r.timestamp_ms = now as i64;
                r.is_paused = paused;
                r.is_playing = true;
            }
        }
        Ok(())
    }

    pub fn seek(&self, target: &str, ms: u64) -> Result<(), String> {
        self.send_remote_cmd(
            target,
            json!({"endpoint": "seek_to", "value": ms, "position": ms}),
        )?;
        if let Ok(mut g) = self.remote.write() {
            if let Some(r) = g.as_mut().filter(|r| r.active_device_id == target) {
                r.position_ms = ms as i64;
                r.timestamp_ms = timestamp_ms() as i64;
            }
        }
        Ok(())
    }

    pub fn skip(&self, target: &str, step: i8) -> Result<(), String> {
        self.send_remote_cmd(
            target,
            json!({"endpoint": if step < 0 { "skip_prev" } else { "skip_next" }}),
        )
    }

    pub fn set_shuffle(&self, target: &str, on: bool) -> Result<(), String> {
        self.send_remote_cmd(
            target,
            json!({"endpoint": "set_shuffling_context", "value": on}),
        )?;
        if let Ok(mut g) = self.remote.write() {
            if let Some(r) = g.as_mut().filter(|r| r.active_device_id == target) {
                r.shuffle = on;
            }
        }
        Ok(())
    }

    pub fn set_repeat(&self, target: &str, track: bool, context: bool) -> Result<(), String> {
        self.send_remote_cmd(
            target,
            json!({"endpoint": "set_repeating_track", "value": track}),
        )?;
        self.send_remote_cmd(
            target,
            json!({"endpoint": "set_repeating_context", "value": context}),
        )?;
        if let Ok(mut g) = self.remote.write() {
            if let Some(r) = g.as_mut().filter(|r| r.active_device_id == target) {
                r.repeat_track = track;
                r.repeat_context = context;
            }
        }
        Ok(())
    }

    pub fn queue(&self, target: &str, uri: &str, next: bool) -> Result<(), String> {
        self.send_remote_cmd(
            target,
            json!({
                "endpoint": if next { "play_as_next_in_queue" } else { "add_to_queue" },
                "track": { "uri": uri },
            }),
        )
    }

    pub fn set_volume(&self, target: &str, volume: f32) -> Result<(), String> {
        if !*self.enabled.borrow() {
            return Err("Spotify Connect is turned off".into());
        }
        if !is_valid_device_id(target) {
            return Err("Invalid remote device".into());
        }
        let clamped = volume.clamp(0.0, 1.0);
        let raw = (clamped * 65535.0).round() as u32;
        self.outgoing
            .send(OutgoingReq::Volume {
                target: target.into(),
                raw,
            })
            .map_err(|_| "Connect service unavailable".to_string())?;
        if let Ok(mut g) = self.remote.write() {
            if let Some(r) = g.as_mut().filter(|r| r.active_device_id == target) {
                r.volume = clamped;
            }
        }
        self.state_tx.send_modify(|s| {
            if let Some(d) = s.devices.iter_mut().find(|d| d.id == target) {
                d.volume = clamped;
            }
        });
        Ok(())
    }

    pub fn transfer_to(&self, device_id: String, local_paused: bool) -> Result<(), String> {
        if !*self.enabled.borrow() {
            return Err("Spotify Connect is turned off".into());
        }
        if !is_valid_device_id(&device_id) {
            return Err("Invalid target device".into());
        }
        let st = self.state.borrow();
        let from = if st.active_device_id.is_empty() {
            self.device_id.clone()
        } else {
            st.active_device_id.clone()
        };
        if !is_valid_device_id(&from) {
            return Err("Invalid source device".into());
        }
        if from == device_id {
            return Ok(());
        }
        let paused = if from == self.device_id {
            local_paused
        } else {
            self.remote
                .read()
                .ok()
                .and_then(|g| g.as_ref().map(|r| r.is_paused || !r.is_playing))
                .unwrap_or(false)
        };
        drop(st);
        self.outgoing
            .send(OutgoingReq::Transfer {
                from_device_id: from,
                to_device_id: device_id,
                paused,
            })
            .map_err(|_| "Connect service unavailable".to_string())
    }

    pub fn stop(&self) {
        let _ = self.enabled.send(false);
    }

    /// Stops Connect without sending `DELETE devices/{id}` over the old client (used on proxy rebuild
    /// so the retiring socket never hits the old proxy or unregisters the replacement Connect session).
    pub fn stop_without_delete(&self) {
        self.skip_delete.store(true, Ordering::Relaxed);
        let _ = self.enabled.send(false);
    }
}

fn http_client() -> ConnectResult<reqwest::Client> {
    let mut headers = reqwest::header::HeaderMap::new();
    headers.insert("app-platform", HeaderValue::from_static("Win32"));
    rustify_core::proxy::client_builder()
        .timeout(Duration::from_secs(8))
        .pool_idle_timeout(Duration::from_secs(20))
        .redirect(reqwest::redirect::Policy::none())
        .default_headers(headers)
        .user_agent(rustify_core::client::SPOTIFY_USER_AGENT)
        .build()
        .map_err(|_| "HTTP unavailable")
}

fn device_info(id: &str, volume: f32, private: bool) -> DeviceInfo {
    let name = device_name();
    DeviceInfo {
        name: name.clone(),
        device_id: id.into(),
        device_type: DeviceType::SMARTPHONE.into(),
        device_software_version: rustify_core::client::SPOTIFY_DESKTOP_VERSION.into(),
        spirc_version: "3.2.6".into(),
        volume: (volume.clamp(0., 1.) * 65535.).round() as u32,
        can_play: true,
        is_private_session: private,
        client_id: "65b708073fc0480ea92a077233ca87bd".into(),
        brand: "Android".into(),
        model: name,
        license: "premium".into(),
        capabilities: MessageField::some(Capabilities {
            can_be_player: true,
            is_controllable: true,
            is_observable: true,
            volume_steps: 100,
            command_acks: true,
            needs_full_player_state: true,
            supports_playlist_v2: true,
            supports_transfer_command: true,
            supports_command_request: true,
            supports_set_options_command: true,
            supports_gzip_pushes: true,
            supports_ping_request: true,
            supported_types: vec!["audio/track".into(), "audio/episode".into()],
            ..Default::default()
        }),
        ..Default::default()
    }
}

fn initial_put_state(id: &str, volume: f32, private: bool) -> PutStateRequest {
    PutStateRequest {
        member_type: MemberType::CONNECT_STATE.into(),
        put_state_reason: PutStateReason::NEW_CONNECTION.into(),
        client_side_timestamp: timestamp_ms(),
        message_id: 1,
        device: MessageField::some(Device {
            device_info: MessageField::some(device_info(id, volume, private)),
            player_state: MessageField::some(RemoteState::new()),
            ..Default::default()
        }),
        ..Default::default()
    }
}

fn valid_id(id: &str) -> bool {
    id.len() == 22 && id.bytes().all(|c| c.is_ascii_alphanumeric())
}

fn is_playable_item_uri(uri: &str) -> bool {
    let Some((kind, id)) = uri.rsplit_once(':') else {
        return false;
    };
    matches!(kind, "spotify:track" | "spotify:episode") && valid_id(id)
}

fn controllable(s: &PlayerState) -> bool {
    s.now_playing
        .as_ref()
        .is_some_and(|t| is_playable_item_uri(&t.uri))
}

fn is_active_state(s: &PlayerState) -> bool {
    (s.is_playing() || s.audio_loading) && controllable(s)
}

fn provided_track(track: &Track, provider: &str, index: usize) -> ProvidedTrack {
    let mut metadata = HashMap::from([
        ("title".into(), track.title.clone()),
        ("artist_name".into(), track.artist_names.clone()),
        ("duration".into(), track.duration_ms.to_string()),
    ]);
    if let Some(album) = &track.album {
        metadata.insert("album_title".into(), album.name.clone());
    }
    if let Some(url) = track.art.pick(640) {
        if let Some(id) = url.strip_prefix("https://i.scdn.co/image/") {
            metadata.insert("image_url".into(), format!("spotify:image:{id}"));
        }
    }
    ProvidedTrack {
        uri: track.uri.clone(),
        uid: format!("{provider}:{index}"),
        metadata,
        provider: provider.into(),
        album_uri: track.album.as_ref().map(|a| a.uri.clone()).unwrap_or_default(),
        artist_uri: track.artists.first().map(|a| a.uri.clone()).unwrap_or_default(),
        ..Default::default()
    }
}

fn context_track(t: &ProvidedTrack) -> ContextTrack {
    ContextTrack {
        uri: t.uri.clone(),
        uid: t.uid.clone(),
        ..Default::default()
    }
}

fn build_transfer_data(remote: &RemoteState) -> TransferState {
    let mut page = ContextPage::new();
    page.tracks.push(context_track(&remote.track));
    let mut queue = Queue::new();
    for next in &remote.next_tracks {
        if next.provider == "queue" {
            queue.tracks.push(context_track(next));
        } else {
            page.tracks.push(context_track(next));
        }
    }
    TransferState {
        options: remote.options.clone(),
        playback: MessageField::some(Playback {
            timestamp: remote.timestamp,
            position_as_of_timestamp: remote.position_as_of_timestamp as i32,
            playback_speed: 1.,
            is_paused: remote.is_paused,
            current_track: MessageField::some(context_track(&remote.track)),
            ..Default::default()
        }),
        current_session: MessageField::some(Session {
            context: MessageField::some(PlaybackContext {
                uri: remote.context_uri.clone(),
                pages: vec![page],
                ..Default::default()
            }),
            current_uid: remote.track.uid.clone(),
            original_session_id: remote.session_id.clone(),
            ..Default::default()
        }),
        queue: MessageField::some(queue),
        logical_playback_identifier: remote.logical_playback_identifier.clone(),
        ..Default::default()
    }
}

fn playback_quality(
    quality: rustify_core::spclient::AudioQuality,
    format: Option<u32>,
    sample_rate: u32,
) -> PlaybackQuality {
    use rustify_core::spclient::AudioQuality;
    let (bitrate_level, hifi_status, bit_depth) = match format {
        Some(22) => (6, 2, 24),
        Some(16) => (5, 2, 16),
        Some(2) => (4, 1, 0),
        Some(1) => (3, 1, 0),
        Some(0) => (2, 1, 0),
        _ => (0, 1, 0),
    };
    let target = match quality {
        AudioQuality::Auto => bitrate_level,
        AudioQuality::Lossless => 5,
        AudioQuality::VeryHigh => 4,
        AudioQuality::High => 3,
        AudioQuality::Normal | AudioQuality::Low => 2,
    };
    PlaybackQuality {
        bitrate_level,
        strategy: 1,
        target_bitrate_level: target,
        target_bitrate_available: target != 0 && bitrate_level >= target,
        hifi_status,
        playing_sample_rate_hz: sample_rate as i32,
        playing_bit_depth: bit_depth,
        ..Default::default()
    }
}

struct Publisher {
    request: PutStateRequest,
    previous: Arc<PlayerState>,
    sent: Instant,
    dirty: bool,
    activating: bool,
    yielding: bool,
    revision: i64,
    needs_state_updates: bool,
    private: Arc<AtomicBool>,
}

impl Publisher {
    fn new(id: &str, s: Arc<PlayerState>, private: Arc<AtomicBool>) -> Self {
        let priv_on = private.load(Ordering::Relaxed);
        Self {
            request: initial_put_state(id, s.volume, priv_on),
            previous: s,
            sent: Instant::now(),
            dirty: false,
            activating: false,
            yielding: false,
            revision: 0,
            needs_state_updates: false,
            private,
        }
    }

    fn registration(&mut self, volume: f32) -> PutStateRequest {
        let priv_on = self.private.load(Ordering::Relaxed);
        let id = self.request.device.device_info.device_id.clone();
        self.request.device.mut_or_insert_default().device_info.mut_or_insert_default().is_private_session = priv_on;
        initial_put_state(&id, volume, priv_on)
    }

    fn acknowledge(&mut self, from: String, message: u32) {
        self.request.last_command_sent_by_device_id = from;
        self.request.last_command_message_id = message;
        self.dirty = true;
    }

    fn activate(&mut self) {
        self.yielding = false;
        self.activating = true;
    }

    fn registered(&mut self, cluster: &Cluster) -> bool {
        self.request.last_command_sent_by_device_id.clear();
        self.request.last_command_message_id = 0;
        self.revision = i64::MIN;
        self.dirty = true;
        self.observe(cluster)
    }

    fn observe(&mut self, cluster: &Cluster) -> bool {
        if cluster.changed_timestamp_ms <= self.revision {
            return false;
        }
        self.revision = cluster.changed_timestamp_ms;
        if cluster.needs_state_updates && !self.needs_state_updates && self.request.is_active {
            self.dirty = true;
        }
        self.needs_state_updates = cluster.needs_state_updates;
        if self.request.is_active
            && !self.activating
            && !self.yielding
            && !cluster.active_device_id.is_empty()
            && cluster.active_device_id != self.request.device.device_info.device_id
        {
            self.yielding = true;
            self.dirty = true;
            return true;
        }
        false
    }

    fn update(&mut self, s: Arc<PlayerState>) -> bool {
        let priv_on = self.private.load(Ordering::Relaxed);
        if self.request.device.device_info.is_private_session != priv_on {
            self.request
                .device
                .mut_or_insert_default()
                .device_info
                .mut_or_insert_default()
                .is_private_session = priv_on;
            self.dirty = true;
        }
        let old = &self.previous;
        let was_active = self.request.is_active;
        if self.yielding && is_active_state(&s) {
            return false;
        }
        if self.activating && !is_active_state(&s) && !s.paused && s.error.is_none() {
            return false;
        }
        let is_active = !self.yielding
            && (is_active_state(&s)
                || (s.paused && (was_active || self.activating) && controllable(&s)));
        self.yielding = false;
        self.activating = false;
        let elapsed = self.sent.elapsed().as_millis() as u64;
        let expected = old
            .position_ms
            .saturating_add(if old.is_playing() { elapsed } else { 0 });
        let changed_track = old.now_playing.as_ref().map(|t| &t.uri)
            != s.now_playing.as_ref().map(|t| &t.uri)
            || old.finished_serial != s.finished_serial
            || old.context_index != s.context_index;
        let changed_queue = !Arc::ptr_eq(&old.upcoming, &s.upcoming);
        let changed = changed_track
            || changed_queue
            || old.context_uri != s.context_uri
            || old.paused != s.paused
            || old.playing != s.playing
            || old.audio_loading != s.audio_loading
            || old.shuffle != s.shuffle
            || old.repeat != s.repeat
            || s.position_ms.abs_diff(expected) > 800
            || (s.is_playing() && elapsed > 30_000);
        if !self.dirty && was_active == is_active && !(is_active && changed) && s.volume == old.volume {
            return false;
        }

        let r = &mut self.request;
        r.message_id = r.message_id.wrapping_add(1);
        r.client_side_timestamp = timestamp_ms();
        r.put_state_reason = if was_active && !is_active {
            PutStateReason::BECAME_INACTIVE
        } else if old.volume != s.volume && (!is_active || !changed) {
            PutStateReason::VOLUME_CHANGED
        } else {
            PutStateReason::PLAYER_STATE_CHANGED
        }
        .into();
        let dev = r.device.mut_or_insert_default();
        dev.device_info.mut_or_insert_default().volume =
            (s.volume.clamp(0., 1.) * 65535.).round() as u32;
        r.is_active = is_active;

        if is_active {
            let t = s.now_playing.as_ref().unwrap();
            let p = dev.player_state.mut_or_insert_default();
            if !was_active || old.context_uri != s.context_uri {
                p.session_id = Uuid::new_v4().to_string();
            }
            if !was_active || changed_track {
                p.playback_id = Uuid::new_v4().simple().to_string();
                p.logical_playback_identifier = p.playback_id.clone();
                r.started_playing_at = r.client_side_timestamp;
                r.has_been_playing_for_ms = 0;
            } else if old.is_playing() {
                r.has_been_playing_for_ms = r.has_been_playing_for_ms.saturating_add(elapsed);
            }
            p.timestamp = r.client_side_timestamp as i64;
            p.context_uri = if s.context_uri.starts_with("spotify:")
                && !s.context_uri.starts_with("spotify:local")
            {
                s.context_uri.clone()
            } else {
                t.uri.clone()
            };
            p.context_url = format!("context://{}", p.context_uri);
            let ctx_uri = p.context_uri.clone();
            p.track = MessageField::some(provided_track(t, "context", s.context_index));
            if let Some(track) = p.track.as_mut() {
                track.metadata.insert("context_uri".into(), ctx_uri.clone());
                track.metadata.insert("requested_uri".into(), t.uri.clone());
                track.metadata.insert("track_player".into(), "audio".into());
                track.metadata.insert("media.type".into(), "audio".into());
                track
                    .metadata
                    .insert("playback_speed".into(), format!("{:.6}", s.speed()));
            }
            p.context_metadata.insert("uri".into(), ctx_uri);
            p.context_metadata
                .insert("play_source".into(), "local_play".into());
            if !s.context_label.is_empty() {
                p.context_metadata
                    .insert("context_description".into(), s.context_label.clone());
            }
            p.play_origin = MessageField::some(PlayOrigin {
                feature_identifier: "partner_api_client".into(),
                referrer_identifier: "app_integration".into(),
                ..Default::default()
            });
            p.playback_quality = MessageField::some(playback_quality(
                rustify_core::spclient::audio_quality(),
                s.stream_format,
                s.sample_rate,
            ));
            p.index = MessageField::some(ContextIndex {
                track: s.context_index as u32,
                ..Default::default()
            });
            p.position_as_of_timestamp = s.position_ms as i64;
            p.position = p.position_as_of_timestamp;
            p.duration = s.duration_ms as i64;
            p.playback_speed = s.speed() as f64;
            p.is_playing = true;
            p.is_paused = s.paused;
            p.is_buffering = s.audio_loading;
            p.options = MessageField::some(ContextPlayerOptions {
                shuffling_context: s.shuffle,
                repeating_track: s.repeat == RepeatMode::Track,
                repeating_context: s.repeat == RepeatMode::Context,
                ..Default::default()
            });
            if !was_active || changed_queue || changed_track {
                p.queue_revision = Uuid::new_v4().simple().to_string();
                p.next_tracks = s
                    .upcoming
                    .iter()
                    .filter(|n| is_playable_item_uri(&n.track.uri))
                    .take(20)
                    .map(|n| {
                        let (provider, index) = match n.source {
                            UpcomingSource::UserQueue(i) => ("queue", i),
                            UpcomingSource::Context(i) => ("context", i),
                            UpcomingSource::Autoplay(i) => ("autoplay", i),
                        };
                        provided_track(&n.track, provider, index)
                    })
                    .collect();
            }
            dev.transfer_data = build_transfer_data(p).write_to_bytes().unwrap_or_default();
        } else {
            dev.player_state = MessageField::some(RemoteState::new());
            dev.transfer_data.clear();
            r.started_playing_at = 0;
            r.has_been_playing_for_ms = 0;
        }
        self.sent = Instant::now();
        self.previous = s;
        self.dirty = false;
        true
    }
}

fn decode_payload(value: &Value) -> Option<Vec<u8>> {
    const LIMIT: usize = 2 * 1024 * 1024;
    let encoded = value.as_str()?;
    if encoded.len() > LIMIT * 2 {
        return None;
    }
    let data = STANDARD.decode(encoded).ok()?;
    if !data.starts_with(&[0x1f, 0x8b]) {
        return (data.len() <= LIMIT).then_some(data);
    }
    let mut out = Vec::new();
    flate2::read::GzDecoder::new(&data[..])
        .take(LIMIT as u64 + 1)
        .read_to_end(&mut out)
        .ok()?;
    (out.len() <= LIMIT).then_some(out)
}

fn parse_dealer_command(v: &Value) -> Option<Value> {
    if let Some(data) = v["payload"].get("compressed") {
        let bytes = decode_payload(data)?;
        return serde_json::from_slice(&bytes).ok();
    }
    if let Some(obj) = v["payload"].as_object() {
        return Some(Value::Object(obj.clone()));
    }
    let bytes = decode_payload(&v["payload"])?;
    serde_json::from_slice(&bytes).ok()
}

fn device_kind_str(raw: i32) -> &'static str {
    match raw {
        1 => "computer",
        2 => "tablet",
        3 => "smartphone",
        4 => "speaker",
        5 => "tv",
        6 => "avr",
        7 => "stb",
        8 => "audio_dongle",
        9 => "game_console",
        10 => "cast_video",
        11 => "cast_audio",
        12 => "automobile",
        13 => "smartwatch",
        14 => "chromebook",
        _ => "other",
    }
}

fn shown_device_name(d: &DeviceInfo) -> String {
    d.device_aliases
        .values()
        .filter(|a| !a.display_name.trim().is_empty())
        .min_by_key(|a| (a.id != d.selected_alias_id, a.is_group, a.id))
        .map(|a| a.display_name.clone())
        .or_else(|| (!d.name.is_empty()).then(|| d.name.clone()))
        .unwrap_or_else(|| "Device".into())
}

fn cluster_to_devices(c: &Cluster, local_id: &str) -> Vec<ConnectDeviceDto> {
    let mut list: Vec<ConnectDeviceDto> = c
        .device
        .iter()
        .filter(|(_, d)| !d.is_offline)
        .map(|(id, d)| {
            let caps = &d.capabilities;
            ConnectDeviceDto {
                id: id.clone(),
                name: shown_device_name(d),
                kind: device_kind_str(d.device_type.enum_value_or_default() as i32).into(),
                is_active: id == &c.active_device_id,
                is_self: id == local_id,
                can_transfer: d.can_play
                    && !d.is_offline
                    && d.disallow_transfer_reasons.is_empty()
                    && !caps.connect_disabled,
                volume: (d.volume.min(65535) as f32) / 65535.0,
            }
        })
        .collect();
    list.sort_by(|a, b| {
        b.is_active
            .cmp(&a.is_active)
            .then_with(|| b.is_self.cmp(&a.is_self))
            .then_with(|| a.name.to_lowercase().cmp(&b.name.to_lowercase()))
    });
    list
}

#[derive(Clone)]
struct ConnectClient {
    connection: String,
    id: String,
    session: AuthSession,
    http: reqwest::Client,
}

impl ConnectClient {
    async fn proto_request(
        &self,
        method: reqwest::Method,
        path: &str,
        body: Vec<u8>,
    ) -> ConnectResult<Vec<u8>> {
        let token = self.session.token().await.map_err(|_| "Sign in again")?;
        let resp = self
            .http
            .request(method, format!("{CONNECT_BASE}/{path}"))
            .bearer_auth(&token)
            .header("X-Spotify-Connection-Id", &self.connection)
            .header("Content-Type", "application/x-protobuf")
            .header("Accept", "application/x-protobuf")
            .header(reqwest::header::CONTENT_LENGTH, body.len())
            .body(body)
            .send()
            .await
            .map_err(|_| "Connect unavailable")?;
        match resp.status().as_u16() {
            200..=299 => resp
                .bytes()
                .await
                .map(|b| b.to_vec())
                .map_err(|_| "Incomplete response"),
            401 => {
                let _ = self.session.refresh_after_unauthorized(&token).await;
                Err("Refreshing session")
            }
            403 => Err("Connect access denied"),
            429 => Err("Rate limited"),
            _ => Err("Connect request failed"),
        }
    }

    async fn put_state(&self, state: &PutStateRequest) -> ConnectResult<Cluster> {
        let body = state.write_to_bytes().map_err(|_| "Invalid state")?;
        let data = self
            .proto_request(reqwest::Method::PUT, &format!("devices/{}", self.id), body)
            .await?;
        Cluster::parse_from_bytes(&data).map_err(|_| "Invalid cluster")
    }

    async fn get_cluster(&self) -> ConnectResult<Cluster> {
        let data = self
            .proto_request(
                reqwest::Method::GET,
                &format!("cluster?device_id={}", self.id),
                Vec::new(),
            )
            .await?;
        Cluster::parse_from_bytes(&data).map_err(|_| "Invalid cluster")
    }

    async fn json_request(
        &self,
        method: reqwest::Method,
        path: &str,
        body: &Value,
    ) -> ConnectResult<()> {
        let token = self.session.token().await.map_err(|_| "Sign in again")?;
        let resp = self
            .http
            .request(method, format!("{CONNECT_BASE}/{path}"))
            .bearer_auth(&token)
            .header("X-Spotify-Connection-Id", &self.connection)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .json(body)
            .send()
            .await
            .map_err(|_| "Connect unavailable")?;
        match resp.status().as_u16() {
            200..=299 => Ok(()),
            401 => {
                let _ = self.session.refresh_after_unauthorized(&token).await;
                Err("Refreshing session")
            }
            403 => Err("Connect access denied"),
            429 => Err("Rate limited"),
            _ => Err("Connect request failed"),
        }
    }

    async fn send_command(&self, target: &str, cmd: &Value) -> ConnectResult<()> {
        let body = json!({
            "command": cmd,
            "connection_type": "CONNECT",
            "intent_id": Uuid::new_v4().to_string(),
        });
        self.json_request(
            reqwest::Method::POST,
            &format!("player/command/from/{}/to/{target}", self.id),
            &body,
        )
        .await
    }

    async fn set_volume(&self, target: &str, raw: u32) -> ConnectResult<()> {
        let body = json!({
            "volume": raw.min(65535),
            "connection_type": "CONNECT",
        });
        self.json_request(
            reqwest::Method::PUT,
            &format!("connect/volume/from/{}/to/{target}", self.id),
            &body,
        )
        .await
    }

    async fn transfer(&self, from: &str, to: &str, paused: bool) -> ConnectResult<()> {
        let body = json!({
            "transfer_options": {
                "restore_paused": if paused { "pause" } else { "resume" },
                "restore_position": "extrapolate",
            }
        });
        self.json_request(
            reqwest::Method::POST,
            &format!("connect/transfer/from/{from}/to/{to}"),
            &body,
        )
        .await
    }

    async fn delete_device(&self) {
        let _ = self
            .proto_request(reqwest::Method::DELETE, &format!("devices/{}", self.id), Vec::new())
            .await;
    }
}

async fn open_dealer(session: &AuthSession, id: &str) -> ConnectResult<(Socket, ConnectClient)> {
    let token = session.token().await.map_err(|_| "Sign in again")?;
    let mut url = reqwest::Url::parse("https://dealer.g2.spotify.com:443/").unwrap();
    url.query_pairs_mut().append_pair("access_token", &token);
    let upgrade_http = rustify_core::proxy::client_builder()
        .http1_only()
        .timeout(Duration::from_secs(15))
        .redirect(reqwest::redirect::Policy::none())
        .build()
        .map_err(|_| "HTTP unavailable")?;
    let key = generate_key();
    let response = upgrade_http
        .get(url)
        .header("Connection", "Upgrade")
        .header("Upgrade", "websocket")
        .header("Sec-WebSocket-Version", "13")
        .header("Sec-WebSocket-Key", &key)
        .header("User-Agent", rustify_core::client::SPOTIFY_USER_AGENT)
        .header("App-Platform", "Win32")
        .header("Spotify-App-Version", rustify_core::client::SPOTIFY_DESKTOP_VERSION)
        .send()
        .await
        .map_err(|_| "Dealer unavailable")?;
    let accept = response.headers().get("Sec-WebSocket-Accept");
    if response.status() != reqwest::StatusCode::SWITCHING_PROTOCOLS
        || accept.is_none_or(|a| a.as_bytes() != derive_accept_key(key.as_bytes()).as_bytes())
    {
        return Err("Dealer unavailable");
    }
    let upgraded = response.upgrade().await.map_err(|_| "Dealer unavailable")?;
    let mut socket = WebSocketStream::from_raw_socket(upgraded, Role::Client, None).await;
    let hello = recv_json(&mut socket).await?;
    let connection = hello["headers"]["Spotify-Connection-Id"]
        .as_str()
        .filter(|s| !s.is_empty())
        .ok_or("Missing connection ID")?
        .to_string();
    let client = ConnectClient {
        connection,
        id: id.into(),
        session: session.clone(),
        http: http_client()?,
    };
    Ok((socket, client))
}

async fn recv_json(socket: &mut Socket) -> ConnectResult<Value> {
    loop {
        match socket.next().await {
            Some(Ok(Frame::Text(text))) => {
                if let Ok(v) = serde_json::from_str(&text) {
                    return Ok(v);
                }
            }
            Some(Ok(Frame::Ping(_))) => {
                socket.flush().await.map_err(|_| "Disconnected")?;
            }
            Some(Ok(Frame::Pong(_))) => return Ok(json!({"type": "pong"})),
            Some(Ok(Frame::Close(_))) => return Err("Dealer closed"),
            Some(Ok(_)) => continue,
            _ => return Err("Disconnected"),
        }
    }
}

async fn send_json(socket: &mut Socket, val: Value) -> ConnectResult<()> {
    timeout(
        Duration::from_secs(5),
        socket.send(Frame::Text(val.to_string().into())),
    )
    .await
    .map_err(|_| "Send timeout")?
    .map_err(|_| "Disconnected")
}

async fn wait_enabled_state(rx: &mut watch::Receiver<bool>, want: bool) -> bool {
    rx.wait_for(|v| *v == want).await.is_ok()
}

#[allow(clippy::too_many_arguments)]
async fn run_connect_loop(
    session: AuthSession,
    resolver: Resolver,
    player: Player,
    device_id: String,
    mut enabled: watch::Receiver<bool>,
    private: Arc<AtomicBool>,
    skip_delete: Arc<AtomicBool>,
    mut outgoing: mpsc::UnboundedReceiver<OutgoingReq>,
    view: watch::Sender<ConnectStateDto>,
    remote: Arc<RwLock<Option<RemotePlaybackView>>>,
    on_change: Option<Arc<dyn Fn() + Send + Sync>>,
) {
    let mut publisher = Publisher::new(&device_id, player.snapshot(), private.clone());
    let mut backoff = Duration::from_secs(2);

    loop {
        if enabled.has_changed().is_err() {
            return;
        }
        if !*enabled.borrow() {
            if let Ok(mut g) = remote.write() {
                *g = None;
            }
            view.send_modify(|s| {
                s.enabled = false;
                s.connected = false;
                s.status = "Off".into();
                s.devices.clear();
            });
            if let Some(cb) = &on_change {
                cb();
            }
            if !wait_enabled_state(&mut enabled, true).await {
                return;
            }
            backoff = Duration::from_secs(2);
        }

        view.send_modify(|s| {
            s.enabled = true;
            s.status = "Connecting…".into();
        });

        let open_res = tokio::select! {
            ok = wait_enabled_state(&mut enabled, false) => {
                if !ok { return; }
                continue;
            }
            r = timeout(Duration::from_secs(15), open_dealer(&session, &device_id)) => {
                match r {
                    Ok(inner) => inner,
                    Err(_) => Err("Connect timeout"),
                }
            }
        };
        let (mut socket, client) = match open_res {
            Ok(pair) => {
                backoff = Duration::from_secs(2);
                pair
            }
            Err(err) => {
                view.send_modify(|s| {
                    s.connected = false;
                    s.status = err.into();
                });
                tokio::select! {
                    ok = wait_enabled_state(&mut enabled, false) => {
                        if !ok { return; }
                        continue;
                    }
                    _ = tokio::time::sleep(backoff) => {
                        backoff = (backoff * 2).min(Duration::from_secs(30));
                        continue;
                    }
                }
            }
        };

        let _res = listen_session(
            &mut socket,
            &client,
            &resolver,
            &player,
            &device_id,
            &mut publisher,
            &mut enabled,
            &mut outgoing,
            &view,
            &remote,
            &on_change,
        )
        .await;

        if !*enabled.borrow() {
            if !skip_delete.load(Ordering::Relaxed) {
                let _ = timeout(Duration::from_secs(3), client.delete_device()).await;
            }
            let _ = timeout(Duration::from_secs(2), socket.close(None)).await;
            if enabled.has_changed().is_err() {
                return;
            }
            continue;
        }
        let _ = timeout(Duration::from_secs(2), socket.close(None)).await;
        view.send_modify(|s| {
            s.connected = false;
            s.status = "Reconnecting…".into();
        });
        tokio::select! {
            ok = wait_enabled_state(&mut enabled, false) => {
                if !ok { return; }
                continue;
            }
            _ = tokio::time::sleep(backoff) => {
                backoff = (backoff * 2).min(Duration::from_secs(30));
            }
        }
    }
}

fn remote_image_url(raw: &str) -> Option<String> {
    if let Some(id) = raw.strip_prefix("spotify:image:") {
        return Some(format!("https://i.scdn.co/image/{id}"));
    }
    if raw.starts_with("https://") || raw.starts_with("http://") {
        return Some(raw.into());
    }
    if raw.len() >= 32 && raw.bytes().all(|c| c.is_ascii_hexdigit()) {
        return Some(format!("https://i.scdn.co/image/{raw}"));
    }
    None
}

fn provided_to_track_dto(pt: &ProvidedTrack, fallback_duration_ms: u64) -> Option<TrackDto> {
    if pt.uri.is_empty() {
        return None;
    }
    let meta = &pt.metadata;
    let pick = |keys: &[&str]| {
        keys.iter()
            .find_map(|k| meta.get(*k).filter(|v| !v.is_empty()).cloned())
    };
    let title = pick(&["title", "name", "track_name"]).unwrap_or_else(|| "Track".into());
    let artists = pick(&["artist_name", "artist_names", "artist"]).unwrap_or_default();
    let album_name = pick(&["album_title", "album_name"]);
    let album_uri = if pt.album_uri.is_empty() {
        pick(&["album_uri"])
    } else {
        Some(pt.album_uri.clone())
    };
    let artist_uri = if pt.artist_uri.is_empty() {
        pick(&["artist_uri"])
    } else {
        Some(pt.artist_uri.clone())
    };
    let art_url = pick(&["image_xlarge_url", "image_large_url", "image_url", "image_uri", "image"])
        .and_then(|u| remote_image_url(&u));
    let duration_ms = pick(&["duration"])
        .and_then(|v| v.parse::<u64>().ok())
        .unwrap_or(fallback_duration_ms);
    Some(TrackDto {
        uri: pt.uri.clone(),
        title,
        artists,
        artist_uri,
        album_name,
        album_uri,
        duration_ms,
        art_url,
        color: None,
        playable: true,
        explicit: false,
    })
}

fn build_remote_playback(cluster: &Cluster, local_id: &str) -> Option<RemotePlaybackView> {
    let active_id = cluster.active_device_id.as_str();
    if active_id.is_empty() || active_id == local_id {
        return None;
    }
    let active_dev = cluster.device.get(active_id)?;
    let ps = cluster.player_state.as_ref()?;
    let duration_ms = ps.duration.max(0) as u64;
    let now_playing = ps
        .track
        .as_ref()
        .and_then(|t| provided_to_track_dto(t, duration_ms));
    let context_label = ["context_description", "context_title"]
        .into_iter()
        .find_map(|k| {
            ps.context_metadata
                .get(k)
                .or_else(|| ps.page_metadata.get(k))
                .filter(|s| !s.is_empty())
                .cloned()
        })
        .unwrap_or_else(|| shown_device_name(active_dev));
    let upcoming: Vec<UpcomingDto> = ps
        .next_tracks
        .iter()
        .filter(|t| is_playable_item_uri(&t.uri))
        .take(25)
        .filter_map(|t| {
            let source = if t.provider == "queue" { "queue" } else { "context" };
            Some(UpcomingDto {
                source: source.into(),
                track: provided_to_track_dto(t, 0)?,
            })
        })
        .collect();
    let opts = ps.options.as_ref();
    Some(RemotePlaybackView {
        active_device_id: active_id.into(),
        active_device_name: shown_device_name(active_dev),
        volume: (active_dev.volume.min(65535) as f32) / 65535.0,
        context_uri: ps.context_uri.clone(),
        context_label,
        now_playing,
        upcoming,
        is_playing: ps.is_playing,
        is_paused: ps.is_paused,
        is_buffering: ps.is_buffering,
        timestamp_ms: ps.timestamp,
        position_ms: ps.position_as_of_timestamp,
        duration_ms,
        playback_speed: if ps.playback_speed > 0.0 { ps.playback_speed } else { 1.0 },
        shuffle: opts.is_some_and(|o| o.shuffling_context),
        repeat_context: opts.is_some_and(|o| o.repeating_context),
        repeat_track: opts.is_some_and(|o| o.repeating_track),
    })
}

fn publish_cluster_view(
    view: &watch::Sender<ConnectStateDto>,
    remote: &Arc<RwLock<Option<RemotePlaybackView>>>,
    cluster: &Cluster,
    local_id: &str,
    status_override: Option<&str>,
    on_change: &Option<Arc<dyn Fn() + Send + Sync>>,
) -> bool {
    let devices = cluster_to_devices(cluster, local_id);
    let remote_view = build_remote_playback(cluster, local_id);
    let remote_active = remote_view.is_some();
    if let Ok(mut g) = remote.write() {
        *g = remote_view;
    }
    view.send_modify(|s| {
        s.connected = true;
        s.active_device_id = cluster.active_device_id.clone();
        s.devices = devices;
        if let Some(st) = status_override {
            s.status = st.into();
        }
    });
    if let Some(cb) = on_change {
        cb();
    }
    remote_active
}

#[allow(clippy::too_many_arguments)]
async fn listen_session(
    socket: &mut Socket,
    client: &ConnectClient,
    resolver: &Resolver,
    player: &Player,
    local_id: &str,
    publisher: &mut Publisher,
    enabled: &mut watch::Receiver<bool>,
    outgoing: &mut mpsc::UnboundedReceiver<OutgoingReq>,
    view: &watch::Sender<ConnectStateDto>,
    remote: &Arc<RwLock<Option<RemotePlaybackView>>>,
    on_change: &Option<Arc<dyn Fn() + Send + Sync>>,
) -> ConnectResult<()> {
    let reg = publisher.registration(player.snapshot().volume);
    let cluster = client.put_state(&reg).await?;
    if publisher.registered(&cluster) {
        player.send(PlayerCommand::SetPaused(true));
    }
    let mut remote_active = publish_cluster_view(
        view,
        remote,
        &cluster,
        local_id,
        Some("Ready · Visible in Spotify"),
        on_change,
    );

    let mut tick = tokio::time::interval(Duration::from_millis(250));
    tick.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Skip);
    let mut heartbeat = tokio::time::interval(Duration::from_secs(15));
    heartbeat.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
    let mut last_refresh = Instant::now();
    let mut ping_sent: Option<Instant> = None;
    let mut last_key = String::new();
    let (cluster_tx, mut cluster_rx) = mpsc::unbounded_channel::<Cluster>();

    loop {
        let v = tokio::select! {
            _ = wait_enabled_state(enabled, false) => return Ok(()),
            _ = heartbeat.tick() => {
                if ping_sent.is_some() {
                    return Err("Heartbeat timeout");
                }
                send_json(socket, json!({"type": "ping"})).await?;
                ping_sent = Some(Instant::now());
                continue;
            }
            Some(c) = cluster_rx.recv() => {
                remote_active = publish_cluster_view(view, remote, &c, local_id, None, on_change);
                if publisher.observe(&c) {
                    player.send(PlayerCommand::SetPaused(true));
                }
                continue;
            }
            Some(req) = outgoing.recv() => {
                let c_client = client.clone();
                let c_tx = cluster_tx.clone();
                tokio::spawn(async move {
                    let ok = match req {
                        OutgoingReq::Refresh => true,
                        OutgoingReq::Command { target, command } => {
                            c_client.send_command(&target, &command).await.is_ok()
                        }
                        OutgoingReq::Volume { target, raw } => {
                            c_client.set_volume(&target, raw).await.is_ok()
                        }
                        OutgoingReq::Transfer { from_device_id, to_device_id, paused } => {
                            c_client.transfer(&from_device_id, &to_device_id, paused).await.is_ok()
                        }
                    };
                    if ok {
                        if let Ok(c) = c_client.get_cluster().await {
                            let _ = c_tx.send(c);
                        }
                    }
                });
                continue;
            }
            _ = tick.tick() => {
                if ping_sent.is_some_and(|p| p.elapsed() > Duration::from_secs(10)) {
                    return Err("Heartbeat timeout");
                }
                let snap = player.snapshot();
                if publisher.update(snap) {
                    if publisher.request.put_state_reason.enum_value_or_default()
                        == PutStateReason::BECAME_INACTIVE
                    {
                        let _ = client
                            .proto_request(
                                reqwest::Method::PUT,
                                &format!("devices/{local_id}/inactive?notify=false"),
                                Vec::new(),
                            )
                            .await;
                    } else {
                        let c = client.put_state(&publisher.request).await?;
                        let status = if publisher.request.is_active {
                            "Connected · Syncing with Spotify"
                        } else {
                            "Ready · Visible in Spotify"
                        };
                        remote_active = publish_cluster_view(view, remote, &c, local_id, Some(status), on_change);
                        if publisher.observe(&c) {
                            player.send(PlayerCommand::SetPaused(true));
                        }
                    }
                    last_refresh = Instant::now();
                } else {
                    let poll_every = if remote_active {
                        Duration::from_secs(3)
                    } else {
                        Duration::from_secs(12)
                    };
                    if last_refresh.elapsed() >= poll_every {
                        last_refresh = Instant::now();
                        if let Ok(c) = client.get_cluster().await {
                            remote_active = publish_cluster_view(view, remote, &c, local_id, None, on_change);
                            if publisher.observe(&c) {
                                player.send(PlayerCommand::SetPaused(true));
                            }
                        }
                    }
                }
                continue;
            }
            msg = recv_json(socket) => msg?,
        };

        match v["type"].as_str() {
            Some("pong") => ping_sent = None,
            Some("ping") => send_json(socket, json!({"type": "pong"})).await?,
            Some("message") => {
                let Some(uri) = v["uri"]
                    .as_str()
                    .and_then(|u| u.strip_prefix("hm://connect-state/v1/"))
                else {
                    continue;
                };
                let Some(bytes) = decode_payload(&v["payloads"][0]) else {
                    continue;
                };
                if uri == "cluster" {
                    if let Ok(update) = ClusterUpdate::parse_from_bytes(&bytes) {
                        remote_active = publish_cluster_view(view, remote, &update.cluster, local_id, None, on_change);
                        if publisher.observe(&update.cluster) {
                            player.send(PlayerCommand::SetPaused(true));
                        }
                    }
                } else if uri == "connect/volume" {
                    if let Ok(cmd) = SetVolumeCommand::parse_from_bytes(&bytes) {
                        player.set_volume(cmd.volume.clamp(0, 65535) as f32 / 65535.0);
                        publisher.acknowledge(
                            cmd.sent_by_device_id,
                            cmd.command_options.message_id as u32,
                        );
                    }
                }
            }
            Some("request") => {
                let Some(key) = v["key"].as_str().filter(|s| !s.is_empty()) else {
                    continue;
                };
                let mut ok =
                    key == last_key || v["message_ident"] == "hm://connect-state/v1/ping";
                if !ok && v["message_ident"] == "hm://connect-state/v1/player/command" {
                    if let Some(body) = parse_dealer_command(&v) {
                        let cmd = &body["command"];
                        let is_start =
                            matches!(cmd["endpoint"].as_str(), Some("transfer" | "play"));
                        if (is_start || (publisher.request.is_active && !publisher.yielding))
                            && timeout(
                                Duration::from_secs(8),
                                apply_remote_command(cmd, resolver, player),
                            )
                            .await
                            .ok()
                            .flatten()
                            .is_some()
                        {
                            publisher.acknowledge(
                                body["sent_by_device_id"]
                                    .as_str()
                                    .unwrap_or_default()
                                    .into(),
                                body["message_id"].as_u64().unwrap_or_default() as u32,
                            );
                            if is_start {
                                publisher.activate();
                            }
                            last_key = key.into();
                            ok = true;
                        }
                    }
                }
                send_json(socket, json!({"type": "reply", "key": key, "payload": {"success": ok}}))
                    .await?;
            }
            _ => {}
        }
    }
}

pub(crate) fn track_uri_from_gid(bytes: &[u8]) -> Option<String> {
    let mut id = u128::from_be_bytes(bytes.try_into().ok()?);
    let mut digits = [0u8; 22];
    for digit in digits.iter_mut().rev() {
        *digit =
            b"0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"[(id % 62) as usize];
        id /= 62;
    }
    Some(format!("spotify:track:{}", std::str::from_utf8(&digits).ok()?))
}

fn apply_options(c: &Value, player: &Player) -> bool {
    let shuffle = c["shuffling_context"].as_bool();
    let context = c["repeating_context"].as_bool();
    let track = c["repeating_track"].as_bool();
    if let Some(on) = shuffle {
        player.set_shuffle(on);
    }
    if context.is_some() || track.is_some() {
        player.set_repeat(if track == Some(true) {
            RepeatMode::Track
        } else if context == Some(true) {
            RepeatMode::Context
        } else {
            RepeatMode::Off
        });
    }
    shuffle.is_some() || context.is_some() || track.is_some()
}

async fn resolve_context_tracks(resolver: &Resolver, uri: &str) -> Option<(String, Vec<Track>)> {
    if uri == catalog::COLLECTION_TRACKS_URI
        || uri == catalog::LIKED_SONGS_URI
        || (uri.starts_with("spotify:user:") && uri.ends_with(":collection"))
    {
        let page =
            catalog::load_liked_songs_for(&resolver.sp, &resolver.api, resolver.viewer.as_deref())
                .await
                .ok()?;
        return Some((page.title, page.tracks));
    }
    if uri.starts_with("spotify:playlist:") {
        let page = catalog::load_playlist_for(
            &resolver.sp,
            &resolver.api,
            uri,
            resolver.viewer.as_deref(),
        )
        .await
        .ok()?;
        return Some((page.title, page.tracks));
    }
    if uri.starts_with("spotify:album:") {
        let page = catalog::load_album(&resolver.pf, uri).await.ok()?;
        return Some((page.title, page.tracks));
    }
    if uri.starts_with("spotify:artist:") {
        let page = catalog::load_artist(&resolver.pf, uri).await.ok()?;
        return Some((page.name, page.top_tracks));
    }
    None
}

async fn apply_remote_command(c: &Value, resolver: &Resolver, player: &Player) -> Option<()> {
    let s = player.snapshot();
    let endpoint = c["endpoint"].as_str().unwrap_or_default();
    if !matches!(endpoint, "play" | "transfer") && !controllable(&s) {
        return None;
    }
    match endpoint {
        "pause" | "resume" => player.send(PlayerCommand::SetPaused(endpoint == "pause")),
        "seek_to" => {
            let ms = c["value"]
                .as_u64()
                .or_else(|| c["position"].as_u64())?
                .min(s.duration_ms);
            player.seek_ms(ms);
        }
        "skip_next" | "skip_to_next_track" => {
            let target = c["track"]["uri"].as_str().unwrap_or_default();
            if target.is_empty() {
                player.next();
            } else {
                let idx = s.upcoming.iter().position(|n| n.track.uri == target)?;
                player.play_upcoming(idx);
            }
        }
        "skip_prev" | "skip_to_prev_track" => player.previous(),
        "set_shuffling_context" => player.set_shuffle(c["value"].as_bool()?),
        "set_repeating_track" | "set_repeating_context" => {
            let mode = if endpoint == "set_repeating_track" {
                RepeatMode::Track
            } else {
                RepeatMode::Context
            };
            if c["value"].as_bool()? {
                player.set_repeat(mode);
            } else if s.repeat == mode {
                player.set_repeat(RepeatMode::Off);
            }
        }
        "set_options" => {
            apply_options(c, player).then_some(())?;
        }
        "add_to_queue" | "play_as_next_in_queue" => {
            let uri = c["track"]["uri"].as_str().unwrap_or_default();
            if !is_playable_item_uri(uri) {
                return None;
            }
            let tracks = catalog::load_tracks(&resolver.api, &[uri.to_string()]).await;
            let track = tracks.into_iter().next()?;
            if endpoint == "play_as_next_in_queue" {
                player.play_next(track);
            } else {
                player.add_to_queue(track);
            }
        }
        "play" | "transfer" => {
            let (context_uri, track_uri, index, position, paused, opts, queue_uris) =
                if endpoint == "transfer" {
                    let data = TransferState::parse_from_bytes(&decode_payload(&c["data"])?).ok()?;
                    let p = data.playback.as_ref()?;
                    let t = &p.current_track;
                    let uri = if !t.uri.is_empty() {
                        t.uri.clone()
                    } else {
                        track_uri_from_gid(&t.gid)?
                    };
                    if !is_playable_item_uri(&uri) {
                        return None;
                    }
                    let paused = match c["options"]["restore_paused"]
                        .as_str()
                        .unwrap_or_default()
                        .to_ascii_lowercase()
                        .as_str()
                    {
                        "pause" => true,
                        "resume" => false,
                        _ => p.is_paused,
                    };
                    let elapsed = timestamp_ms().saturating_sub(p.timestamp.max(0) as u64);
                    let mut pos = p.position_as_of_timestamp.max(0) as u64;
                    let speed = if p.playback_speed > 0. { p.playback_speed } else { 1. };
                    if !p.is_paused && elapsed < 300_000 {
                        pos = pos.saturating_add((elapsed as f64 * speed) as u64);
                    }
                    let o = &data.options;
                    let opts_val = json!({
                        "shuffling_context": o.shuffling_context,
                        "repeating_track": o.repeating_track,
                        "repeating_context": o.repeating_context,
                    });
                    let q: Vec<String> = data
                        .queue
                        .tracks
                        .iter()
                        .filter(|qt| qt.uri.starts_with("spotify:track:") && is_playable_item_uri(&qt.uri))
                        .take(20)
                        .map(|qt| qt.uri.clone())
                        .collect();
                    (
                        data.current_session.context.uri.clone(),
                        uri,
                        None,
                        pos,
                        paused,
                        opts_val,
                        q,
                    )
                } else {
                    let o = &c["options"];
                    let skip = &o["skip_to"];
                    let idx = skip["track_index"].as_u64().map(|n| n as usize);
                    let mut uri = skip["track_uri"].as_str().unwrap_or_default().to_string();
                    let ctx = c["context"]["uri"].as_str().unwrap_or_default().to_string();
                    if uri.is_empty() {
                        if let Some(arr) = c["context"]["pages"][0]["tracks"].as_array() {
                            if let Some(first) = arr.get(idx.unwrap_or(0)) {
                                uri = first["uri"].as_str().unwrap_or_default().to_string();
                            }
                        }
                    }
                    (
                        ctx,
                        uri,
                        idx,
                        o["seek_to"].as_u64().unwrap_or_default(),
                        o["initially_paused"].as_bool().unwrap_or(false),
                        o["player_options_override"].clone(),
                        Vec::new(),
                    )
                };

            apply_options(&opts, player);
            if let Some((label, tracks)) = resolve_context_tracks(resolver, &context_uri).await {
                if !tracks.is_empty() {
                    let start = tracks
                        .iter()
                        .position(|t| !track_uri.is_empty() && t.uri == track_uri)
                        .or_else(|| index.filter(|&i| i < tracks.len()))
                        .unwrap_or(0);
                    player.send(PlayerCommand::Transfer {
                        label,
                        uri: context_uri,
                        tracks,
                        index: start,
                        position_ms: position,
                        paused,
                    });
                } else {
                    return None;
                }
            } else if is_playable_item_uri(&track_uri) {
                let tracks = catalog::load_tracks(&resolver.api, &[track_uri.clone()]).await;
                let track = tracks.into_iter().next()?;
                player.send(PlayerCommand::Transfer {
                    label: track.title.clone(),
                    uri: track.uri.clone(),
                    tracks: vec![track],
                    index: 0,
                    position_ms: position,
                    paused,
                });
            } else {
                return None;
            }
            if !queue_uris.is_empty() {
                let queued = catalog::load_tracks(&resolver.api, &queue_uris).await;
                for track in queued.into_iter().filter(Track::is_playable) {
                    player.add_to_queue(track);
                }
            }
        }
        _ => return None,
    }
    Some(())
}

// ---------------------------------------------------------------------------
// Play history (`gabo`), live presence (`presence2`), and Recently Played (`herodotus`)
// ---------------------------------------------------------------------------

#[derive(Clone, Serialize, Deserialize, Default)]
struct SavedEventMeta {
    installation_id: String,
    sequence: u64,
}

#[derive(Clone, Debug)]
pub(crate) struct PlayReport {
    pub track_uri: String,
    pub context_uri: String,
    pub context_index: u32,
    pub shuffle: bool,
    pub start_ms: u64,
    pub end_ms: u64,
    pub duration_ms: u64,
}

struct ActivePlay {
    track_uri: String,
    context_uri: String,
    play_key: (u64, u64),
    context_index: u32,
    shuffle: bool,
    listened_ms: u64,
    duration_ms: u64,
    last_tick: Instant,
    was_playing: bool,
    heard_ms: u64,
}

impl ActivePlay {
    fn into_report(self) -> Option<PlayReport> {
        should_report(self.listened_ms, self.duration_ms).then(|| PlayReport {
            track_uri: self.track_uri,
            context_uri: self.context_uri,
            context_index: self.context_index,
            shuffle: self.shuffle,
            start_ms: self.heard_ms.saturating_sub(self.listened_ms),
            end_ms: self.heard_ms,
            duration_ms: self.listened_ms,
        })
    }
}

pub(crate) struct PlayTracker {
    current: Option<ActivePlay>,
}

impl PlayTracker {
    pub fn new() -> Self {
        Self { current: None }
    }

    pub fn observe(&mut self, s: &PlayerState, now: Instant, wall_ms: u64) -> Option<PlayReport> {
        let uri = s
            .now_playing
            .as_ref()
            .map(|t| t.uri.as_str())
            .filter(|u| u.starts_with("spotify:track:") || u.starts_with("spotify:episode:"));
        let play_key = (s.playback_generation, s.finished_serial);
        let playing = s.is_playing() && !s.audio_loading;
        if let Some(cur) = &mut self.current {
            if cur.was_playing {
                let elapsed = now.saturating_duration_since(cur.last_tick).min(MAX_TICK);
                cur.listened_ms += elapsed.as_millis() as u64;
                cur.heard_ms = wall_ms;
            }
            cur.last_tick = now;
            if uri == Some(&cur.track_uri) && cur.play_key == play_key {
                cur.duration_ms = s.duration_ms;
                cur.shuffle = s.shuffle;
                cur.was_playing = playing;
                return None;
            }
        }
        let finished = self.finish();
        self.current = uri.map(|u| ActivePlay {
            track_uri: u.into(),
            context_uri: Some(s.context_uri.as_str())
                .filter(|c| c.starts_with("spotify:") && !c.starts_with("spotify:local"))
                .unwrap_or(u)
                .into(),
            play_key,
            context_index: s.context_index as u32,
            shuffle: s.shuffle,
            listened_ms: 0,
            duration_ms: s.duration_ms,
            last_tick: now,
            was_playing: playing,
            heard_ms: wall_ms,
        });
        finished
    }

    pub fn finish(&mut self) -> Option<PlayReport> {
        self.current.take()?.into_report()
    }
}

pub(crate) fn should_report(listened_ms: u64, duration_ms: u64) -> bool {
    listened_ms >= 30_000 || (duration_ms > 0 && listened_ms.saturating_mul(2) >= duration_ms)
}

#[derive(Clone)]
struct EventSender {
    session: AuthSession,
    http: reqwest::Client,
    device_id: String,
    install: [u8; 16],
    saved: Arc<Mutex<SavedEventMeta>>,
}

impl EventSender {
    fn new(session: &AuthSession, http: reqwest::Client, device_id: &str) -> Self {
        let path = user_data::data_dir().join("event_sender.json");
        let mut saved = std::fs::read(&path)
            .ok()
            .and_then(|b| serde_json::from_slice::<SavedEventMeta>(&b).ok())
            .unwrap_or_default();
        let install = decode_hex16(&saved.installation_id).unwrap_or_else(|| {
            let id = Uuid::new_v4().into_bytes();
            saved.installation_id = encode_hex(&id);
            id
        });
        if saved.sequence == 0 {
            saved.sequence = 1;
        }
        if let Ok(bytes) = serde_json::to_vec(&saved) {
            let _ = user_data::write_settings(&path, &bytes);
        }
        Self {
            session: session.clone(),
            http,
            device_id: device_id.into(),
            install,
            saved: Arc::new(Mutex::new(saved)),
        }
    }

    fn spawn_report(&self, report: PlayReport, private: bool, cancel: watch::Receiver<bool>) {
        let this = self.clone();
        tokio::spawn(async move { this.send(report, private, cancel).await });
    }

    async fn send(&self, report: PlayReport, private: bool, cancel: watch::Receiver<bool>) {
        let Some(username) = self.session.username().filter(|u| !u.is_empty()) else {
            return;
        };
        let Ok(token) = self.session.token().await else {
            return;
        };
        let (seq1, seq2, snapshot) = {
            let mut saved = self.saved.lock().unwrap_or_else(|e| e.into_inner());
            let s1 = saved.sequence.max(1);
            saved.sequence = s1.wrapping_add(1).max(1);
            let s2 = saved.sequence;
            saved.sequence = s2.wrapping_add(1).max(1);
            (s1, s2, saved.clone())
        };
        let _ = tokio::task::spawn_blocking(move || {
            let path = user_data::data_dir().join("event_sender.json");
            if let Ok(bytes) = serde_json::to_vec(&snapshot) {
                let _ = user_data::write_settings(&path, &bytes);
            }
        })
        .await;
        let mut seq_input = Vec::with_capacity(self.install.len() + 1 + username.len());
        seq_input.extend_from_slice(&self.install);
        seq_input.push(b'_');
        seq_input.extend_from_slice(username.as_bytes());
        let sequence_id = digest(&SHA1_FOR_LEGACY_USE_ONLY, &seq_input);
        let playback_id = Uuid::new_v4().into_bytes();
        let stream_id = Uuid::new_v4().into_bytes();
        let trace_id = Uuid::new_v4().into_bytes();
        let mut body = Vec::new();
        let segment = event_envelope(
            "RawCoreStreamSegment",
            &core_data(&report, &self.device_id, &playback_id, &stream_id, &trace_id),
            &report,
            &self.install,
            sequence_id.as_ref(),
            seq1,
        );
        put_bytes(&mut body, 1, &segment);
        let stream = event_envelope(
            "RawCoreStream",
            &stream_data(&report, &self.device_id, &playback_id, &stream_id, &trace_id),
            &report,
            &self.install,
            sequence_id.as_ref(),
            seq2,
        );
        put_bytes(&mut body, 1, &stream);

        let history_fut = self.send_history(token.clone(), body, cancel);
        let resume_fut = self
            .http
            .post(RESUME_URL)
            .bearer_auth(&token)
            .header("Content-Type", "application/x-protobuf")
            .header("Accept", "application/x-protobuf")
            .body(resume_body(&report))
            .send();
        if private {
            let _ = tokio::join!(history_fut, resume_fut);
        } else {
            let presence_fut = self
                .http
                .put(format!("{PRESENCE_URL}{username}"))
                .bearer_auth(&token)
                .header("Content-Type", "application/x-protobuf")
                .body(presence_body(&report))
                .send();
            let _ = tokio::join!(history_fut, resume_fut, presence_fut);
        }
    }

    async fn send_history(&self, mut token: String, body: Vec<u8>, mut cancel: watch::Receiver<bool>) {
        let mut waits = RETRY_WAIT.into_iter();
        loop {
            if !*cancel.borrow() {
                return;
            }
            let res = self
                .http
                .post(EVENTS_URL)
                .bearer_auth(&token)
                .header("Content-Type", "application/x-protobuf")
                .header("Accept", "application/x-protobuf")
                .body(body.clone())
                .send()
                .await;
            let retry = match &res {
                Ok(r) => matches!(r.status().as_u16(), 401 | 429 | 503),
                Err(e) => e.is_connect(),
            };
            let Some(wait) = waits.next().filter(|_| retry) else {
                return;
            };
            if res.is_ok_and(|r| r.status().as_u16() == 401) {
                let _ = self.session.refresh_after_unauthorized(&token).await;
            }
            tokio::select! {
                _ = wait_enabled_state(&mut cancel, false) => return,
                _ = tokio::time::sleep(wait) => {}
            }
            if let Ok(fresh) = self.session.token().await {
                token = fresh;
            }
        }
    }
}

async fn run_event_sender(
    session: AuthSession,
    player: Player,
    device_id: String,
    mut on: watch::Receiver<bool>,
    private: Arc<AtomicBool>,
) {
    loop {
        if !wait_enabled_state(&mut on, true).await {
            return;
        }
        let sender = http_client()
            .ok()
            .map(|http| EventSender::new(&session, http, &device_id));
        let mut tracker = PlayTracker::new();
        let mut tick = tokio::time::interval(Duration::from_millis(250));
        tick.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Skip);
        loop {
            let stop = tokio::select! {
                _ = wait_enabled_state(&mut on, false) => true,
                _ = tick.tick() => false,
            };
            if let Some(report) = tracker.observe(&player.snapshot(), Instant::now(), timestamp_ms()) {
                if let Some(s) = &sender {
                    s.spawn_report(report, private.load(Ordering::Relaxed), on.clone());
                }
            }
            if stop {
                if let (Some(report), Some(s)) = (tracker.finish(), &sender) {
                    let _ = timeout(
                        Duration::from_secs(3),
                        s.send(report, private.load(Ordering::Relaxed), on.clone()),
                    )
                    .await;
                }
                break;
            }
        }
        if on.has_changed().is_err() {
            return;
        }
    }
}

// Hand-encoded protobuf helpers matching `crates/rustify/src/connect/event_sender.rs`.
fn event_envelope(
    name: &str,
    data: &[u8],
    r: &PlayReport,
    install: &[u8; 16],
    sequence_id: &[u8],
    sequence: u64,
) -> Vec<u8> {
    let mut env = Vec::new();
    put_str(&mut env, 2, name);
    put_ctx(&mut env, "message", data);
    let mut client = Vec::new();
    put_bytes(&mut client, 1, &CLIENT_ID_BYTES);
    put_ctx(&mut env, "context_client_id", &client);
    let mut inst = Vec::new();
    put_bytes(&mut inst, 1, install);
    put_ctx(&mut env, "context_installation_id", &inst);
    let mut app = Vec::new();
    put_str(&mut app, 1, rustify_core::client::SPOTIFY_DESKTOP_VERSION);
    put_varint_field(&mut app, 2, 0);
    put_bytes(&mut app, 3, &APP_ID_BYTES);
    put_ctx(&mut env, "context_application_desktop", &app);
    let mut dev = Vec::new();
    put_str(&mut dev, 1, if cfg!(target_os = "android") { "android" } else { "linux" });
    put_str(&mut dev, 2, &device_name());
    put_str(&mut dev, 3, "Android");
    put_str(&mut dev, 4, "");
    put_str(&mut dev, 5, "");
    put_ctx(&mut env, "context_device_desktop", &dev);
    let mut clock = Vec::new();
    put_varint_field(&mut clock, 1, 312);
    put_varint_field(&mut clock, 2, 470_130_752);
    put_ctx(&mut env, "context_monotonic_clock", &clock);
    let mut sdk = Vec::new();
    put_str(
        &mut sdk,
        1,
        "0.9.4-rl-essopt-loginsend-onlinesend-bcdsend-heartbeat300.0s/30.0s-modern-payload125kB-batch100",
    );
    put_str(&mut sdk, 2, "cpp");
    put_ctx(&mut env, "context_sdk", &sdk);
    put_ctx(&mut env, "context_client_context_id", &[]);
    let mut time = Vec::new();
    put_varint_field(&mut time, 1, r.end_ms);
    put_ctx(&mut env, "context_time", &time);
    put_bytes(&mut env, 4, sequence_id);
    put_varint_field(&mut env, 5, sequence);
    env
}

fn presence_body(r: &PlayReport) -> Vec<u8> {
    let mut track = Vec::new();
    put_str(&mut track, 1, &r.track_uri);
    put_str(&mut track, 2, &r.context_uri);
    put_varint_field(&mut track, 5, r.context_index as u64);
    let mut state = Vec::new();
    put_bytes(&mut state, 6, &track);
    state
}

fn resume_body(r: &PlayReport) -> Vec<u8> {
    let mut snapshot = Vec::new();
    put_str(&mut snapshot, 6, &r.track_uri);
    let mut revision = Vec::new();
    put_bytes(&mut revision, 2, &snapshot);
    let mut created = Vec::new();
    put_varint_field(&mut created, 1, r.end_ms / 1000);
    put_varint_field(&mut created, 2, (r.end_ms % 1000) * 1_000_000);
    put_bytes(&mut revision, 3, &created);
    let mut body = Vec::new();
    put_str(&mut body, 2, "spotify:list:play-history:v1");
    put_bytes(&mut body, 4, &revision);
    body
}

fn core_data(
    r: &PlayReport,
    device_id: &str,
    playback_id: &[u8; 16],
    stream_id: &[u8; 16],
    trace_id: &[u8; 16],
) -> Vec<u8> {
    let dur = r.duration_ms.max(1);
    let mut d = Vec::new();
    put_bytes(&mut d, 1, playback_id);
    put_varint_field(&mut d, 2, 0);
    put_varint_field(&mut d, 3, dur);
    put_varint_field(&mut d, 4, dur);
    put_str(&mut d, 5, "fwdbtn");
    put_str(&mut d, 6, "fwdbtn");
    put_fixed64(&mut d, 7, 1.0f64.to_bits());
    put_varint_field(&mut d, 8, r.start_ms);
    put_varint_field(&mut d, 9, r.end_ms);
    put_varint_field(&mut d, 10, 0);
    put_varint_field(&mut d, 11, 0);
    put_varint_field(&mut d, 12, 0);
    put_str(&mut d, 13, "audio");
    put_varint_field(&mut d, 14, 6_007_200_000_000_000);
    put_str(&mut d, 15, &r.track_uri);
    put_varint_field(&mut d, 16, 470_107_845);
    put_varint_field(&mut d, 17, 470_130_752);
    put_varint_field(&mut d, 18, 1);
    put_str(&mut d, 19, "context");
    put_str(&mut d, 20, "boombox");
    put_str(&mut d, 21, "");
    put_bytes(&mut d, 22, stream_id);
    put_str(&mut d, 23, "");
    put_str(&mut d, 24, "");
    put_str(&mut d, 25, &r.context_uri);
    put_varint_field(&mut d, 26, r.start_ms);
    put_varint_field(&mut d, 27, r.end_ms);
    put_varint_field(&mut d, 28, 0);
    put_varint_field(&mut d, 30, 0);
    put_str(&mut d, 31, "unknown");
    put_varint_field(&mut d, 33, dur);
    put_varint_field(&mut d, 34, dur);
    put_varint_field(&mut d, 36, 0);
    put_bytes(&mut d, 38, trace_id);
    put_str(&mut d, 39, "list-player");
    put_str(&mut d, 40, &r.context_uri);
    put_str(&mut d, 43, "speaker");
    put_str(&mut d, 44, "unknown");
    for f in [45, 46, 47, 48, 50, 51, 54] {
        put_varint_field(&mut d, f, 0);
    }
    put_str(&mut d, 56, "Vorbis 160 kbps");
    put_str(&mut d, 58, "none");
    put_str(&mut d, 59, "app_integration");
    put_str(&mut d, 62, "partner_api_client");
    put_str(&mut d, 63, "partner_api_client");
    put_str(&mut d, 64, "5KxtNaVMeuins1PBBJ1Xmo");
    put_str(&mut d, 65, "ssp~06632f296dfe70e75f1dc056df71039fa71f");
    put_str(&mut d, 66, "");
    put_str(&mut d, 67, "");
    put_varint_field(&mut d, 70, 1);
    put_varint_field(&mut d, 71, 0);
    put_varint_field(&mut d, 72, 1);
    put_varint_field(&mut d, 73, r.start_ms);
    for f in [74, 76, 77, 78] {
        put_varint_field(&mut d, f, 0);
    }
    put_str(&mut d, 79, "Android");
    put_str(&mut d, 80, &device_name());
    put_str(&mut d, 81, "smartphone");
    put_str(&mut d, 82, "");
    put_str(&mut d, 84, "local");
    put_str(&mut d, 87, "fwdbtn");
    put_str(&mut d, 88, device_id);
    d
}

fn stream_data(
    r: &PlayReport,
    device_id: &str,
    playback_id: &[u8; 16],
    stream_id: &[u8; 16],
    trace_id: &[u8; 16],
) -> Vec<u8> {
    let dur = r.duration_ms.max(1);
    let mut d = Vec::new();
    put_bytes(&mut d, 1, playback_id);
    put_str(&mut d, 2, "");
    put_str(&mut d, 3, "");
    put_str(&mut d, 4, "");
    put_str(&mut d, 5, "audio");
    put_str(&mut d, 9, "partner_api_client");
    put_str(&mut d, 10, "fwdbtn");
    put_str(&mut d, 11, "partner_api_client");
    put_str(&mut d, 12, "fwdbtn");
    put_varint_field(&mut d, 13, r.start_ms);
    put_varint_field(&mut d, 14, dur);
    put_varint_field(&mut d, 15, dur);
    for f in [16, 17, 19, 20] {
        put_varint_field(&mut d, f, 0);
    }
    put_varint_field(&mut d, 21, if r.shuffle { 1 } else { 0 });
    put_str(&mut d, 22, "Vorbis 160 kbps");
    put_str(&mut d, 23, &r.context_uri);
    put_str(&mut d, 24, &r.track_uri);
    put_str(&mut d, 25, "");
    put_varint_field(&mut d, 26, 0);
    put_varint_field(&mut d, 27, 0);
    put_str(&mut d, 28, "context");
    put_str(&mut d, 29, "app_integration");
    put_str(&mut d, 32, "none");
    put_str(&mut d, 34, "");
    put_str(&mut d, 35, "");
    put_varint_field(&mut d, 37, 6_007_200_000_000_000);
    put_str(&mut d, 38, "full");
    put_varint_field(&mut d, 39, 1);
    put_varint_field(&mut d, 40, 0);
    put_varint_field(&mut d, 42, 0);
    put_varint_field(&mut d, 43, 0);
    put_str(&mut d, 44, "local");
    put_str(&mut d, 45, "boombox");
    put_varint_field(&mut d, 46, 0);
    put_str(&mut d, 47, "");
    put_str(&mut d, 48, "ssp~06632f296dfe70e75f1dc056df71039fa71f");
    put_str(&mut d, 49, "");
    put_str(&mut d, 52, "");
    put_bytes(&mut d, 53, stream_id);
    put_varint_field(&mut d, 54, 0);
    put_varint_field(&mut d, 55, 1);
    put_varint_field(&mut d, 56, r.end_ms);
    put_varint_field(&mut d, 57, 0);
    put_str(&mut d, 59, "5KxtNaVMeuins1PBBJ1Xmo");
    put_str(&mut d, 61, "");
    put_str(&mut d, 64, "");
    put_varint_field(&mut d, 67, 0);
    put_str(&mut d, 69, "boombox");
    put_bytes(&mut d, 70, trace_id);
    put_str(&mut d, 71, "list-player");
    put_str(&mut d, 75, "speaker");
    put_str(&mut d, 76, "unknown");
    put_str(&mut d, 77, &r.context_uri);
    put_str(&mut d, 78, "Android");
    put_str(&mut d, 79, &device_name());
    put_str(&mut d, 80, "smartphone");
    put_str(&mut d, 82, device_id);
    d
}

fn put_ctx(out: &mut Vec<u8>, name: &str, data: &[u8]) {
    let mut f = Vec::new();
    put_str(&mut f, 1, name);
    put_bytes(&mut f, 2, data);
    put_bytes(out, 3, &f);
}

fn put_varint(out: &mut Vec<u8>, mut v: u64) {
    loop {
        let mut b = (v & 0x7f) as u8;
        v >>= 7;
        if v != 0 {
            b |= 0x80;
        }
        out.push(b);
        if v == 0 {
            break;
        }
    }
}

fn put_key(out: &mut Vec<u8>, field: u32, wire: u8) {
    put_varint(out, ((field as u64) << 3) | wire as u64);
}

fn put_varint_field(out: &mut Vec<u8>, field: u32, v: u64) {
    put_key(out, field, 0);
    put_varint(out, v);
}

fn put_fixed64(out: &mut Vec<u8>, field: u32, bits: u64) {
    put_key(out, field, 1);
    out.extend_from_slice(&bits.to_le_bytes());
}

fn put_bytes(out: &mut Vec<u8>, field: u32, data: &[u8]) {
    put_key(out, field, 2);
    put_varint(out, data.len() as u64);
    out.extend_from_slice(data);
}

fn put_str(out: &mut Vec<u8>, field: u32, s: &str) {
    put_bytes(out, field, s.as_bytes());
}

fn encode_hex(bytes: &[u8]) -> String {
    let mut out = String::with_capacity(bytes.len() * 2);
    for b in bytes {
        use std::fmt::Write;
        let _ = write!(&mut out, "{b:02x}");
    }
    out
}

fn decode_hex16(s: &str) -> Option<[u8; 16]> {
    if s.len() != 32 {
        return None;
    }
    let mut out = [0u8; 16];
    for (i, dst) in out.iter_mut().enumerate() {
        *dst = u8::from_str_radix(&s[i * 2..i * 2 + 2], 16).ok()?;
    }
    Some(out)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn smartphone_registration_defaults_to_public_connect_session() {
        let req = initial_put_state("dev-123", 0.8, false);
        let info = &req.device.device_info;
        assert_eq!(info.device_type.enum_value(), Ok(DeviceType::SMARTPHONE));
        assert!(!info.is_private_session);
        assert!(info.can_play);
        let encoded = req.write_to_bytes().unwrap();
        let decoded = PutStateRequest::parse_from_bytes(&encoded).unwrap();
        assert_eq!(decoded.device.device_info.device_id, "dev-123");
    }

    #[test]
    fn play_report_threshold_matches_spotify_rules() {
        assert!(!should_report(29_999, 180_000));
        assert!(should_report(30_000, 180_000));
        assert!(should_report(10_000, 20_000));
        assert!(!should_report(9_999, 20_000));
    }

    #[test]
    fn gid_converts_to_valid_base62_track_uri() {
        let uri = track_uri_from_gid(&[0u8; 16]).unwrap();
        assert_eq!(uri, "spotify:track:0000000000000000000000");
        assert!(is_playable_item_uri(&uri));
    }

    #[test]
    fn dealer_command_decompresses_gzip_payload_object() {
        use std::io::Write;
        let body = json!({
            "command": { "endpoint": "pause" },
            "sent_by_device_id": "laptop-1",
            "message_id": 42
        });
        let mut gz = flate2::write::GzEncoder::new(Vec::new(), flate2::Compression::fast());
        gz.write_all(body.to_string().as_bytes()).unwrap();
        let frame = json!({
            "type": "request",
            "payload": { "compressed": STANDARD.encode(gz.finish().unwrap()) }
        });
        assert_eq!(parse_dealer_command(&frame), Some(body.clone()));
        assert_eq!(
            parse_dealer_command(&json!({"payload": body})),
            Some(body)
        );
        assert!(parse_dealer_command(&json!({"payload": {"compressed": "!"}})).is_none());
    }
}
