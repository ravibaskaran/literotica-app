package com.litapp.ui

import android.content.Context
import com.litapp.account.SeenMarkerSnapshot
import com.litapp.account.SeenMarkerStore
import com.litapp.account.sanitizeSeenIds

/**
 * Device-only per-account seen markers for member activity new indicators.
 * Android backup is disabled and the app's SAF backup codec never reads these
 * preferences, so the markers are excluded from backups by construction.
 */
internal class MemberSeenMarkerPreferences(context: Context) : SeenMarkerStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(accountUserId: Long): SeenMarkerSnapshot? {
        val storedUser = prefs.getLong(KEY_USER, -1L)
        if (storedUser != accountUserId) return null
        val ids = sanitizeSeenIds(prefs.getStringSet(KEY_IDS, emptySet()).orEmpty())
        val baseline = prefs.getBoolean(KEY_BASELINE, false)
        return SeenMarkerSnapshot(accountUserId = accountUserId, seenIds = ids, hasBaseline = baseline)
    }

    override fun save(snapshot: SeenMarkerSnapshot) {
        prefs.edit()
            .putLong(KEY_USER, snapshot.accountUserId)
            .putStringSet(KEY_IDS, snapshot.seenIds)
            .putBoolean(KEY_BASELINE, snapshot.hasBaseline)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "litapp_member_markers"
        const val KEY_USER = "account_user_id"
        const val KEY_IDS = "seen_event_ids"
        const val KEY_BASELINE = "has_baseline"
    }
}
