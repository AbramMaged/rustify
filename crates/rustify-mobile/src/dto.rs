//! Serializable DTOs shared between the Rust engine and the Android Kotlin UI.

use rustify_core::actions::UserProfile;
use rustify_core::catalog::{
    AlbumPage, ArtistPage, Card, EntityKind, HomeChip, HomeData, HomeSection, LibraryItem,
    LibraryKind, LibraryV3, PlaylistPage, SearchData, TopResult, Track,
};
use rustify_core::login::DeviceCode;
use rustify_core::lyrics::{LyricLine, Lyrics};
use rustify_core::spclient::AudioQuality;
use rustify_player::{PlayerState, RepeatMode, UpcomingItem, UpcomingSource, EQ_BANDS};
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
            art_url: t.art.pick(300),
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
                    width: Some(300),
                    height: Some(300),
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
    #[serde(skip_serializing_if = "Option::is_none")]
    pub top_card: Option<CardDto>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub top_track: Option<TrackDto>,
    pub tracks: Vec<TrackDto>,
    pub albums: Vec<CardDto>,
    pub artists: Vec<CardDto>,
    pub playlists: Vec<CardDto>,
}

impl From<&SearchData> for SearchDto {
    fn from(s: &SearchData) -> Self {
        let (top_card, top_track) = match &s.top {
            Some(TopResult::Card(c)) => (Some(CardDto::from(c)), None),
            Some(TopResult::Track(t)) => (None, Some(TrackDto::from(t))),
            None => (None, None),
        };
        Self {
            query: s.query.clone(),
            top_card,
            top_track,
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
pub struct LyricLineDto {
    pub start_ms: u64,
    pub end_ms: Option<u64>,
    pub words: String,
}

impl From<&LyricLine> for LyricLineDto {
    fn from(l: &LyricLine) -> Self {
        Self {
            start_ms: l.start_ms,
            end_ms: l.end_ms,
            words: l.words.clone(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct LyricsDto {
    pub sync_type: String,
    pub provider: Option<String>,
    pub is_rtl: bool,
    pub lines: Vec<LyricLineDto>,
}

impl From<&Lyrics> for LyricsDto {
    fn from(l: &Lyrics) -> Self {
        Self {
            sync_type: l.sync_type.clone(),
            provider: l.provider_display_name.clone().or_else(|| l.provider.clone()),
            is_rtl: l.is_rtl,
            lines: l.lines.iter().map(LyricLineDto::from).collect(),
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
    pub repeat: String,
    pub format_label: String,
    pub sample_rate: u32,
    pub error: Option<String>,
    pub notice: Option<String>,
    pub upcoming: Vec<UpcomingDto>,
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
            repeat: "off".into(),
            format_label: String::new(),
            sample_rate: 0,
            error: None,
            notice: None,
            upcoming: Vec::new(),
        }
    }

    pub fn from_state(state: &PlayerState) -> Self {
        let repeat = match state.repeat {
            RepeatMode::Off => "off",
            RepeatMode::Context => "context",
            RepeatMode::Track => "track",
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
            repeat: repeat.into(),
            format_label: state.format_label.clone(),
            sample_rate: state.sample_rate,
            error: state.error.clone(),
            notice: state.notice.clone(),
            upcoming: state.upcoming.iter().take(40).map(UpcomingDto::from).collect(),
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct AudioSettingsDto {
    pub quality: String,
    pub eq_enabled: bool,
    pub eq_gains: [f32; EQ_BANDS],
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
