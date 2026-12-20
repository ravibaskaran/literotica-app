package com.litapp.core

/**
 * Tiny bounded in-memory TTL cache for read-only public discovery responses.
 * Prevents redundant requests when switching periods/tabs or navigating Back.
 */
internal class DiscoveryCache(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    private data class Entry(val value: Any, val expiresAtMs: Long)

    private val entries = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(key: String): T? {
        val entry = entries[key] ?: return null
        if (clockMs() >= entry.expiresAtMs) {
            entries.remove(key)
            return null
        }
        return entry.value as? T
    }

    @Synchronized
    fun put(key: String, value: Any) {
        entries[key] = Entry(value, clockMs() + ttlMs)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    companion object {
        const val DEFAULT_TTL_MS = 3 * 60 * 1000L
        const val DEFAULT_MAX_ENTRIES = 64
    }
}
