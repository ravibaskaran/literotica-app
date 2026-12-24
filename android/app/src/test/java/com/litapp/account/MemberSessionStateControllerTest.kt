package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberSessionStateControllerTest {
    private val now = 1_000L
    private val session = MemberSession("jwt-b", 42L, "member", now + 600)
    private val other = MemberSession("jwt-other", 77L, "other", now + 900)

    @Test
    fun rotationRestoresVerifiedSessionAndAllowsPrivateRequest() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(session)

        val restored = controller.restoreForRotation()
        assertEquals(MemberSessionRestore.Verified(session), restored)

        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptVerified(session, generation))
        assertTrue(coordinator.canRequestData())
        assertEquals(session, coordinator.sessionForDataRequest(generation))
    }

    @Test
    fun sectionRejectionQuarantineSurvivesRecreationWithoutVerifiedOrPrivateAccess() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(session)
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptVerified(session, generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))

        // Production section 401 path: AppState quarantines and keeps the session visible.
        assertTrue(coordinator.markRejected(generation))
        assertEquals(
            MemberSessionStatus.Unavailable,
            coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unavailable),
        )
        assertTrue(controller.onSectionRejected(session))
        assertTrue(controller.isQuarantined())

        // Activity recreation must not promote the quarantined B session back to Verified.
        val restored = controller.restoreForRotation()
        assertEquals(MemberSessionRestore.Quarantined(session), restored)
        val recreatedCoordinator = MemberSessionCoordinator()
        val recreatedGeneration = recreatedCoordinator.beginRestore(session)!!
        assertEquals(
            MemberSessionStatus.Unavailable,
            recreatedCoordinator.applyCheckOutcome(recreatedGeneration, MemberCheckOutcome.Unavailable),
        )
        assertTrue(recreatedCoordinator.quarantined)
        assertEquals(MemberSessionStatus.Unavailable, recreatedCoordinator.status)
        assertFalse(recreatedCoordinator.canRequestData())
        assertEquals(null, recreatedCoordinator.sessionForDataRequest(recreatedGeneration))
    }

    @Test
    fun expiredCredentialsClearOnRestoreAndExpiryEvent() {
        var clock = now
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { clock })
        val shortLived = MemberSession("jwt-short", 42L, "member", now + 10)
        controller.rememberVerified(shortLived)

        clock = now + 10
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())

        clock = now
        controller.rememberVerified(session)
        assertTrue(controller.onExpired(session))
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
    }

    @Test
    fun logoutRemovalAndAccountSwitchClearHeldSessionAndQuarantine() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })

        controller.rememberVerified(session)
        controller.onLogout()
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())

        controller.rememberVerified(session)
        controller.onAccountSwitch()
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())

        controller.rememberVerified(session)
        assertTrue(controller.onSectionRejected(session))
        controller.onLogout()
        controller.rememberVerified(session)
        assertEquals(MemberSessionRestore.Verified(session), controller.restoreForRotation())
        assertFalse(controller.isQuarantined())
    }

    @Test
    fun processDeathSimulationDropsMemoryWhileRotationKeepsItAndQuarantine() {
        MemberSessionStateRegistry.resetForTests()
        val future = session.copy(
            expiresAtEpochSeconds = System.currentTimeMillis() / 1000L + 600L,
        )
        try {
            val first = MemberSessionStateRegistry.forProcess()
            first.rememberVerified(future)
            val rotated = MemberSessionStateRegistry.forProcess()
            assertSame(first, rotated)
            assertEquals(MemberSessionRestore.Verified(future), rotated.restoreForRotation())

            assertTrue(rotated.onSectionRejected(future))
            assertEquals(
                MemberSessionRestore.Quarantined(future),
                MemberSessionStateRegistry.forProcess().restoreForRotation(),
            )

            // Process death drops the singleton and its memory.
            MemberSessionStateRegistry.resetForTests()
            assertEquals(
                MemberSessionRestore.Absent,
                MemberSessionStateRegistry.forProcess().restoreForRotation(),
            )
        } finally {
            MemberSessionStateRegistry.resetForTests()
        }
    }

    @Test
    fun lateRejectionOrExpiryFromPreviousAccountOrCredentialDoesNotTouchNewSession() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(other)

        val oldAccount = MemberSession("jwt-b", 42L, "member", now + 600)
        val oldCredential = other.copy(jwt = "jwt-old-other")
        assertFalse(controller.onSectionRejected(oldAccount))
        assertFalse(controller.onSectionRejected(oldCredential))
        assertFalse(controller.onExpired(oldAccount))
        assertFalse(controller.onExpired(oldCredential))
        assertEquals(MemberSessionRestore.Verified(other), controller.restoreForRotation())

        assertTrue(controller.onSectionRejected(other))
        assertEquals(MemberSessionRestore.Quarantined(other), controller.restoreForRotation())
    }

    @Test
    fun saveFailurePersistenceAndPresenceSurviveRotationAndQuarantine() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(
            session,
            persistence = MemberMemoryPersistence.SaveFailed,
            presence = MemberCredentialPresence.Present,
        )
        assertEquals(
            MemberSessionRestore.Verified(
                session,
                persistence = MemberMemoryPersistence.SaveFailed,
                presence = MemberCredentialPresence.Present,
            ),
            controller.restoreForRotation(),
        )
        assertTrue(controller.onSectionRejected(session))
        assertEquals(
            MemberSessionRestore.Quarantined(session, MemberCredentialPresence.Present),
            controller.restoreForRotation(),
        )
        controller.clear()
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
    }

    @Test
    fun optedOutPersistenceRestoresAcrossRotationAndClearResetsMetadata() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(session, persistence = MemberMemoryPersistence.OptedOut)
        assertEquals(
            MemberSessionRestore.Verified(
                session,
                persistence = MemberMemoryPersistence.OptedOut,
                presence = MemberCredentialPresence.Absent,
            ),
            controller.restoreForRotation(),
        )

        controller.onAccountSwitch()
        controller.rememberVerified(
            session,
            persistence = MemberMemoryPersistence.SaveFailed,
            presence = MemberCredentialPresence.Present,
        )
        controller.onLogout()
        controller.rememberVerified(session)
        assertEquals(
            MemberSessionRestore.Verified(
                session,
                persistence = MemberMemoryPersistence.SessionOnly,
                presence = MemberCredentialPresence.Absent,
            ),
            controller.restoreForRotation(),
        )
    }

    @Test
    fun quarantinedSessionThatExpiresBeforeRotationIsDroppedInsteadOfRestored() {
        var clock = now
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { clock })
        val shortLived = MemberSession("jwt-short", 42L, "member", now + 10)
        controller.rememberVerified(shortLived)
        assertTrue(controller.onSectionRejected(shortLived))
        assertTrue(controller.isQuarantined())

        clock = now + 10
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
        assertFalse(controller.isQuarantined())
        assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
    }

    @Test
    fun rememberVerifiedRejectsExpiredOrInvalidCandidateAndClearsHeldSession() {
        val controller = MemberSessionStateController(MemberSessionMemory(), nowEpochSeconds = { now })
        controller.rememberVerified(session)
        assertTrue(controller.onSectionRejected(session))

        listOf(
            session.copy(jwt = ""),
            session.copy(userId = 0L),
            session.copy(expiresAtEpochSeconds = 0L),
            session.copy(expiresAtEpochSeconds = now),
            session.copy(expiresAtEpochSeconds = -1L),
        ).forEach { bad ->
            controller.rememberVerified(session)
            assertTrue(controller.onSectionRejected(session))
            controller.rememberVerified(bad)
            assertEquals(MemberSessionRestore.Absent, controller.restoreForRotation())
            assertFalse(controller.isQuarantined())
        }
    }
}
