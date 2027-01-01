package com.litapp.litxdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTermsStore(
    val values: MutableMap<String, String> = mutableMapOf(),
) : LitXdbTermsStore {
    var failRead = false
    var failWrite = false
    var failClear = false

    /** Reports a successful write without persisting it, like a store whose commit lied. */
    var dropWriteSilently = false
    var writes = 0
    var clears = 0

    override fun read(scopeKey: String): String? {
        if (failRead) error("read failed")
        return values[scopeKey]
    }

    override fun write(scopeKey: String, value: String): Boolean {
        writes += 1
        if (failWrite) return false
        if (dropWriteSilently) return true
        values[scopeKey] = value
        return true
    }

    override fun clear(scopeKey: String): Boolean {
        clears += 1
        if (failClear) return false
        values.remove(scopeKey)
        return true
    }
}

/** A second store over the same durable bytes, standing in for a process restart. */
private fun restartStore(durable: MutableMap<String, String>): FakeTermsStore =
    FakeTermsStore(durable)

class LitXdbTermsTest {
    @Test
    fun disclosureTextAndNoticeVersionAreExact() {
        val expected =
            "I confirm I'm 18 or older.\n\n" +
                "This confirmation stays on this device. LitApp never sends this confirmation, your exact age or your date " +
                "of birth to LitXDB. Choosing LitXDB sends the search you can see once, and so does each later switch into " +
                "LitXDB. Confirming in Privacy only records the check. Suggestion lookups stay optional and you can " +
                "withdraw this confirmation in Privacy."
        val repository = LitXdbTermsRepository(FakeTermsStore(), "guest-local-a")

        assertEquals(3, LITXDB_NOTICE_VERSION)
        assertEquals(expected, LITXDB_DISCLOSURE_TEXT)
        assertEquals(expected, repository.disclosureText())
    }

    @Test
    fun uncheckedOrMissingStateCannotEnable() {
        val repository = LitXdbTermsRepository(FakeTermsStore(), "guest-local-a")

        assertFalse(repository.isAllowed)
        assertEquals(LitXdbTermsStatus.MISSING, LitXdbTermsPolicy.status(null))
        assertFalse(LitXdbTermsPolicy.canEnable(null as String?))
        assertFalse(LitXdbTermsPolicy.canEnable(null as LitXdbTermsRecord?))
        assertFalse(LitXdbTermsPolicy.needsReconfirmation(null as String?))
    }

    @Test
    fun declinedRecordCannotEnable() {
        val declined = LitXdbTermsPolicy.withdraw()
        val encoded = LitXdbTermsPolicy.encode(declined)
        val store = FakeTermsStore()
        store.values["guest-local-a"] = encoded

        assertFalse(declined.confirmed)
        assertEquals(declined, LitXdbTermsPolicy.decode(encoded))
        assertEquals(LitXdbTermsStatus.DECLINED, LitXdbTermsPolicy.status(encoded))
        assertFalse(LitXdbTermsPolicy.canEnable(encoded))
        assertFalse(LitXdbTermsPolicy.canEnable(declined))
        assertFalse(LitXdbTermsPolicy.needsReconfirmation(encoded))
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
    }

    @Test
    fun corruptUnknownOrExtraPayloadsFailClosed() {
        val badPayloads = listOf(
            "",
            " ",
            "garbage",
            "{\"confirmed\":true,\"noticeVersion\":1}",
            "litxdb-terms",
            "litxdb-terms|confirmed=1",
            "litxdb-terms|confirmed=1|notice=2|age=18",
            "litxdb-terms|confirmed=1|notice=2|dob=1990-01-01",
            "litxdb-terms|confirmed=1|notice=2|",
            "litxdb-terms|confirmed=1|notice=2|confirmed=1",
            "litxdb-terms|notice=2|confirmed=1",
            "litxdb-terms|confirmed=yes|notice=2",
            "litxdb-terms|confirmed=true|notice=2",
            "litxdb-terms|confirmed=1|notice=one",
            "litxdb-terms|confirmed=1|notice=-1",
            "litxdb-terms|confirmed=1|notice=02",
            "litxdb-terms|confirmed=1|notice=2 ",
            " litxdb-terms|confirmed=1|notice=2",
            "litxdb-terms|confirmed=1|notice=99999999999999999999",
            "litxdb-terms-v2|confirmed=1|notice=2",
            "litxdb-terms|confirmed=1|notice=2\n",
        )

        badPayloads.forEach { raw ->
            assertNull("decode $raw", LitXdbTermsPolicy.decode(raw))
            assertEquals("status $raw", LitXdbTermsStatus.INVALID, LitXdbTermsPolicy.status(raw))
            assertFalse("canEnable $raw", LitXdbTermsPolicy.canEnable(raw))
            assertFalse("needsReconfirmation $raw", LitXdbTermsPolicy.needsReconfirmation(raw))
            val store = FakeTermsStore()
            store.values["guest-local-a"] = raw
            assertFalse("repository $raw", LitXdbTermsRepository(store, "guest-local-a").isAllowed)
        }
    }

