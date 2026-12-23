package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberHubModelTest {
    private fun build(
        signedIn: Boolean = true,
        verified: Boolean = true,
        sessionStatus: MemberSessionStatus =
            if (signedIn && verified) MemberSessionStatus.Verified else MemberSessionStatus.SignedOut,
        activityLoading: Boolean = false,
        activityError: String? = null,
        activityCount: Int = 0,
        listsLoading: Boolean = false,
        listsError: String? = null,
        listsCount: Int = 0,
        offline: Boolean = false,
        challenge: Boolean = false,
    ): MemberHubModel = buildMemberHubModel(
        signedIn = signedIn,
        verified = verified,
        sessionStatus = sessionStatus,
        activityLoading = activityLoading,
        activityError = activityError,
        activityCount = activityCount,
        listsLoading = listsLoading,
        listsError = listsError,
        listsCount = listsCount,
        offline = offline,
        challenge = challenge,
    )

    @Test
    fun signedOutModelHasOnlySignedOutSectionsAndNoCounts() {
        val model = build(signedIn = false, verified = false, activityCount = 5, listsCount = 3)

        assertFalse(model.identityVerified)
        assertEquals(MemberHubSection.entries.toSet(), model.sections.keys)
        model.sections.values.forEach { state ->
            assertEquals(MemberSectionLoadState.SignedOut, state.state)
            assertEquals(sectionSourceLabel(state.section), state.sourceLabel)
            assertNull(state.errorMessage)
            assertFalse(state.canRetry)
            assertNull(state.count)
        }
    }

    @Test
    fun verifyingSessionKeepsPrivateSectionsLoadingAndNotReady() {
        listOf(MemberSessionStatus.Restoring, MemberSessionStatus.Verifying).forEach { status ->
            val model = build(
                signedIn = true,
                verified = false,
                sessionStatus = status,
                activityCount = 5,
                listsCount = 3,
            )

            assertFalse(model.identityVerified)
            model.sections.values.forEach { state ->
                assertEquals(MemberSectionLoadState.Loading, state.state)
                assertNull(state.count)
                assertFalse(state.canRetry)
                assertNotEqualsState(MemberSectionLoadState.Ready, state.state)
                assertFalse(sectionCanRequest(state.section, signedIn = true, verified = false))
            }
        }
    }

    @Test
    fun unverifiedSessionSuppressesPrivateSectionsWithoutFabricatingCounts() {
        listOf(
            MemberSessionStatus.ExpiredOrRevoked,
            MemberSessionStatus.RateLimited,
            MemberSessionStatus.Unavailable,
        ).forEach { status ->
            val model = build(
                signedIn = true,
                verified = false,
                sessionStatus = status,
                activityCount = 4,
                listsCount = 2,
            )

            assertFalse(model.identityVerified)
            model.sections.values.forEach { state ->
                assertEquals(MemberSectionLoadState.Unverified, state.state)
                assertNull(state.count)
                assertFalse(state.canRetry)
                assertNotNull(state.errorMessage)
                assertFalse(sectionCanRequest(state.section, signedIn = true, verified = false))
            }
        }
    }

    @Test
    fun verifiedModelReportsReadySectionsAndKnownCountsOnly() {
        val model = build(activityCount = 3, listsCount = 2)

        assertTrue(model.identityVerified)
        assertEquals(MemberSectionLoadState.Ready, model.sections.getValue(MemberHubSection.Identity).state)
        assertNull(model.sections.getValue(MemberHubSection.Identity).count)

        val activity = model.sections.getValue(MemberHubSection.Activity)
        assertEquals(MemberSectionLoadState.Ready, activity.state)
        assertEquals(3, activity.count)

        val collections = model.sections.getValue(MemberHubSection.Collections)
        assertEquals(MemberSectionLoadState.Ready, collections.state)
        assertEquals(2, collections.count)

        listOf(MemberHubSection.Following, MemberHubSection.WebTools).forEach { section ->
            val state = model.sections.getValue(section)
            assertEquals(MemberSectionLoadState.Ready, state.state)
            assertNull(state.count)
            assertFalse(state.canRetry)
        }
        model.sections.values.forEach { assertFalse(it.canRetry) }
    }

    @Test
    fun emptySectionsAreIndependentFromReadySections() {
        val activityEmpty = build(activityCount = 0, listsCount = 4)
        assertEquals(
            MemberSectionLoadState.Empty,
            activityEmpty.sections.getValue(MemberHubSection.Activity).state,
        )
        assertEquals(0, activityEmpty.sections.getValue(MemberHubSection.Activity).count)
        assertEquals(
            MemberSectionLoadState.Ready,
            activityEmpty.sections.getValue(MemberHubSection.Collections).state,
        )
        assertEquals(4, activityEmpty.sections.getValue(MemberHubSection.Collections).count)

        val collectionsEmpty = build(activityCount = 6, listsCount = 0)
        assertEquals(
            MemberSectionLoadState.Ready,
            collectionsEmpty.sections.getValue(MemberHubSection.Activity).state,
        )
        assertEquals(6, collectionsEmpty.sections.getValue(MemberHubSection.Activity).count)
        assertEquals(
            MemberSectionLoadState.Empty,
            collectionsEmpty.sections.getValue(MemberHubSection.Collections).state,
        )
        assertEquals(0, collectionsEmpty.sections.getValue(MemberHubSection.Collections).count)
    }

    @Test
    fun activityFailureIsIndependentAndRetryableOnlyForActivity() {
        val model = build(
            activityError = "Could not read activity feed.",
            activityCount = 5,
            listsCount = 2,
        )

        val activity = model.sections.getValue(MemberHubSection.Activity)
        assertEquals(MemberSectionLoadState.Failed, activity.state)
        assertEquals("Could not read activity feed.", activity.errorMessage)
        assertTrue(activity.canRetry)
        assertNull(activity.count)

        val collections = model.sections.getValue(MemberHubSection.Collections)
        assertEquals(MemberSectionLoadState.Ready, collections.state)
        assertEquals(2, collections.count)

        assertEquals(listOf(MemberHubSection.Activity), retrySection(MemberHubSection.Activity))
        assertEquals(listOf(MemberHubSection.Collections), retrySection(MemberHubSection.Collections))
        assertEquals(listOf(MemberHubSection.Identity), retrySection(MemberHubSection.Identity))
        assertTrue(retrySection(MemberHubSection.Following).isEmpty())
        assertTrue(retrySection(MemberHubSection.WebTools).isEmpty())
    }

    @Test
    fun listsFailureAndLoadingKeepActivityIndependentAndCountsUnfabricated() {
        val listsFailed = build(
            activityLoading = true,
            activityCount = 9,
            listsError = "Could not read website lists.",
            listsCount = 3,
        )
        val activityLoading = listsFailed.sections.getValue(MemberHubSection.Activity)
        assertEquals(MemberSectionLoadState.Loading, activityLoading.state)
        assertNull(activityLoading.count)
        assertFalse(activityLoading.canRetry)

        val collectionsFailed = listsFailed.sections.getValue(MemberHubSection.Collections)
        assertEquals(MemberSectionLoadState.Failed, collectionsFailed.state)
        assertEquals("Could not read website lists.", collectionsFailed.errorMessage)
        assertTrue(collectionsFailed.canRetry)
        assertNull(collectionsFailed.count)

        val activityFailed = build(
            activityError = "Could not read activity feed.",
            activityCount = 2,
            listsLoading = true,
            listsCount = 8,
        )
        assertNull(activityFailed.sections.getValue(MemberHubSection.Activity).count)
        assertEquals(
            MemberSectionLoadState.Loading,
            activityFailed.sections.getValue(MemberHubSection.Collections).state,
        )
        assertNull(activityFailed.sections.getValue(MemberHubSection.Collections).count)
    }

    @Test
    fun verifiedOfflineKeepsIdentityReadyAndPausesOtherSections() {
        val model = build(offline = true, activityCount = 5, listsCount = 2)

        assertTrue(model.identityVerified)
        val identity = model.sections.getValue(MemberHubSection.Identity)
        assertEquals(MemberSectionLoadState.Ready, identity.state)
        assertNull(identity.count)

        listOf(
            MemberHubSection.Activity,
            MemberHubSection.Collections,
            MemberHubSection.Following,
            MemberHubSection.WebTools,
        ).forEach { section ->
            val state = model.sections.getValue(section)
            assertEquals(MemberSectionLoadState.Paused, state.state)
            assertNotNull(state.errorMessage)
            assertFalse(state.canRetry)
            assertNull(state.count)
        }
        model.sections.values.forEach { section ->
            assertFalse(sectionCanRequest(section.section, true, true, offline = true))
        }
    }

    @Test
    fun challengePausesNativeSectionsAndDisablesNativeRequests() {
        val model = build(challenge = true, activityCount = 5, listsCount = 2)

        assertEquals(MemberSectionLoadState.Ready, model.sections.getValue(MemberHubSection.Identity).state)
        listOf(MemberHubSection.Activity, MemberHubSection.Collections).forEach { section ->
            val state = model.sections.getValue(section)
            assertEquals(MemberSectionLoadState.Paused, state.state)
            assertNotNull(state.errorMessage)
            assertFalse(state.canRetry)
            assertNull(state.count)
        }
        listOf(MemberHubSection.Following, MemberHubSection.WebTools).forEach { section ->
            val state = model.sections.getValue(section)
            assertEquals(MemberSectionLoadState.Ready, state.state)
            assertNull(state.count)
        }
        model.sections.values.forEach { section ->
            assertFalse(sectionCanRequest(section.section, true, true, challenge = true))
        }

        val unverifiedChallenge = build(
            verified = false,
            sessionStatus = MemberSessionStatus.ChallengeRequired,
            activityCount = 3,
            listsCount = 1,
        )
        assertFalse(unverifiedChallenge.identityVerified)
        unverifiedChallenge.sections.values.forEach { state ->
            assertEquals(MemberSectionLoadState.Paused, state.state)
            assertNull(state.count)
            assertFalse(state.canRetry)
        }
    }

    @Test
    fun sectionSourceLabelsDistinguishNativeFromWebsite() {
        listOf(
            MemberHubSection.Identity,
            MemberHubSection.Activity,
            MemberHubSection.Collections,
        ).forEach { section ->
            val label = sectionSourceLabel(section)
            assertTrue(label.isNotBlank())
            assertTrue(label.contains("Native"))
            assertFalse(label.contains("Website"))
        }
        listOf(MemberHubSection.Following, MemberHubSection.WebTools).forEach { section ->
            val label = sectionSourceLabel(section)
            assertTrue(label.isNotBlank())
            assertTrue(label.contains("Website"))
            assertFalse(label.contains("Native"))
        }
    }

    @Test
    fun sectionCanRequestRequiresVerifiedOnlineAccountAndNativeSection() {
        listOf(
            MemberHubSection.Identity,
            MemberHubSection.Activity,
            MemberHubSection.Collections,
        ).forEach { section ->
            assertTrue(sectionCanRequest(section, signedIn = true, verified = true))
            assertFalse(sectionCanRequest(section, signedIn = false, verified = true))
            assertFalse(sectionCanRequest(section, signedIn = true, verified = false))
            assertFalse(sectionCanRequest(section, signedIn = true, verified = true, offline = true))
            assertFalse(sectionCanRequest(section, signedIn = true, verified = true, challenge = true))
        }
        listOf(MemberHubSection.Following, MemberHubSection.WebTools).forEach { section ->
            assertFalse(sectionCanRequest(section, signedIn = true, verified = true))
        }
    }

    @Test
    fun localLibraryIsNotAMemberHubSectionAndIsNeverAffectedBySignedOutState() {
        assertEquals(
            setOf(
                MemberHubSection.Identity,
                MemberHubSection.Activity,
                MemberHubSection.Collections,
                MemberHubSection.Following,
                MemberHubSection.WebTools,
            ),
            MemberHubSection.entries.toSet(),
        )
        assertTrue(MemberHubSection.entries.none { it.name.contains("Library", ignoreCase = true) })

        val signedOut = build(signedIn = false, verified = false)
        assertEquals(5, signedOut.sections.size)
        assertFalse(signedOut.sections.keys.any { it.name.contains("Library", ignoreCase = true) })
    }

    private fun assertNotEqualsState(unexpected: MemberSectionLoadState, actual: MemberSectionLoadState) {
        assertTrue("Expected state other than $unexpected", actual != unexpected)
    }
}
