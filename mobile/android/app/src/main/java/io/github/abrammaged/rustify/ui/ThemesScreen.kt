package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.abrammaged.rustify.AppIconManager
import io.github.abrammaged.rustify.ArtworkQuality
import io.github.abrammaged.rustify.ColorThemeData
import io.github.abrammaged.rustify.DensityPreset
import io.github.abrammaged.rustify.RustifyAppIcon
import io.github.abrammaged.rustify.RustifySkin
import io.github.abrammaged.rustify.RustifyViewModel
import io.github.abrammaged.rustify.UiAppearancePrefs
import kotlin.math.roundToInt

@Composable
fun ThemesAndAppearanceScreen(
    initialTab: Int,
    vm: RustifyViewModel,
    bottomPadding: PaddingValues,
) {
    val theme = LocalRustifyTheme.current
    val appearance by vm.appearance.collectAsState()
    val colorThemes by vm.colorThemes.collectAsState()
    var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SegmentedPills(
                options = listOf("0" to "Themes", "1" to "Appearance"),
                selectedKey = tab.toString(),
                onSelect = { tab = it.toIntOrNull() ?: 0 },
                modifier = Modifier.fillMaxWidth(0.68f),
            )
        }

        if (tab == 0) {
            item {
                Text(
                    "A theme is the whole look of Rustify. Switch between Spotify, Liquid Glass, and Apple Music anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.textSecondary,
                )
            }
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(RustifySkin.entries, key = { it.id }) { skin ->
                        SkinPreviewCard(
                            skin = skin,
                            selected = appearance.skin == skin,
                            onClick = { vm.updateAppearance { it.copy(skin = skin) } },
                        )
                    }
                }
            }
            item {
                Text(
                    "Colors",
                    style = MaterialTheme.typography.titleLarge,
                    color = theme.textPrimary,
                )
            }
            val rows = colorThemes.chunked(2)
            items(rows.size, key = { idx -> "color_row_$idx" }) { rowIdx ->
                val pair = rows[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { ct ->
                        ColorThemeSwatchCard(
                            ct = ct,
                            selected = appearance.colorThemeId == ct.id,
                            onClick = { vm.updateAppearance { it.copy(colorThemeId = ct.id) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            item { AppearanceControlsSection(appearance = appearance, vm = vm) }
        }
    }
}

@Composable
private fun SkinPreviewCard(
    skin: RustifySkin,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val theme = LocalRustifyTheme.current
    val previewColors = when (skin) {
        RustifySkin.Spotify -> listOf(Color(0xFF144225), Color(0xFF121212), Color(0xFF000000))
        RustifySkin.LiquidGlass -> listOf(Color(0xFF3A2D66), Color(0xFF1C1732), Color(0xFF0A0914))
        RustifySkin.AppleMusic -> listOf(Color(0xFF3A1A26), Color(0xFF1E1E1E), Color(0xFF121212))
    }
    val previewAccent = when (skin) {
        RustifySkin.Spotify -> Color(0xFF1ED760)
        RustifySkin.LiquidGlass -> Color(0xFFC0ADFF)
        RustifySkin.AppleMusic -> Color(0xFFFA2D48)
    }

    Column(
        modifier = Modifier
            .width(214.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(previewColors))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) theme.accent else theme.surfaceBorder,
                    shape = RoundedCornerShape(14.dp),
                )
                .padding(10.dp),
        ) {
            // Miniature layout skeleton representing the skin
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (skin.official) {
                        Surface(
                            color = Color(0xB3000000),
                            shape = CircleShape,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text("Official", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    } else {
                        Spacer(Modifier.size(1.dp))
                    }
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(theme.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.ink, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Miniature shelf / cards inside preview
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(if (skin == RustifySkin.Spotify) 4.dp else 8.dp))
                                .background(
                                    if (skin == RustifySkin.LiquidGlass) Color(0x33FFFFFF)
                                    else Color(0x28FFFFFF),
                                )
                                .padding(5.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(if (idx == 0) previewAccent else Color(0x66FFFFFF)),
                            )
                        }
                    }
                }

                // Miniature mini-player pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(if (skin == RustifySkin.AppleMusic) 12.dp else 5.dp))
                        .background(
                            if (skin == RustifySkin.LiquidGlass) Color(0x45FFFFFF)
                            else Color(0xCC222222),
                        )
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(previewAccent),
                    )
                }
            }
        }
        Column {
            Text(skin.label, style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
            if (skin.author.isNotBlank()) {
                Text("By ${skin.author}", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
            }
        }
    }
}

