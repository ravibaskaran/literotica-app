package com.litapp.ui

import android.content.Context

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

    private companion object {
        const val KEY = "theme_mode"
        const val DENSITY_KEY = "layout_density"
    }
}
