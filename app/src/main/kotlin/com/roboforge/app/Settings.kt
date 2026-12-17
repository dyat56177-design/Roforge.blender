package com.roboforge.app

import android.content.Context

/** Render presets: anti-aliasing samples and resolution scale of the 3D viewport. */
enum class RenderQuality(val label: String, val samples: Int, val scale: Float) {
    LOW("Low", 0, 0.7f),
    MEDIUM("Medium", 2, 1f),
    HIGH("High", 4, 1f),
}

data class AppSettings(
    val quality: RenderQuality = RenderQuality.MEDIUM,
    val autosave: Boolean = true,
    val showGrid: Boolean = true,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load() = AppSettings(
        quality = RenderQuality.values().firstOrNull { it.name == prefs.getString("quality", null) }
            ?: RenderQuality.MEDIUM,
        autosave = prefs.getBoolean("autosave", true),
        showGrid = prefs.getBoolean("grid", true),
    )

    fun save(s: AppSettings) {
        prefs.edit()
            .putString("quality", s.quality.name)
            .putBoolean("autosave", s.autosave)
            .putBoolean("grid", s.showGrid)
            .apply()
    }
}