@Composable
private fun ColorThemeSwatchCard(
    ct: ColorThemeData,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = Color(ct.bgTop)
    val accent = Color(ct.accent)
    val text = Color(ct.text)
    val muted = Color(ct.muted)
    val surf = Color(ct.surfaceBg)
    val ink = Color(ct.ink)

    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else Color(ct.surfaceBorder),
        ),
        modifier = modifier
            .height(92.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ct.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (ct.author.isNotBlank() && !ct.author.equals("Davidonchik", ignoreCase = true)) {
                        Text(
                            ct.author,
                            fontSize = 11.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = ink, modifier = Modifier.size(13.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(accent, text, muted, surf).forEach { dot ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(dot)
                            .border(0.75.dp, Color(0x33FFFFFF), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceControlsSection(
    appearance: UiAppearancePrefs,
    vm: RustifyViewModel,
) {
    val theme = LocalRustifyTheme.current
    val context = LocalContext.current
    var activeIcon by remember { mutableStateOf(AppIconManager.currentIcon(context)) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ThemeCard {
            Text(appearance.skin.label, style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
            Text(
                "These settings belong to the active theme look.",
                style = MaterialTheme.typography.labelMedium,
                color = theme.textSecondary,
            )
            Spacer(Modifier.height(12.dp))

            if (appearance.skin == RustifySkin.AppleMusic && appearance.colorThemeId == "default") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Apple Music mode", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                    SegmentedPills(
                        options = listOf("dark" to "Dark", "light" to "Light"),
                        selectedKey = if (appearance.appleLightMode) "light" else "dark",
                        onSelect = { mode -> vm.updateAppearance { it.copy(appleLightMode = mode == "light") } },
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Color from the cover", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                Text("${(appearance.coverColorStrength * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
            }
            SpotifySeekBar(
                value = appearance.coverColorStrength,
                valueRange = 0f..1f,
                onValueChange = { v -> vm.updateAppearance { it.copy(coverColorStrength = v) } },
                onValueChangeFinished = {},
                activeColor = theme.accent,
                inactiveColor = theme.buttonBg,
                thumbColor = theme.textPrimary,
            )
        }

        ThemeCard {
            Text("Shape", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Corners of panels", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                Text("${appearance.cornerRadiusDp} dp", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
            }
            SpotifySeekBar(
                value = appearance.cornerRadiusDp.toFloat(),
                valueRange = 0f..24f,
                onValueChange = { v -> vm.updateAppearance { it.copy(cornerRadiusDp = v.roundToInt()) } },
                onValueChangeFinished = {},
                activeColor = theme.accent,
                inactiveColor = theme.buttonBg,
                thumbColor = theme.textPrimary,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Corners of covers", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                Text("${appearance.coverRadiusDp} dp", style = MaterialTheme.typography.labelMedium, color = theme.textSecondary)
            }
            SpotifySeekBar(
                value = appearance.coverRadiusDp.toFloat(),
                valueRange = 0f..20f,
                onValueChange = { v -> vm.updateAppearance { it.copy(coverRadiusDp = v.roundToInt()) } },
                onValueChangeFinished = {},
                activeColor = theme.accent,
                inactiveColor = theme.buttonBg,
                thumbColor = theme.textPrimary,
            )
        }

        ThemeCard {
            Text("For every theme", style = MaterialTheme.typography.titleMedium, color = theme.textPrimary)
            Spacer(Modifier.height(10.dp))

            // Desktop-parity UI Scale / Zoom level (70% .. 130% + Reset)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Zoom level", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = theme.textPrimary)
                    Text("${(appearance.uiScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = theme.accent)
                }
                SpotifyPill(
                    label = "Reset",
                    selected = false,
                    onClick = { vm.updateAppearance { it.copy(uiScale = 1.0f, density = DensityPreset.Default) } },
                )
            }
            Spacer(Modifier.height(8.dp))
            val zoomSteps = listOf(0.70f, 0.80f, 0.90f, 1.00f, 1.10f, 1.20f, 1.30f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                zoomSteps.forEach { step ->
                    val active = kotlin.math.abs(appearance.uiScale - step) < 0.03f
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.updateAppearance { it.copy(uiScale = step) } }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (active) theme.accent else Color.Transparent)
                                .border(1.5.dp, if (active) theme.accent else theme.textSecondary, CircleShape),
                        )
                        Text(
                            "${(step * 100).roundToInt()}%",
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) theme.accent else theme.textSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Layout density", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                SegmentedPills(
                    options = DensityPreset.entries.map { it.id to it.label },
                    selectedKey = appearance.density.id,
                    onSelect = { id -> vm.updateAppearance { it.copy(density = DensityPreset.fromId(id)) } },
                )
            }

            Spacer(Modifier.height(14.dp))
            Text("App icon", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = theme.textPrimary)
            Text(
                "Uses the official desktop Rustify icons.",
                style = MaterialTheme.typography.labelMedium,
                color = theme.textSecondary,
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(RustifyAppIcon.entries, key = { it.id }) { icon ->
                    val selected = activeIcon == icon
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable {
                            if (activeIcon != icon) {
                                activeIcon = icon
                                AppIconManager.setIcon(context, icon)
                                vm.showToast("App icon changed to ${icon.label}")
                            }
                        },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) theme.accent else theme.surfaceBorder,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .padding(3.dp),
                        ) {
                            Image(
                                painter = painterResource(icon.previewRes),
                                contentDescription = icon.label,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(11.dp)),
                            )
                        }
                        Text(
                            icon.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) theme.accent else theme.textSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            SettingToggleRow(
                title = "Snow",
                subtitle = "Gentle falling snow across the interface",
                checked = appearance.snow,
                onCheckedChange = { on -> vm.updateAppearance { it.copy(snow = on) } },
            )
            SettingToggleRow(
                title = "Library as covers only",
                subtitle = "Show Your Library in a visual cover grid",
                checked = appearance.libraryGrid,
                onCheckedChange = { on -> vm.updateAppearance { it.copy(libraryGrid = on) } },
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Artwork quality", style = MaterialTheme.typography.bodyMedium, color = theme.textPrimary)
                SegmentedPills(
                    options = ArtworkQuality.entries.map { it.id to it.label },
                    selectedKey = appearance.artworkQuality.id,
                    onSelect = { id -> vm.updateAppearance { it.copy(artworkQuality = ArtworkQuality.fromId(id)) } },
                )
            }
            Spacer(Modifier.height(8.dp))
            SettingToggleRow(
                title = "Reduce motion",
                subtitle = "Turns off crossfades, snow animation, and extra motion",
                checked = appearance.reduceMotion,
                onCheckedChange = { on -> vm.updateAppearance { it.copy(reduceMotion = on) } },
            )
        }
    }
}
