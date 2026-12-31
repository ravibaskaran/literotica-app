package com.litapp.ui

import android.content.Context
import com.litapp.litxdb.LitXdbTermsStore
import java.util.UUID

/**
 * Device-private LitXDB terms storage. Only the affirmative local flag and
 * notice version are stored; no account identifiers, age, DOB or Library data.
 * Android backup is disabled and the metadata backup codec never reads this file.
 */
class LitxdbTermsPreferences(context: Context) : LitXdbTermsStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun read(scopeKey: String): String? = prefs.getString(key(scopeKey), null)

    override fun write(scopeKey: String, value: String): Boolean = try {
        prefs.edit().putString(key(scopeKey), value).commit()
    } catch (_: Exception) {
        false
    }

    override fun clear(scopeKey: String): Boolean = try {
        prefs.edit().remove(key(scopeKey)).commit()
    } catch (_: Exception) {
        false
    }

    /** Opaque local profile scope; never derived from account identity or the login vault. */
    fun currentScope(): String = prefs.getString(KEY_LOCAL_SCOPE, null)
        ?: newScope().also { prefs.edit().putString(KEY_LOCAL_SCOPE, it).commit() }

    fun rotateScope(): String = newScope().also { prefs.edit().putString(KEY_LOCAL_SCOPE, it).commit() }

    private fun newScope(): String = "local-" + UUID.randomUUID()

    private fun key(scopeKey: String): String {
        require(scopeKey.isNotBlank()) { "scopeKey is required" }
        return "$KEY_PREFIX$scopeKey"
    }

    private companion object {
        const val PREFS_NAME = "litapp_litxdb_terms"
        const val KEY_LOCAL_SCOPE = "local_scope"
        const val KEY_PREFIX = "terms:"
    }
}
