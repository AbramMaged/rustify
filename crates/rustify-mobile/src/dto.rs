//! Serializable DTOs shared between the Rust engine and the Android Kotlin UI.

use rustify_core::actions::UserProfile;
use rustify_core::catalog::{
    AlbumPage, ArtistPage, BrowseCard, Card, EntityKind, GenrePage, HomeChip, HomeData,
    HomeSection, LibraryItem, LibraryKind, LibraryV3, PlaylistPage, RecentItem, SearchData, Track,
};
use rustify_core::login::DeviceCode;
use rustify_core::lyrics::{LyricLine, Lyrics, Syllable};
use rustify_core::mix::Tempo;
use rustify_core::podcast::{Episode, ShowPage};
use rustify_core::proxy::{ProxyMode, ProxySettings};
use rustify_core::readings::{LineReading, Ruby};
use rustify_core::spclient::AudioQuality;
use rustify_player::{
    AbRepeat, EqConfig, EqEffect, PlayerState, RepeatMode, UpcomingItem, UpcomingSource,
    VolumeLevel, BASIC, EQ_MAX_DB,
};
use serde::{Deserialize, Serialize};

#[derive(Clone, Debug, Serialize)]
pub struct ApiResponse<T: Serialize> {
    pub ok: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data: Option<T>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error: Option<String>,
}

impl<T: Serialize> ApiResponse<T> {
    pub fn ok(data: T) -> Self {
        Self { ok: true, data: Some(data), error: None }
    }
}