    @Test
    fun futureNoticeVersionFailsClosed() {
        val future = LitXdbTermsPolicy.encode(
            LitXdbTermsRecord(confirmed = true, noticeVersion = LITXDB_NOTICE_VERSION + 1),
        )
        val store = FakeTermsStore()
        store.values["guest-local-a"] = future

        assertEquals(LitXdbTermsStatus.INVALID, LitXdbTermsPolicy.status(future))
        assertFalse(LitXdbTermsPolicy.canEnable(future))
        assertFalse(LitXdbTermsPolicy.needsReconfirmation(future))
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
    }

    @Test
    fun previousNoticeVersionRequiresReconfirmation() {
        val previous = LitXdbTermsRecord(confirmed = true, noticeVersion = LITXDB_NOTICE_VERSION - 1)
        val encoded = LitXdbTermsPolicy.encode(previous)
        val store = FakeTermsStore()
        store.values["guest-local-a"] = encoded
        val repository = LitXdbTermsRepository(store, "guest-local-a")

        assertEquals(previous, LitXdbTermsPolicy.decode(encoded))
        assertEquals(LitXdbTermsStatus.NEEDS_RECONFIRMATION, LitXdbTermsPolicy.status(encoded))
        assertFalse(LitXdbTermsPolicy.canEnable(encoded))
        assertTrue(LitXdbTermsPolicy.needsReconfirmation(encoded))
        assertTrue(LitXdbTermsPolicy.needsReconfirmation(previous))
        assertFalse(repository.isAllowed)

        assertTrue(repository.confirm())
        assertTrue(repository.isAllowed)
        assertEquals(
            LITXDB_NOTICE_VERSION,
            LitXdbTermsPolicy.decode(store.values["guest-local-a"])?.noticeVersion,
        )
        assertFalse(LitXdbTermsPolicy.needsReconfirmation(store.values["guest-local-a"]))
    }

    @Test
    fun acceptedChoiceSurvivesReload() {
        val store = FakeTermsStore()
        val repository = LitXdbTermsRepository(store, "guest-local-a")

        assertTrue(repository.confirm())
        assertTrue(repository.isAllowed)
        assertEquals("litxdb-terms|confirmed=1|notice=3", store.values["guest-local-a"])
        assertEquals(LitXdbTermsPolicy.accept(), LitXdbTermsPolicy.decode(store.values["guest-local-a"]))
        assertTrue(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
    }

    @Test
    fun encodedPayloadHasOnlyFlagAndNoticeVersion() {
        val encoded = LitXdbTermsPolicy.encode(LitXdbTermsPolicy.accept())

        assertEquals(listOf("litxdb-terms", "confirmed=1", "notice=3"), encoded.split('|'))
        val lower = encoded.lowercase()
        listOf("age", "dob", "birth", "identity", "18").forEach { forbidden ->
            assertFalse("unexpected $forbidden in $encoded", lower.contains(forbidden))
        }
    }

    @Test
    fun withdrawalAndResetClearEligibility() {
        val store = FakeTermsStore()
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())
        assertTrue(repository.isAllowed)

        assertTrue(repository.withdraw())
        assertFalse(repository.isAllowed)
        assertNull(store.values["guest-local-a"])
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)

