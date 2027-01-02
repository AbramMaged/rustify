//! Bundled desktop color themes parsed directly from `themes/*.css` so Android
//! stays 100% in sync with desktop Rustify's color theme gallery.

use crate::dto::ColorThemeDto;
use std::collections::HashMap;

const BUNDLED_CSS: &[(&str, &str)] = &[
    ("catppuccin-mocha", include_str!("../../../themes/catppuccin-mocha.css")),
    ("deep-sea", include_str!("../../../themes/deep-sea.css")),
    ("dracula", include_str!("../../../themes/dracula.css")),
    ("ember", include_str!("../../../themes/ember.css")),
    ("everforest", include_str!("../../../themes/everforest.css")),
    ("gruvbox", include_str!("../../../themes/gruvbox.css")),
    ("nord", include_str!("../../../themes/nord.css")),
    ("rose-pine", include_str!("../../../themes/rose-pine.css")),
    ("sakura", include_str!("../../../themes/sakura.css")),
    ("synthwave-84", include_str!("../../../themes/synthwave-84.css")),
    ("tokyo-night", include_str!("../../../themes/tokyo-night.css")),
    ("true-black", include_str!("../../../themes/true-black.css")),
];

pub fn all_color_themes() -> Vec<ColorThemeDto> {
    let mut out = Vec::with_capacity(BUNDLED_CSS.len() + 1);
    out.push(default_theme());
    for &(id, css) in BUNDLED_CSS {
        out.push(parse_css_theme(id, css));
    }
    out
}

pub fn default_theme() -> ColorThemeDto {
    ColorThemeDto {
        id: "default".into(),
        name: "Default".into(),
        author: "Spotify".into(),
        description: "Classic dark Spotify palette with vibrant green accents.".into(),
        bg_top: 0xFF121212,
        bg_bottom: 0xFF000000,
        bg_glow: 0x261ED760,
        accent: 0xFF1ED760,
        text: 0xFFFFFFFF,
        muted: 0xFFB3B3B3,
        faint: 0xFF7C7C7C,
        ink: 0xFF000000,
        surface_bg: 0xFF1F1F1F,
        surface_border: 0x1AFFFFFF,
        play_bg: 0xFF1ED760,
        play_color: 0xFF000000,
        button_bg: 0xFF2A2A2A,
        button_active_bg: 0xFFFFFFFF,
        button_active_color: 0xFF000000,
        glass_tint: 0.22,
        wallpaper_opacity: 0.0,
    }
}

pub fn parse_css_theme(id: &str, css: &str) -> ColorThemeDto {
    let mut base = default_theme();
    base.id = id.into();
    base.name = id.replace('-', " ");
    base.author.clear();
    base.description.clear();

    let mut vars: HashMap<String, String> = HashMap::new();
    for raw_line in css.lines() {
        let line = raw_line.trim().trim_start_matches('*').trim();
        if let Some(v) = line.strip_prefix("@name ") {
            base.name = v.trim().into();
        } else if let Some(v) = line.strip_prefix("@author ") {
            let trimmed = v.trim();
            if !trimmed.eq_ignore_ascii_case("davidonchik") {
                base.author = trimmed.into();
            }
        } else if let Some(v) = line.strip_prefix("@description ") {
            base.description = v.trim().into();
        } else if line.starts_with("--") {
            if let Some((k, v)) = line.split_once(':') {
                let key = k.trim().to_string();
                let val = v.split(';').next().unwrap_or("").trim().to_string();
                vars.insert(key, val);
            }
        }
    }

    let resolve = |key: &str| -> Option<String> {
        let mut cur = vars.get(key)?.trim().to_string();
        for _ in 0..4 {
            if let Some(inner) = cur.strip_prefix("var(").and_then(|s| s.strip_suffix(')')) {
                let name = inner.split(',').next().unwrap_or("").trim();
                cur = vars.get(name)?.trim().to_string();
            } else {
                break;
            }
        }
        Some(cur)
    };
    let color = |key: &str| -> Option<u32> { resolve(key).and_then(|v| parse_css_color(&v)) };
    let num = |key: &str| -> Option<f32> { resolve(key).and_then(|v| v.parse::<f32>().ok()) };

    if let Some(c) = color("--bg-color") {
        base.bg_top = c;
        base.bg_bottom = c;
    }
    if let Some(c) = color("--bg-top") {
        base.bg_top = c;
    }
    if let Some(c) = color("--bg-bottom") {
        base.bg_bottom = c;
    }
    if let Some(c) = color("--bg-glow") {
        base.bg_glow = c;
    }
    if let Some(c) = color("--accent") {
        base.accent = c;
        base.play_bg = c;
        base.button_active_bg = c;
    }
    if let Some(c) = color("--text") {
        base.text = c;
    }
    if let Some(c) = color("--muted") {
        base.muted = c;
    }
    if let Some(c) = color("--faint") {
        base.faint = c;
    }
    if let Some(c) = color("--ink") {
        base.ink = c;
        base.play_color = c;
        base.button_active_color = c;
    }
    if let Some(c) = color("--surface-bg") {
        base.surface_bg = c;
    }
    if let Some(c) = color("--surface-border") {
        base.surface_border = c;
    }
    if let Some(c) = color("--play-bg") {
        base.play_bg = c;
    }
    if let Some(c) = color("--play-color") {
        base.play_color = c;
    }
    if let Some(c) = color("--button-bg") {
        base.button_bg = c;
    }
    if let Some(c) = color("--button-active-bg") {
        base.button_active_bg = c;
    }
    if let Some(c) = color("--button-active-color") {
        base.button_active_color = c;
    }
    if let Some(g) = num("--glass-tint").or_else(|| num("--glass-opacity")) {
        base.glass_tint = g.clamp(0.0, 1.0);
    }
    if let Some(w) = num("--wallpaper-opacity") {
        base.wallpaper_opacity = w.clamp(0.0, 1.0);
    }
    base
}