impl ApiResponse<serde_json::Value> {
    pub fn err(msg: impl Into<String>) -> Self {
        Self { ok: false, data: None, error: Some(msg.into()) }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct DeviceCodeDto {
    pub device_code: String,
    pub user_code: String,
    pub verification_uri: String,
    pub verification_uri_complete: String,
    pub expires_in: u64,
    pub interval: u64,
}

impl From<DeviceCode> for DeviceCodeDto {
    fn from(d: DeviceCode) -> Self {
        Self {
            device_code: d.device_code,
            user_code: d.user_code,
            verification_uri: d.verification_uri,
            verification_uri_complete: d.verification_uri_complete,
            expires_in: d.expires_in,
            interval: d.interval,
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct LoginStatusDto {
    pub state: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub username: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub message: Option<String>,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct ProfileDto {
    pub username: String,
    pub name: String,
    pub avatar_url: Option<String>,
}

impl From<UserProfile> for ProfileDto {
    fn from(p: UserProfile) -> Self {
        Self {
            username: p.username,
            name: p.display_name,
            avatar_url: p.avatar.pick(300),
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct TrackDto {
    pub uri: String,
    pub title: String,
    pub artists: String,
    pub artist_uri: Option<String>,
    pub album_name: Option<String>,
    pub album_uri: Option<String>,
    pub duration_ms: u64,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub playable: bool,
    pub explicit: bool,
}

impl From<&Track> for TrackDto {
    fn from(t: &Track) -> Self {
        Self {
            uri: t.uri.clone(),
            title: t.title.clone(),
            artists: t.artist_names.clone(),
            artist_uri: t.artists.first().map(|a| a.uri.clone()).filter(|u| !u.is_empty()),
            album_name: t.album.as_ref().map(|a| a.name.clone()),
            album_uri: t.album.as_ref().map(|a| a.uri.clone()).filter(|u| !u.is_empty()),
            duration_ms: t.duration_ms,
            art_url: t.art.pick(640).map(|u| {
                u.strip_prefix("rustify-cover:")
                    .map(|p| format!("file://{p}"))
                    .unwrap_or(u)
            }),
            color: t.color,
            playable: t.is_playable(),
            explicit: t.explicit,
        }
    }
}

impl TrackDto {
    pub fn into_track(self) -> Track {
        let mut artists = Vec::new();
        if let Some(uri) = self.artist_uri.filter(|u| !u.is_empty()) {
            artists.push(rustify_core::catalog::ArtistRef {
                uri,
                name: self.artists.clone(),
            });
        }
        let album = self.album_name.map(|name| rustify_core::catalog::AlbumRef {
            uri: self.album_uri.unwrap_or_default(),
            name,
        });
        let art = match self.art_url {
            Some(url) if !url.is_empty() => rustify_core::catalog::ImageSet {
                sources: vec![rustify_core::catalog::ImageSource {
                    url,
                    width: Some(640),
                    height: Some(640),
                }],
            },
            _ => Default::default(),
        };
        Track {
            uri: self.uri,
            title: self.title,
            artists,
            artist_names: self.artists,
            album,
            duration_ms: self.duration_ms,
            art,
            color: self.color,
            playable: self.playable,
            explicit: self.explicit,
            ..Default::default()
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct CardDto {
    pub uri: String,
    pub kind: String,
    pub title: String,
    pub subtitle: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub round: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub track: Option<TrackDto>,
}

fn entity_kind_str(kind: EntityKind) -> &'static str {
    match kind {
        EntityKind::Album => "album",
        EntityKind::Playlist => "playlist",
        EntityKind::Artist => "artist",
        EntityKind::Track => "track",
        EntityKind::Other => "other",
    }
}

impl From<&Card> for CardDto {
    fn from(c: &Card) -> Self {
        Self {
            uri: c.uri.clone(),
            kind: entity_kind_str(c.kind).into(),
            title: c.title.clone(),
            subtitle: c.subtitle.clone(),
            art_url: c.art.pick(300),
            color: c.color,
            round: c.round,
            track: c.track.as_ref().map(TrackDto::from),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct HomeChipDto {
    pub id: String,
    pub label: String,
}

impl From<&HomeChip> for HomeChipDto {
    fn from(c: &HomeChip) -> Self {
        Self { id: c.id.clone(), label: c.label.clone() }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct HomeSectionDto {
    pub title: String,
    pub subtitle: String,
    pub uri: String,
    pub recent: bool,
    pub cards: Vec<CardDto>,
}

impl From<&HomeSection> for HomeSectionDto {
    fn from(s: &HomeSection) -> Self {
        Self {
            title: s.title.clone(),
            subtitle: s.subtitle.clone(),
            uri: s.uri.clone(),
            recent: s.recent,
            cards: s.cards.iter().map(CardDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct HomeDto {
    pub greeting: String,
    pub chips: Vec<HomeChipDto>,
    pub sections: Vec<HomeSectionDto>,
}

impl From<&HomeData> for HomeDto {
    fn from(h: &HomeData) -> Self {
        Self {
            greeting: h.greeting.clone(),
            chips: h.chips.iter().map(HomeChipDto::from).collect(),
            sections: h.sections.iter().map(HomeSectionDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct SearchDto {
    pub query: String,
    pub tracks: Vec<TrackDto>,
    pub albums: Vec<CardDto>,
    pub artists: Vec<CardDto>,
    pub playlists: Vec<CardDto>,
}

impl From<&SearchData> for SearchDto {
    fn from(s: &SearchData) -> Self {
        Self {
            query: s.query.clone(),
            tracks: s.tracks.iter().map(TrackDto::from).collect(),
            albums: s.albums.iter().map(CardDto::from).collect(),
            artists: s.artists.iter().map(CardDto::from).collect(),
            playlists: s.playlists.iter().map(CardDto::from).collect(),
        }
    }
}

fn library_kind_str(k: LibraryKind) -> &'static str {
    match k {
        LibraryKind::LikedSongs => "liked_songs",
        LibraryKind::YourEpisodes => "your_episodes",
        LibraryKind::Playlist => "playlist",
        LibraryKind::Artist => "artist",
        LibraryKind::Album => "album",
        LibraryKind::Show => "show",
        LibraryKind::Audiobook => "audiobook",
        LibraryKind::Episode => "episode",
        LibraryKind::Folder => "folder",
        LibraryKind::Other => "other",
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct LibraryItemDto {
    pub uri: String,
    pub kind: String,
    pub name: String,
    pub subtitle: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub pinned: bool,
    pub count: Option<u64>,
}

impl From<&LibraryItem> for LibraryItemDto {
    fn from(i: &LibraryItem) -> Self {
        Self {
            uri: i.uri.clone(),
            kind: library_kind_str(i.kind).into(),
            name: i.name.clone(),
            subtitle: i.subtitle.clone(),
            art_url: i.art.pick(300),
            color: i.color,
            pinned: i.pinned,
            count: i.count,
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct LibraryDto {
    pub total_count: u64,
    pub items: Vec<LibraryItemDto>,
}

impl From<&LibraryV3> for LibraryDto {
    fn from(l: &LibraryV3) -> Self {
        Self {
            total_count: l.total_count,
            items: l.items.iter().map(LibraryItemDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct PlaylistDto {
    pub uri: String,
    pub title: String,
    pub description: String,
    pub owner: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub total_tracks: u64,
    pub tracks: Vec<TrackDto>,
}

impl From<&PlaylistPage> for PlaylistDto {
    fn from(p: &PlaylistPage) -> Self {
        Self {
            uri: p.uri.clone(),
            title: p.title.clone(),
            description: p.description.clone(),
            owner: p.owner.clone(),
            art_url: p.art.pick(600),
            color: p.color,
            total_tracks: p.total_tracks,
            tracks: p.tracks.iter().map(TrackDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct AlbumDto {
    pub uri: String,
    pub title: String,
    pub artists: String,
    pub year: String,
    pub album_type: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub tracks: Vec<TrackDto>,
}

impl From<&AlbumPage> for AlbumDto {
    fn from(a: &AlbumPage) -> Self {
        Self {
            uri: a.uri.clone(),
            title: a.title.clone(),
            artists: a.artist_names.clone(),
            year: a.year.clone(),
            album_type: a.album_type.clone(),
            art_url: a.art.pick(600),
            color: a.color,
            tracks: a.tracks.iter().map(TrackDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct ArtistDto {
    pub uri: String,
    pub name: String,
    pub bio: String,
    pub monthly_listeners: u64,
    pub followers: u64,
    pub verified: bool,
    pub art_url: Option<String>,
    pub header_url: Option<String>,
    pub color: Option<u32>,
    pub top_tracks: Vec<TrackDto>,
    pub albums: Vec<CardDto>,
    pub singles: Vec<CardDto>,
}

impl From<&ArtistPage> for ArtistDto {
    fn from(a: &ArtistPage) -> Self {
        Self {
            uri: a.uri.clone(),
            name: a.name.clone(),
            bio: a.bio.clone(),
            monthly_listeners: a.monthly_listeners,
            followers: a.followers,
            verified: a.verified,
            art_url: a.art.pick(600),
            header_url: a.header_art.pick(800),
            color: a.color,
            top_tracks: a.top_tracks.iter().map(TrackDto::from).collect(),
            albums: a.albums.iter().map(CardDto::from).collect(),
            singles: a.singles.iter().map(CardDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct SyllableDto {
    pub start: usize,
    pub start_ms: u64,
    pub end_ms: Option<u64>,
}

impl From<&Syllable> for SyllableDto {
    fn from(s: &Syllable) -> Self {
        Self {
            start: s.start,
            start_ms: s.start_ms,
            end_ms: s.end_ms,
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct RubyDto {
    pub start: usize,
    pub end: usize,
    pub text: String,
}

impl From<&Ruby> for RubyDto {
    fn from(r: &Ruby) -> Self {
        Self {
            start: r.start,
            end: r.end,
            text: r.text.clone(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct LyricLineDto {
    pub start_ms: u64,
    pub end_ms: Option<u64>,
    pub words: String,
    pub syllables: Vec<SyllableDto>,
    pub ruby: Vec<RubyDto>,
    pub roman: String,
}

impl LyricLineDto {
    pub fn from_with_reading(l: &LyricLine, reading: Option<&LineReading>) -> Self {
        Self {
            start_ms: l.start_ms,
            end_ms: l.end_ms,
            words: l.words.clone(),
            syllables: l.syllables.iter().map(SyllableDto::from).collect(),
            ruby: reading
                .map(|r| r.ruby.iter().map(RubyDto::from).collect())
                .unwrap_or_default(),
            roman: reading.map(|r| r.roman.clone()).unwrap_or_default(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct LyricsDto {
    pub sync_type: String,
    pub provider: Option<String>,
    pub is_rtl: bool,
    pub has_syllables: bool,
    pub has_furigana: bool,
    pub has_roman: bool,
    pub lines: Vec<LyricLineDto>,
}

impl LyricsDto {
    pub fn from_with_readings(l: &Lyrics, readings: &[LineReading], furigana: bool, roman: bool) -> Self {
        let has_syllables = l.lines.iter().any(|line| !line.syllables.is_empty());
        Self {
            sync_type: l.sync_type.clone(),
            provider: l.provider_display_name.clone().or_else(|| l.provider.clone()),
            is_rtl: l.is_rtl,
            has_syllables,
            has_furigana: furigana,
            has_roman: roman,
            lines: l
                .lines
                .iter()
                .enumerate()
                .map(|(i, line)| LyricLineDto::from_with_reading(line, readings.get(i)))
                .collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct UpcomingDto {
    pub source: String,
    pub track: TrackDto,
}

impl From<&UpcomingItem> for UpcomingDto {
    fn from(u: &UpcomingItem) -> Self {
        let source = match u.source {
            UpcomingSource::UserQueue(_) => "queue",
            UpcomingSource::Context(_) => "context",
            UpcomingSource::Autoplay(_) => "autoplay",
        };
        Self {
            source: source.into(),
            track: TrackDto::from(&u.track),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct PlayerSnapshotDto {
    pub signed_in: bool,
    pub now_playing: Option<TrackDto>,
    pub context_uri: String,
    pub context_label: String,
    pub is_playing: bool,
    pub is_on: bool,
    pub paused: bool,
    pub audio_loading: bool,
    pub position_ms: u64,
    pub duration_ms: u64,
    pub volume: f32,
    pub shuffle: bool,
    pub smart_shuffle: bool,
    pub auto_advance: bool,
    pub autoplay: bool,
    pub repeat: String,
    pub pace: f32,
    pub ab_a_ms: Option<u64>,
    pub ab_b_ms: Option<u64>,
    pub format_label: String,
    pub sample_rate: u32,
    pub error: Option<String>,
    pub notice: Option<String>,
    pub upcoming: Vec<UpcomingDto>,
    pub is_remote: bool,
    pub remote_device_name: Option<String>,
}

impl PlayerSnapshotDto {
    pub fn signed_out() -> Self {
        Self {
            signed_in: false,
            now_playing: None,
            context_uri: String::new(),
            context_label: String::new(),
            is_playing: false,
            is_on: false,
            paused: false,
            audio_loading: false,
            position_ms: 0,
            duration_ms: 0,
            volume: 1.0,
            shuffle: false,
            smart_shuffle: false,
            auto_advance: true,
            autoplay: true,
            repeat: "off".into(),
            pace: 1.0,
            ab_a_ms: None,
            ab_b_ms: None,
            format_label: String::new(),
            sample_rate: 0,
            error: None,
            notice: None,
            upcoming: Vec::new(),
            is_remote: false,
            remote_device_name: None,
        }
    }

    pub fn from_state(state: &PlayerState) -> Self {
        let repeat = match state.repeat {
            RepeatMode::Off => "off",
            RepeatMode::Context => "context",
            RepeatMode::Track => "track",
        };
        let (ab_a_ms, ab_b_ms) = match state.ab_repeat {
            AbRepeat::Off => (None, None),
            AbRepeat::Start(a) => (Some(a), None),
            AbRepeat::Active { start_ms, end_ms } => (Some(start_ms), Some(end_ms)),
        };
        Self {
            signed_in: true,
            now_playing: state.now_playing.as_ref().map(TrackDto::from),
            context_uri: state.context_uri.clone(),
            context_label: state.context_label.clone(),
            is_playing: state.is_playing(),
            is_on: state.is_on(),
            paused: state.paused,
            audio_loading: state.audio_loading,
            position_ms: state.position_ms,
            duration_ms: state.duration_ms,
            volume: state.volume,
            shuffle: state.shuffle,
            smart_shuffle: state.smart_shuffle,
            auto_advance: state.auto_advance,
            autoplay: state.autoplay,
            repeat: repeat.into(),
            pace: state.pace,
            ab_a_ms,
            ab_b_ms,
            format_label: state.format_label.clone(),
            sample_rate: state.sample_rate,
            error: state.error.clone(),
            notice: state.notice.clone(),
            upcoming: state.upcoming.iter().take(40).map(UpcomingDto::from).collect(),
            is_remote: false,
            remote_device_name: None,
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct ColorThemeDto {
    pub id: String,
    pub name: String,
    pub author: String,
    pub description: String,
    pub bg_top: u32,
    pub bg_bottom: u32,
    pub bg_glow: u32,
    pub accent: u32,
    pub text: u32,
    pub muted: u32,
    pub faint: u32,
    pub ink: u32,
    pub surface_bg: u32,
    pub surface_border: u32,
    pub play_bg: u32,
    pub play_color: u32,
    pub button_bg: u32,
    pub button_active_bg: u32,
    pub button_active_color: u32,
    pub glass_tint: f32,
    pub wallpaper_opacity: f32,
}

#[derive(Clone, Debug, Serialize)]
pub struct BrowseCardDto {
    pub uri: String,
    pub title: String,
    pub color: u32,
    pub art_url: Option<String>,
}

impl From<&BrowseCard> for BrowseCardDto {
    fn from(b: &BrowseCard) -> Self {
        Self {
            uri: b.uri.clone(),
            title: b.title.clone(),
            color: b.color,
            art_url: b.art.pick(300),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct GenrePageDto {
    pub title: String,
    pub subtitle: String,
    pub color: Option<u32>,
    pub tiles: Vec<BrowseCardDto>,
    pub sections: Vec<HomeSectionDto>,
}

impl From<&GenrePage> for GenrePageDto {
    fn from(g: &GenrePage) -> Self {
        let mut tiles = Vec::new();
        let mut sections = Vec::new();
        for s in &g.sections {
            for t in &s.tiles {
                tiles.push(BrowseCardDto::from(t));
            }
            if !s.shelf.cards.is_empty() {
                sections.push(HomeSectionDto::from(&s.shelf));
            }
        }
        Self {
            title: g.title.clone(),
            subtitle: g.subtitle.clone(),
            color: g.color,
            tiles,
            sections,
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct RecentItemDto {
    pub uri: String,
    pub kind: String,
    pub title: String,
    pub subtitle: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    #[serde(default)]
    pub added_at: String,
}

impl From<&RecentItem> for RecentItemDto {
    fn from(r: &RecentItem) -> Self {
        Self {
            uri: r.uri.clone(),
            kind: entity_kind_str(r.kind).into(),
            title: r.title.clone(),
            subtitle: r.subtitle.clone(),
            art_url: r.art.pick(300),
            color: r.color,
            added_at: r.added_at.clone(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct EpisodeDto {
    pub uri: String,
    pub name: String,
    pub show_uri: String,
    pub show_name: String,
    pub description: String,
    pub duration_ms: u64,
    pub release_date: String,
    pub art_url: Option<String>,
    pub played_ms: u64,
    pub finished: bool,
    pub track: TrackDto,
}

impl From<&Episode> for EpisodeDto {
    fn from(e: &Episode) -> Self {
        let t = e.as_track();
        Self {
            uri: e.uri.clone(),
            name: e.name.clone(),
            show_uri: e.show_uri.clone(),
            show_name: e.show_name.clone(),
            description: e.description.clone(),
            duration_ms: e.duration_ms,
            release_date: e.release_date.clone(),
            art_url: e.art.pick(300),
            played_ms: e.played_ms,
            finished: e.finished,
            track: TrackDto::from(&t),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct ShowPageDto {
    pub uri: String,
    pub name: String,
    pub publisher: String,
    pub description: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub total_episodes: u64,
    pub episodes: Vec<EpisodeDto>,
}

impl From<&ShowPage> for ShowPageDto {
    fn from(p: &ShowPage) -> Self {
        Self {
            uri: p.show.uri.clone(),
            name: p.show.name.clone(),
            publisher: p.show.publisher.clone(),
            description: p.show.description.clone(),
            art_url: p.show.art.pick(600),
            color: p.show.color,
            total_episodes: p.total_episodes,
            episodes: p.episodes.iter().map(EpisodeDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct TrackTempoDto {
    pub uri: String,
    pub bpm: f32,
    pub key: String,
    pub color: Option<u32>,
}

impl TrackTempoDto {
    pub fn from_tempo(uri: String, t: &Tempo) -> Self {
        Self {
            uri,
            bpm: t.bpm,
            key: t.key.clone(),
            color: t.color,
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct PlaybackExtrasDto {
    pub smart_shuffle: bool,
    pub auto_advance: bool,
    pub autoplay: bool,
    pub transpose_all: i8,
    pub transpose_song: i8,
    pub pace_unit: String,
    pub pace_all: f32,
    pub pace_all_bpm: Option<f32>,
    pub pace_song: f32,
    pub vinyl: bool,
    pub podcast_pace: f32,
    pub mix_enabled: bool,
    pub mix_preset: String,
    pub mix_bars: u8,
    pub mix_fx: String,
    pub mix_loop: String,
    pub download_quality: String,
}

#[derive(Clone, Debug, Serialize)]
pub struct StorageInfoDto {
    pub cache_bytes: u64,
    pub cache_limit_mb: u64,
    pub downloaded_count: usize,
    pub downloaded_uris: Vec<String>,
}

#[derive(Clone, Debug, Serialize, Default)]
pub struct DownloadProgressDto {
    pub active: bool,
    pub uri: String,
    pub title: String,
    pub done: usize,
    pub total: usize,
    pub error: Option<String>,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct ProxyDto {
    pub mode: String,
    pub host: String,
    pub port: u16,
    pub username: String,
    pub password: String,
}

impl From<&ProxySettings> for ProxyDto {
    fn from(p: &ProxySettings) -> Self {
        Self {
            mode: proxy_mode_to_str(p.mode).into(),
            host: p.host.clone(),
            port: p.port,
            username: p.username.clone(),
            password: p.password.clone(),
        }
    }
}

pub fn proxy_mode_to_str(m: ProxyMode) -> &'static str {
    match m {
        ProxyMode::Auto => "auto",
        ProxyMode::Off => "off",
        ProxyMode::Http => "http",
        ProxyMode::Socks4 => "socks4",
        ProxyMode::Socks5 => "socks5",
    }
}

pub fn proxy_mode_from_str(s: &str) -> ProxyMode {
    match s.trim().to_ascii_lowercase().as_str() {
        "off" | "none" => ProxyMode::Off,
        "http" => ProxyMode::Http,
        "socks4" => ProxyMode::Socks4,
        "socks5" => ProxyMode::Socks5,
        _ => ProxyMode::Auto,
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct ConnectDeviceDto {
    pub id: String,
    pub name: String,
    pub kind: String,
    pub is_active: bool,
    pub is_self: bool,
    pub can_transfer: bool,
    pub volume: f32,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct ConnectStateDto {
    pub enabled: bool,
    pub private_session: bool,
    pub connected: bool,
    pub status: String,
    pub local_device_id: String,
    pub active_device_id: String,
    pub devices: Vec<ConnectDeviceDto>,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct SavedEqPresetDto {
    pub name: String,
    #[serde(default)]
    pub pro: bool,
    pub gains: [f32; 12],
    #[serde(default = "default_true_dto")]
    pub auto_preamp: bool,
    #[serde(default)]
    pub preamp_db: f32,
    #[serde(default = "default_none_effect_dto")]
    pub effect: String,
}

fn default_true_dto() -> bool {
    true
}

fn default_none_effect_dto() -> String {
    "none".into()
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct AudioSettingsDto {
    pub quality: String,
    pub normalize: bool,
    pub volume_level: String,
    pub eq_enabled: bool,
    pub eq_pro: bool,
    pub eq_gains: [f32; 12],
    pub eq_auto_preamp: bool,
    pub eq_preamp_db: f32,
    pub eq_effect: String,
    pub eq_preset: String,
    #[serde(default)]
    pub saved_presets: Vec<SavedEqPresetDto>,
}

pub fn normalize_eq_gains(raw: &[f32]) -> [f32; 12] {
    let clamp = |v: f32| if v.is_finite() { v.clamp(-EQ_MAX_DB, EQ_MAX_DB) } else { 0.0 };
    let mut out = [0.0f32; 12];
    if raw.len() == BASIC.len() {
        for (&idx, &g) in BASIC.iter().zip(raw.iter()) {
            out[idx] = clamp(g);
        }
    } else {
        for (dst, &src) in out.iter_mut().zip(raw.iter()) {
            *dst = clamp(src);
        }
    }
    out
}

pub fn eq_config_from_parts(
    enabled: bool,
    pro: bool,
    gains: [f32; 12],
    auto_preamp: bool,
    preamp_db: f32,
    effect: EqEffect,
) -> EqConfig {
    let mut active_gains = [0.0f32; 12];
    if pro {
        active_gains = gains;
    } else {
        for &idx in &BASIC {
            active_gains[idx] = gains[idx];
        }
    }
    EqConfig {
        enabled,
        gains: active_gains,
        preamp: if auto_preamp {
            None
        } else {
            Some(if preamp_db.is_finite() { preamp_db.clamp(-18.0, 6.0) } else { 0.0 })
        },
        room: 0.0,
        effect,
    }
}

pub fn eq_effect_to_str(e: EqEffect) -> &'static str {
    match e {
        EqEffect::None => "none",
        EqEffect::Underwater => "underwater",
        EqEffect::UnderwaterWave => "underwater_wave",
        EqEffect::LoFi => "lo_fi",
        EqEffect::Telephone => "telephone",
        EqEffect::Echo => "echo",
        EqEffect::Chorus => "chorus",
        EqEffect::Reverb => "reverb",
    }
}

pub fn eq_effect_from_str(s: &str) -> EqEffect {
    let norm = s.trim().to_ascii_lowercase().replace([' ', '-'], "_");
    match norm.as_str() {
        "underwater" => EqEffect::Underwater,
        "underwater_wave" | "underwaterwave" => EqEffect::UnderwaterWave,
        "lo_fi" | "lofi" => EqEffect::LoFi,
        "telephone" => EqEffect::Telephone,
        "echo" => EqEffect::Echo,
        "chorus" => EqEffect::Chorus,
        "reverb" => EqEffect::Reverb,
        _ => EqEffect::None,
    }
}

pub fn volume_level_to_str(v: VolumeLevel) -> &'static str {
    match v {
        VolumeLevel::Loud => "loud",
        VolumeLevel::Normal => "normal",
        VolumeLevel::Quiet => "quiet",
    }
}

pub fn volume_level_from_str(s: &str) -> Option<VolumeLevel> {
    Some(match s.trim().to_ascii_lowercase().as_str() {
        "loud" => VolumeLevel::Loud,
        "normal" => VolumeLevel::Normal,
        "quiet" => VolumeLevel::Quiet,
        _ => return None,
    })
}

pub fn quality_to_str(q: AudioQuality) -> &'static str {
    match q {
        AudioQuality::Auto => "auto",
        AudioQuality::Lossless => "lossless",
        AudioQuality::VeryHigh => "very_high",
        AudioQuality::High => "high",
        AudioQuality::Normal => "normal",
        AudioQuality::Low => "low",
    }
}

pub fn quality_from_str(s: &str) -> Option<AudioQuality> {
    Some(match s {
        "auto" => AudioQuality::Auto,
        "lossless" => AudioQuality::Lossless,
        "very_high" => AudioQuality::VeryHigh,
        "high" => AudioQuality::High,
        "normal" => AudioQuality::Normal,
        "low" => AudioQuality::Low,
        _ => return None,
    })
}
