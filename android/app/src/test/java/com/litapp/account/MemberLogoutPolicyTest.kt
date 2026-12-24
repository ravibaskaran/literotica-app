package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberLogoutPolicyTest {
    @Test
    fun localRemovalNeverCallsRemoteLogout() {
        assertFalse(shouldCallRemoteLogout(MemberSignOutKind.LocalRemoval, hasSessionJwt = false))
        assertFalse(shouldCallRemoteLogout(MemberSignOutKind.LocalRemoval, hasSessionJwt = true))
    }

    @Test
    fun activeSignOutCallsRemoteLogoutOnlyWithSessionJwt() {
        assertTrue(shouldCallRemoteLogout(MemberSignOutKind.ActiveSignOut, hasSessionJwt = true))
        assertFalse(shouldCallRemoteLogout(MemberSignOutKind.ActiveSignOut, hasSessionJwt = false))
    }

    @Test
    fun onlyOkIsAcceptedRemoteLogout() {
        assertEquals(
            RemoteLogoutStatus.Accepted,
            classifyRemoteLogoutStatus(RemoteLogoutHttpOutcome.Ok),
        )
        assertEquals(
            RemoteLogoutStatus.NotAttempted,
            classifyRemoteLogoutStatus(RemoteLogoutHttpOutcome.NotAttempted),
        )
        assertEquals(
            RemoteLogoutStatus.Rejected,
            classifyRemoteLogoutStatus(RemoteLogoutHttpOutcome.Unauthorized),
        )
        listOf(
            RemoteLogoutHttpOutcome.NotFound,
            RemoteLogoutHttpOutcome.Challenge,
            RemoteLogoutHttpOutcome.Offline,
            RemoteLogoutHttpOutcome.RateLimited,
            RemoteLogoutHttpOutcome.Unavailable,
        ).forEach { outcome ->
            assertEquals(RemoteLogoutStatus.Unknown, classifyRemoteLogoutStatus(outcome))
        }
    }

    @Test
    fun ambiguousRemoteOutcomesNeverClaimAccepted() {
        RemoteLogoutHttpOutcome.entries
            .filterNot { it == RemoteLogoutHttpOutcome.Ok }
            .forEach { outcome ->
                assertNotEquals(RemoteLogoutStatus.Accepted, classifyRemoteLogoutStatus(outcome))
            }
        assertNotEquals(
            RemoteLogoutStatus.Accepted,
            classifyRemoteLogoutStatus(RemoteLogoutHttpOutcome.NotFound),
        )
        assertNotEquals(
            RemoteLogoutStatus.Accepted,
            classifyRemoteLogoutStatus(RemoteLogoutHttpOutcome.Unauthorized),
        )
    }

    @Test
    fun durableClearAnnouncesLocalResultWithoutServerClaim() {
        assertEquals(
            "Saved login removed from this device.",
            localSignOutResultMessage(MemberSignOutKind.LocalRemoval, VaultClearOutcome.Cleared),
        )
        assertEquals(
            "Saved login removed from this device.",
            localSignOutResultMessage(MemberSignOutKind.LocalRemoval, VaultClearOutcome.Durable),
        )
        assertEquals(
            "Signed out on this device.",
            localSignOutResultMessage(MemberSignOutKind.ActiveSignOut, VaultClearOutcome.Cleared),
        )
        assertEquals(
            "Signed out on this device.",
            localSignOutResultMessage(MemberSignOutKind.ActiveSignOut, VaultClearOutcome.Durable),
        )
    }

    @Test
    fun failedOrMissingClearWarnsInsteadOfClaimingSuccess() {
        val failed = VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)
        val expectedActiveWarning = logoutWarningForClear(failed)
        listOf<VaultClearOutcome?>(failed, null).forEach { outcome ->
            val message = localSignOutResultMessage(MemberSignOutKind.ActiveSignOut, outcome)
            assertEquals(expectedActiveWarning, message)
            assertFalse(message.contains("Signed out on the site"))
            assertFalse(message.contains("server"))
            assertFalse(message.contains("Literotica"))
            assertTrue(message.contains("could not be fully removed"))
            assertTrue(message.contains("before closing the app"))
        }
        listOf<VaultClearOutcome?>(failed, null).forEach { outcome ->
            val message = localSignOutResultMessage(MemberSignOutKind.LocalRemoval, outcome)
            assertFalse(message.contains("Signed out"))
            assertFalse(message.contains("server"))
            assertFalse(message.contains("Literotica"))
            assertTrue(message.contains("Couldn't remove the saved login from this device"))
            assertTrue(message.contains("Retry before closing the app"))
        }
    }

    @Test
    fun signOutCommandSelectionUsesActiveOnlyForVerifiedSession() {
        assertEquals(
            MemberSignOutKind.ActiveSignOut,
            signOutKindForCurrentState(hasSession = true, status = MemberSessionStatus.Verified),
        )
        listOf(
            MemberSessionStatus.SignedOut,
            MemberSessionStatus.Restoring,
            MemberSessionStatus.Verifying,
            MemberSessionStatus.Unavailable,
            MemberSessionStatus.ChallengeRequired,
            MemberSessionStatus.ExpiredOrRevoked,
            MemberSessionStatus.RateLimited,
            MemberSessionStatus.IdentityLocked,
        ).forEach { status ->
            assertEquals(
                MemberSignOutKind.LocalRemoval,
                signOutKindForCurrentState(hasSession = true, status = status),
            )
        }
        assertEquals(
            MemberSignOutKind.LocalRemoval,
            signOutKindForCurrentState(hasSession = false, status = MemberSessionStatus.Verified),
        )
    }

    @Test
    fun accountSwitchDetectsStaleGeneration() {
        assertFalse(isAccountSwitchStale(resultGeneration = 4L, currentGeneration = 4L))
        assertTrue(isAccountSwitchStale(resultGeneration = 3L, currentGeneration = 4L))
        assertTrue(isAccountSwitchStale(resultGeneration = 5L, currentGeneration = 4L))
    }
}
