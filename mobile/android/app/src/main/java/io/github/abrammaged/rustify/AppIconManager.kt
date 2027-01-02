package io.github.abrammaged.rustify

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes

enum class RustifyAppIcon(
    val id: String,
    val label: String,
    val aliasClass: String,
    @DrawableRes val previewRes: Int,
) {
    Glass("glass", "Glass", "io.github.abrammaged.rustify.LauncherGlass", R.drawable.ic_app_glass),
    Dark("dark", "Dark", "io.github.abrammaged.rustify.LauncherDark", R.drawable.ic_app_dark),
    Graphite("graphite", "Graphite", "io.github.abrammaged.rustify.LauncherGraphite", R.drawable.ic_app_graphite),
    Silver("silver", "Silver", "io.github.abrammaged.rustify.LauncherSilver", R.drawable.ic_app_silver),
    Midnight("midnight", "Midnight", "io.github.abrammaged.rustify.LauncherMidnight", R.drawable.ic_app_midnight),
    Classic("classic", "Classic", "io.github.abrammaged.rustify.LauncherClassic", R.drawable.ic_app_classic),
}

object AppIconManager {
    fun currentIcon(context: Context): RustifyAppIcon {
        val pm = context.packageManager
        for (icon in RustifyAppIcon.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(context, icon.aliasClass))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon
            }
        }
        return RustifyAppIcon.Glass
    }

    fun setIcon(context: Context, target: RustifyAppIcon) {
        val pm = context.packageManager
        // Enable the target launcher alias first so Android never sees zero launcher entries.
        pm.setComponentEnabledSetting(
            ComponentName(context, target.aliasClass),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (icon in RustifyAppIcon.entries) {
            if (icon == target) continue
            pm.setComponentEnabledSetting(
                ComponentName(context, icon.aliasClass),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
