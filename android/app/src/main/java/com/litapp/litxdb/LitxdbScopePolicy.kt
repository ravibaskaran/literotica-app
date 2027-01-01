package com.litapp.litxdb

/** Platform storage for the opaque local profile scope key. */
interface LitxdbScopeStore {
    fun readScope(): String?

    fun writeScope(scopeKey: String): Boolean
}

/**
 * Reads, creates and rotates opaque local profile scope keys. A new key is
 * returned only after storage confirms the write, so callers can fail closed
 * instead of adopting an unpersisted scope.
 */
class LitxdbScopeKeys(
    private val store: LitxdbScopeStore,
    private val newScope: () -> String,
) {
    fun currentScope(): String? {
        val existing = runCatching { store.readScope() }.getOrNull()
        if (!existing.isNullOrBlank()) return existing
        return persistNewScope()
    }

    fun rotateScope(): String? = persistNewScope()

    private fun persistNewScope(): String? {
        repeat(MAX_PERSIST_ATTEMPTS) {
            val candidate = newScope()
            if (runCatching { store.writeScope(candidate) }.getOrDefault(false)) return candidate
        }
        return null
    }

    private companion object {
        const val MAX_PERSIST_ATTEMPTS = 2
    }
}
