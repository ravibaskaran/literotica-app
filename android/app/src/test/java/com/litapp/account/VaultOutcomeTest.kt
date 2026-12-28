package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultOutcomeTest {
    @Test
    fun classifyVaultRecordRequiresBothKeysAndRejectsPartialOrBlankRecords() {
        assertEquals(VaultReadOutcome.Absent, classifyVaultRecord(null, null))

        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertEquals(corrupt, classifyVaultRecord("iv", null))
        assertEquals(corrupt, classifyVaultRecord(null, "blob"))
        assertEquals(corrupt, classifyVaultRecord("", "blob"))
        assertEquals(corrupt, classifyVaultRecord("iv", ""))
        assertEquals(corrupt, classifyVaultRecord("", ""))

        assertNull(classifyVaultRecord("iv", "blob"))
    }

    @Test
    fun vaultSessionOutcomeDefaultsLegacyFieldsAndPreservesValidSessionWithExpiryBoundary() {
        val outcome = vaultSessionOutcome(
            jwt = "header.payload.signature",
            userId = 42L,
            username = null,
            expiresAtEpochSeconds = 0L,
        )
        assertEquals(
            VaultReadOutcome.Restored(MemberSession("header.payload.signature", 42L, "", 0L)),
            outcome,
        )

        val valid = vaultSessionOutcome(
            jwt = "jwt-value",
            userId = 7L,
            username = "reader",
            expiresAtEpochSeconds = 1_800_000_000L,
        ) as VaultReadOutcome.Restored
        assertEquals("jwt-value", valid.session.jwt)
        assertEquals(7L, valid.session.userId)
        assertEquals("reader", valid.session.username)
        assertEquals(1_800_000_000L, valid.session.expiresAtEpochSeconds)
        assertFalse(valid.session.isExpired(1_799_999_999L))
        assertTrue(valid.session.isExpired(1_800_000_000L))
    }

    @Test
    fun blankJwtAndNonPositiveUserIdAreCorrupt() {
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertEquals(corrupt, vaultSessionOutcome(null, 42L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("", 42L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("   ", 42L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("jwt", 0L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("jwt", -5L, "reader", 0L))
    }

    @Test
    fun gcmIvSizeWriteOutcomeAndFailureKindsStayExact() {
        assertTrue(isValidGcmIvSize(12))
        assertFalse(isValidGcmIvSize(0))
        assertFalse(isValidGcmIvSize(11))
        assertFalse(isValidGcmIvSize(16))

        assertEquals(VaultWriteOutcome.Saved, vaultWriteOutcome(true))
        assertEquals(
            VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible),
            vaultWriteOutcome(false),
        )

        val transient = VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        val missingKey = VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertTrue(transient != missingKey)
        assertTrue(missingKey != corrupt)
        assertTrue(corrupt != transient)
    }

    @Test
    fun clearOutcomeAndLogoutWarningsAreHonestForClearedDurableAndFailed() {
        assertEquals(VaultClearOutcome.Cleared, vaultClearOutcome(removalCommitted = true, markerCommitted = true))
        assertEquals(VaultClearOutcome.Durable, vaultClearOutcome(removalCommitted = false, markerCommitted = true))
        val failed = vaultClearOutcome(removalCommitted = false, markerCommitted = false) as VaultClearOutcome.Failed
        assertEquals(VaultFailureReason.StorageInaccessible, failed.reason)
        assertTrue(failed.retryRecommended)
        assertTrue(VaultClearOutcome.Cleared.isDurableSuccess())
        assertTrue(VaultClearOutcome.Durable.isDurableSuccess())
        assertFalse(failed.isDurableSuccess())

        assertNull(logoutWarningForClear(VaultClearOutcome.Cleared))
        val durableWarning = logoutWarningForClear(VaultClearOutcome.Durable)
        assertTrue(durableWarning != null && durableWarning.contains("cleanup"))
        assertTrue(durableWarning != null && durableWarning.contains("Retry"))
        val warning = logoutWarningForClear(VaultClearOutcome.Failed(retryRecommended = true))
        assertTrue(warning != null && warning.contains("could not"))
    }

    @Test
    fun signedOutMarkerSuppressesStaleRecordAndPendingCleanupNeedsMarkerAndLeftovers() {
        assertTrue(isSignedOutMarker("signed_out"))
        assertFalse(isSignedOutMarker(null))
        assertFalse(isSignedOutMarker("signed_in"))

        assertFalse(isPendingCleanupState(null, hasIv = true, hasBlob = true))
        assertFalse(isPendingCleanupState("signed_in", hasIv = true, hasBlob = true))
        assertFalse(isPendingCleanupState("signed_out", hasIv = false, hasBlob = false))
        assertTrue(isPendingCleanupState("signed_out", hasIv = true, hasBlob = false))
        assertTrue(isPendingCleanupState("signed_out", hasIv = false, hasBlob = true))
        assertTrue(isPendingCleanupState("signed_out", hasIv = true, hasBlob = true))
    }
}