pub fn parse_css_color(raw: &str) -> Option<u32> {
    let s = raw.trim();
    if s.eq_ignore_ascii_case("transparent") {
        return Some(0);
    }
    if let Some(hex) = s.strip_prefix('#') {
        if !hex.is_ascii() {
            return None;
        }
        return match hex.len() {
            3 => {
                let r = u8::from_str_radix(&hex[0..1], 16).ok()? * 17;
                let g = u8::from_str_radix(&hex[1..2], 16).ok()? * 17;
                let b = u8::from_str_radix(&hex[2..3], 16).ok()? * 17;
                Some(argb(255, r, g, b))
            }
            6 => {
                let rgb = u32::from_str_radix(hex, 16).ok()?;
                Some(0xFF00_0000 | rgb)
            }
            8 => {
                let rgba = u32::from_str_radix(hex, 16).ok()?;
                let r = ((rgba >> 24) & 0xFF) as u8;
                let g = ((rgba >> 16) & 0xFF) as u8;
                let b = ((rgba >> 8) & 0xFF) as u8;
                let a = (rgba & 0xFF) as u8;
                Some(argb(a, r, g, b))
            }
            _ => None,
        };
    }
    if let Some(inner) = s
        .strip_prefix("rgba(")
        .or_else(|| s.strip_prefix("rgb("))
        .and_then(|x| x.strip_suffix(')'))
    {
        let parts: Vec<&str> = inner.split(',').map(str::trim).collect();
        if parts.len() >= 3 {
            let r = parts[0].parse::<f32>().ok()?.clamp(0.0, 255.0).round() as u8;
            let g = parts[1].parse::<f32>().ok()?.clamp(0.0, 255.0).round() as u8;
            let b = parts[2].parse::<f32>().ok()?.clamp(0.0, 255.0).round() as u8;
            let a = if parts.len() >= 4 {
                let alpha = parts[3].parse::<f32>().ok()?.clamp(0.0, 1.0);
                (alpha * 255.0).round() as u8
            } else {
                255
            };
            return Some(argb(a, r, g, b));
        }
    }
    None
}

fn argb(a: u8, r: u8, g: u8, b: u8) -> u32 {
    ((a as u32) << 24) | ((r as u32) << 16) | ((g as u32) << 8) | (b as u32)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_bundled_desktop_color_themes_parse_cleanly() {
        let themes = all_color_themes();
        assert_eq!(themes.len(), 13);
        let rose = themes.iter().find(|t| t.id == "rose-pine").unwrap();
        assert_eq!(rose.name, "Rosé Pine");
        assert_eq!(rose.bg_top, 0xFF1F1D2E);
        assert_eq!(rose.accent, 0xFFEBBCBA);
        assert_eq!(rose.play_bg, 0xFFEB6F92);
        assert_eq!(rose.text, 0xFFE0DEF4);
        for t in &themes {
            assert!(!t.name.is_empty());
            assert_ne!(t.text & 0xFF00_0000, 0, "theme {} text must be opaque", t.id);
            assert_ne!(t.accent & 0xFF00_0000, 0, "theme {} accent must be opaque", t.id);
        }
    }
}
