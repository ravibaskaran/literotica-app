package com.litapp.litxdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class RecordingScopeStore(
    var stored: String? = null,
    private val outcomes: List<Boolean> = emptyList(),
) : LitxdbScopeStore {
    var writes = 0
        private set
    private var outcomeIndex = 0

    override fun readScope(): String? = stored

    override fun writeScope(scopeKey: String): Boolean {
        writes += 1
        val succeeds = if (outcomeIndex < outcomes.size) outcomes[outcomeIndex] else true
        outcomeIndex += 1
        if (succeeds) stored = scopeKey
        return succeeds
    }
}

/**
 * Direct coverage for the fail-closed scope contract used by AppState and
 * LitxdbTermsPreferences: a new key is returned only after storage confirms
 * the write, and an unpersisted key is never adopted.
 */
class LitxdbScopePolicyTest {

    @Test
    fun existingNonBlankScopeIsReusedWithoutGeneratingOrWriting() {
        val store = RecordingScopeStore(stored = "opaque-existing")
        var generated = 0
        val keys = LitxdbScopeKeys(store) { "opaque-${++generated}" }

        assertEquals("opaque-existing", keys.currentScope())
        assertEquals("opaque-existing", keys.currentScope())
        assertEquals(0, generated)
        assertEquals(0, store.writes)
    }

    @Test
    fun missingOrBlankScopeIsReplacedWithAPersistedNewKey() {
        listOf(null, "", "   ").forEach { existing ->
            val store = RecordingScopeStore(stored = existing)
            val keys = LitxdbScopeKeys(store) { "opaque-new" }

            assertEquals("opaque-new", keys.currentScope())
            assertEquals("opaque-new", store.stored)
            assertEquals(1, store.writes)
        }
    }

    @Test
    fun firstWriteFailureIsRetriedAndSecondConfirmedKeyReturned() {
        val store = RecordingScopeStore(outcomes = listOf(false, true))
        var generated = 0
        val keys = LitxdbScopeKeys(store) { "opaque-${++generated}" }

        assertEquals("opaque-2", keys.currentScope())
        assertEquals("opaque-2", store.stored)
        assertEquals(2, store.writes)
    }

    @Test
    fun twoFailedWritesReturnNullAndNeverAdoptAnUnpersistedScope() {
        val store = RecordingScopeStore(outcomes = listOf(false, false))
        var generated = 0
        val keys = LitxdbScopeKeys(store) { "opaque-${++generated}" }

        assertNull(keys.currentScope())
        assertNull(store.stored)
        assertEquals(2, store.writes)

        // A later open retries from a fresh candidate instead of reusing the failed one.
        val retried = LitxdbScopeKeys(store) { "opaque-${++generated}" }
        assertEquals("opaque-3", retried.currentScope())
        assertEquals("opaque-3", store.stored)
    }

    @Test
    fun throwingScopeWritesFailClosedAndRotationFailureLeavesStoredScopeIntact() {
        val throwing = object : LitxdbScopeStore {
            override fun readScope(): String? = null
            override fun writeScope(scopeKey: String): Boolean = error("storage rejected write")
        }
        assertNull(LitxdbScopeKeys(throwing) { "opaque-next" }.currentScope())

        val rotation = RecordingScopeStore(
            stored = "opaque-existing",
            outcomes = listOf(false, false),
        )
        val keys = LitxdbScopeKeys(rotation) { "opaque-rotated" }
        assertNull(keys.rotateScope())
        assertEquals("opaque-existing", rotation.stored)
        assertEquals(2, rotation.writes)
    }
}
