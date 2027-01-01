package com.litapp.ui

import android.content.Context
import com.litapp.litxdb.LitXdbTermsStore
import com.litapp.litxdb.LitxdbScopeKeys
import com.litapp.litxdb.LitxdbScopeStore
import java.util.UUID

/**
 * Device-private LitXDB terms storage. Only the affirmative local flag and
 * notice version are stored; no account identifiers, age, DOB or Library data.
 * Android backup is disabled and the metadata backup codec never reads this file.
 */
class LitxdbTermsPreferences(context: Context) : LitXdbTermsStore, LitxdbScopeStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scopeKeys = LitxdbScopeKeys(this) { newScope() }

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

    override fun readScope(): String? = prefs.getString(KEY_LOCAL_SCOPE, null)

    override fun writeScope(scopeKey: String): Boolean = try {
        prefs.edit().putString(KEY_LOCAL_SCOPE, scopeKey).commit()
    } catch (_: Exception) {
        false
    }

    /** Opaque local profile scope; null when persistence fails, so callers fail closed. */
    fun currentScopeOrNull(): String? = scopeKeys.currentScope()

    fun rotateScopeOrNull(): String? = scopeKeys.rotateScope()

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
