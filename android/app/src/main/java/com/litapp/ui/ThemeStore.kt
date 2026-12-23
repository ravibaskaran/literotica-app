package com.litapp.ui

import android.content.Context
import com.litapp.core.LitLanguage

/**
 * Synchronous theme storage. A DataStore flow is asynchronous and would flash on
 * cold start, so the override is read once, synchronously, before the first
 * content frame.
 */
class ThemeStore(context: Context) {
    private val prefs = context.getSharedPreferences("litapp", Context.MODE_PRIVATE)

    var mode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString(KEY, ThemeMode.System.name)!!) }
            .getOrDefault(ThemeMode.System)
        set(value) {
            prefs.edit().putString(KEY, value.name).apply()
        }

    var density: LayoutDensity
        get() = parseLayoutDensity(prefs.getString(DENSITY_KEY, LayoutDensity.Compact.name))
        set(value) {
            prefs.edit().putString(DENSITY_KEY, value.name).apply()
        }

    var language: LitLanguage
        get() = LitLanguage.fromId(prefs.getInt(LANGUAGE_KEY, LitLanguage.English.id))
        set(value) {
            prefs.edit().putInt(LANGUAGE_KEY, value.id).apply()
        }

    var wifiOnlyDownloads: Boolean
        get() = prefs.getBoolean(WIFI_ONLY_KEY, false)
        set(value) {
            prefs.edit().putBoolean(WIFI_ONLY_KEY, value).apply()
        }

    var showReadingHubCounts: Boolean
        get() = prefs.getBoolean(READING_HUB_COUNTS_KEY, true)
        set(value) {
            prefs.edit().putBoolean(READING_HUB_COUNTS_KEY, value).apply()
        }

    var showReadingHubSuggestions: Boolean
        get() = prefs.getBoolean(READING_HUB_SUGGESTIONS_KEY, false)
        set(value) {
            prefs.edit().putBoolean(READING_HUB_SUGGESTIONS_KEY, value).apply()
        }

    private companion object {
        const val KEY = "theme_mode"
        const val DENSITY_KEY = "layout_density"
        const val LANGUAGE_KEY = "language_id"
        const val WIFI_ONLY_KEY = "wifi_only_downloads"
        const val READING_HUB_COUNTS_KEY = "reading_hub_counts"
        const val READING_HUB_SUGGESTIONS_KEY = "reading_hub_suggestions"
    }
}
