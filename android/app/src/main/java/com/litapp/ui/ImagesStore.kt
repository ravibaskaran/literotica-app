package com.litapp.ui

import android.content.Context

/**
 * Whether the app shows images. Read synchronously so the first frame already
 * knows the answer; with images off, an illustrated work draws its title jacket
 * and keeps the reserved image frame.
 */
class ImagesStore(context: Context) {
    private val prefs = context.getSharedPreferences("litapp.images", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    private companion object {
        const val KEY_ENABLED = "enabled"
    }
}