        assertTrue(repository.withdraw())
        assertFalse(repository.isAllowed)
        assertTrue(repository.confirm())
        assertTrue(repository.isAllowed)
    }

    @Test
    fun writeFailureBlocksEnable() {
        val store = FakeTermsStore()
        store.failWrite = true
        val repository = LitXdbTermsRepository(store, "guest-local-a")

        assertFalse(repository.confirm())
        assertFalse(repository.isAllowed)
        assertNull(store.values["guest-local-a"])
    }

    @Test
    fun clearFailureStillBlocksAndCanBeRetried() {
        val store = FakeTermsStore()
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())
        assertTrue(repository.isAllowed)

        store.failClear = true
        assertFalse(repository.withdraw())
        assertFalse(repository.isAllowed)
        assertNotNull(store.values["guest-local-a"])
        assertEquals(LitXdbTermsStatus.DECLINED, LitXdbTermsPolicy.status(store.values["guest-local-a"]))

        store.failClear = false
        assertTrue(repository.withdraw())
        assertFalse(repository.isAllowed)
        assertNull(store.values["guest-local-a"])
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
    }

    @Test
    fun clearAndTombstoneFailureStillBlocksNewRepositoryForSameStore() {
        val store = FakeTermsStore()
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())
        store.failClear = true
        store.failWrite = true
        assertFalse(repository.withdraw())
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)

        store.failWrite = false
        store.failClear = false
        assertTrue(LitXdbTermsRepository(store, "guest-local-a").withdraw())
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
    }

    @Test
    fun booleanWithdrawNeverClaimsErasureWhenOnlyTheTombstonePersisted() {
        val durable = mutableMapOf<String, String>()
        val store = FakeTermsStore(durable)
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())

        store.failClear = true
        assertFalse(repository.withdraw())
        assertFalse(repository.isAllowed)
        assertEquals(LitXdbTermsStatus.DECLINED, LitXdbTermsPolicy.status(durable["guest-local-a"]))
    }

    @Test
    fun verifiedTombstoneDeniesAfterRestartAndRetryStillErases() {
        val durable = mutableMapOf<String, String>()
        val store = FakeTermsStore(durable)
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())

        store.failClear = true
        assertEquals(LitXdbWithdrawalOutcome.REPLACED, repository.withdrawOutcome())
        assertFalse(repository.isAllowed)
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
        assertEquals(LitXdbTermsStatus.DECLINED, LitXdbTermsPolicy.status(durable["guest-local-a"]))

        // Restart: a fresh store reads the same durable bytes and must stay denied.
        assertFalse(LitXdbTermsRepository(restartStore(durable), "guest-local-a").isAllowed)

        // Explicit retry once storage recovers erases the record instead of replacing it.
        store.failClear = false
        assertEquals(LitXdbWithdrawalOutcome.CLEARED, repository.withdrawOutcome())
        assertNull(durable["guest-local-a"])
        assertFalse(LitXdbTermsRepository(restartStore(durable), "guest-local-a").isAllowed)
    }

    @Test
    fun failedClearAndTombstoneBlockOnlyThisProcessAndCannotDenyAfterRestart() {
        val durable = mutableMapOf<String, String>()
        val store = FakeTermsStore(durable)
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())
        val affirmative = durable["guest-local-a"]

        store.failClear = true
        store.failWrite = true
        assertEquals(LitXdbWithdrawalOutcome.UNSAVED, repository.withdrawOutcome())
        assertFalse(repository.isAllowed)
        assertFalse(LitXdbTermsRepository(store, "guest-local-a").isAllowed)
        assertEquals(affirmative, durable["guest-local-a"])

        // Documented limit: storage rejected both the removal and the tombstone, so
        // the bytes a restart reads are still affirmative. The app must keep the
        // failure visible and offer Retry instead of claiming the withdrawal held.
        assertTrue(LitXdbTermsRepository(restartStore(durable), "guest-local-a").isAllowed)
    }

    @Test
    fun tombstoneThatStorageDidNotPersistIsNotReportedAsDenied() {
        val durable = mutableMapOf<String, String>()
        val store = FakeTermsStore(durable)
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())

        store.failClear = true
        store.dropWriteSilently = true
        assertEquals(LitXdbWithdrawalOutcome.UNSAVED, repository.withdrawOutcome())
        assertFalse(repository.isAllowed)
        assertEquals(LitXdbTermsStatus.CONFIRMED, LitXdbTermsPolicy.status(durable["guest-local-a"]))
        assertTrue(LitXdbTermsRepository(restartStore(durable), "guest-local-a").isAllowed)
    }

    @Test
    fun retryAfterUnsavedWithdrawalErasesOnceStorageRecovers() {
        val durable = mutableMapOf<String, String>()
        val store = FakeTermsStore(durable)
        val repository = LitXdbTermsRepository(store, "guest-local-a")
        assertTrue(repository.confirm())

        store.failClear = true
        store.failWrite = true
        assertEquals(LitXdbWithdrawalOutcome.UNSAVED, repository.withdrawOutcome())
        assertFalse(repository.withdraw())

        store.failClear = false
        store.failWrite = false
        assertTrue(repository.withdraw())
        assertNull(durable["guest-local-a"])
        assertFalse(repository.isAllowed)
        assertFalse(LitXdbTermsRepository(restartStore(durable), "guest-local-a").isAllowed)
    }

    @Test
    fun readFailureFailsClosed() {
        val store = FakeTermsStore()
        store.values["guest-local-a"] = LitXdbTermsPolicy.encode(LitXdbTermsPolicy.accept())
        store.failRead = true
        val repository = LitXdbTermsRepository(store, "guest-local-a")

        assertFalse(repository.isAllowed)
        assertFalse(repository.confirm())
    }

    @Test
    fun differentScopeDoesNotInheritConfirmation() {
        val store = FakeTermsStore()
        val guestA = LitXdbTermsRepository(store, "guest-local-a")
        val guestB = LitXdbTermsRepository(store, "guest-local-b")

        assertTrue(guestA.confirm())
        assertTrue(guestA.isAllowed)
        assertFalse(guestB.isAllowed)
        assertNull(store.values["guest-local-b"])

        assertTrue(guestB.confirm())
        assertTrue(guestA.isAllowed)
        assertTrue(guestB.isAllowed)
        assertTrue(guestB.withdraw())
        assertTrue(guestA.isAllowed)
        assertFalse(guestB.isAllowed)
    }
}
