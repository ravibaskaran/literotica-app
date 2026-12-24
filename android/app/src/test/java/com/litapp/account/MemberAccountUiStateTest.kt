package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberAccountUiStateTest {

    @Test
    fun verifiedSessionAlwaysShowsHub() {
        MemberCredentialPresence.entries.forEach { presence ->
            assertEquals(
                AccountScreenSurface.VerifiedHub,
                accountScreenSurface(
                    hasSession = true,
                    status = MemberSessionStatus.Verified,
                    presence = presence,
                    canShowCredentialForm = true,
                ),
            )
        }
    }

    @Test
    fun checkingSavedSessionNeverFlashesFormOrGuest() {
        assertEquals(
            AccountScreenSurface.Checking,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Checking,
                canShowCredentialForm = true,
            ),
        )
        assertEquals(
            AccountScreenSurface.Checking,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.Restoring,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = false,
            ),
        )
        assertEquals(
            AccountScreenSurface.Checking,
            accountScreenSurface(
                hasSession = true,
                status = MemberSessionStatus.Verifying,
                presence = MemberCredentialPresence.Present,
                canShowCredentialForm = true,
            ),
        )
    }

    @Test
    fun guestWithoutCredentialShowsUnavailableGuest() {
        assertEquals(
            AccountScreenSurface.GuestNoCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = false,
            ),
        )
        assertEquals(
            AccountScreenSurface.GuestNoCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.IdentityLocked,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = false,
            ),
        )
        assertEquals(
            AccountScreenSurface.GuestNoCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.Unavailable,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = false,
            ),
        )
    }

    @Test
    fun savedCredentialPresentOrReadFailedShowsLocked() {
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Present,
                canShowCredentialForm = false,
            ),
        )
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.Unavailable,
                presence = MemberCredentialPresence.ReadFailed,
                canShowCredentialForm = false,
            ),
        )
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(
                hasSession = true,
                status = MemberSessionStatus.IdentityLocked,
                presence = MemberCredentialPresence.Present,
                canShowCredentialForm = false,
            ),
        )
    }

    @Test
    fun unverifiedSessionStaysDistinctFromGuestAndLocked() {
        listOf(
            MemberSessionStatus.Unavailable,
            MemberSessionStatus.ChallengeRequired,
            MemberSessionStatus.RateLimited,
            MemberSessionStatus.ExpiredOrRevoked,
        ).forEach { status ->
            assertEquals(
                AccountScreenSurface.UnverifiedSession,
                accountScreenSurface(
                    hasSession = true,
                    status = status,
                    presence = MemberCredentialPresence.Present,
                    canShowCredentialForm = false,
                ),
            )
        }
    }

    @Test
    fun readFailedCredentialStaysLockedEvenWhenSignInFormIsAvailable() {
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.ReadFailed,
                canShowCredentialForm = true,
            ),
        )
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Present,
                canShowCredentialForm = true,
            ),
        )
    }

    @Test
    fun permanentReadFailuresDoNotOfferFutileRetry() {
        listOf(VaultFailureReason.KeyMissing, VaultFailureReason.CorruptRecord).forEach { reason ->
            assertEquals(
                AccountRetryAction.None,
                accountRetryAction(
                    hasSession = false,
                    status = MemberSessionStatus.SignedOut,
                    presence = MemberCredentialPresence.ReadFailed,
                    canVerifySession = false,
                    failureReason = reason,
                ),
            )
        }
        assertEquals(
            AccountRetryAction.ReadSavedLogin,
            accountRetryAction(
                hasSession = false,
                status = MemberSessionStatus.Unavailable,
                presence = MemberCredentialPresence.ReadFailed,
                canVerifySession = false,
                failureReason = VaultFailureReason.StorageInaccessible,
            ),
        )
    }

    @Test
    fun lockedBodyDoesNotClaimASavedLoginWhenAbsent() {
        val body = lockedSavedLoginBody(MemberCredentialPresence.Absent, null)
        assertFalse(body.contains("saved login is still"))
        assertTrue(body.contains("no saved login remains"))
    }

    @Test
    fun expiredSignedOutSessionHasDistinctSurfaceWithoutPrivateContent() {
        assertEquals(
            AccountScreenSurface.ExpiredSignedOut,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.ExpiredOrRevoked,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = false,
            ),
        )
        // With a saved credential still present, locked removal remains available instead.
        assertEquals(
            AccountScreenSurface.LockedSavedCredential,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.ExpiredOrRevoked,
                presence = MemberCredentialPresence.Present,
                canShowCredentialForm = false,
            ),
        )
    }

    @Test
    fun credentialFormOnlyAppearsWhenAllowedAndNoSessionIsChecking() {
        assertEquals(
            AccountScreenSurface.SignInForm,
            accountScreenSurface(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Absent,
                canShowCredentialForm = true,
            ),
        )
    }

    @Test
    fun guestAndLockedCopyStayConciseAndDistinguishReadFailureFromAbsent() {
        assertEquals("Sign-in isn't available in this version.", SIGN_IN_UNAVAILABLE_HEADLINE)
        assertFalse(guestNoCredentialBody().contains("contract"))
        assertFalse(guestNoCredentialBody().contains("verifier"))

        assertEquals(
            "Saved login couldn't be verified",
            lockedSavedLoginHeadline(MemberCredentialPresence.Present),
        )
        assertEquals(
            "Saved login couldn't be read",
            lockedSavedLoginHeadline(MemberCredentialPresence.ReadFailed),
        )

        val storageBody = lockedSavedLoginBody(
            MemberCredentialPresence.ReadFailed,
            VaultFailureReason.StorageInaccessible,
        )
        val recordBody = lockedSavedLoginBody(
            MemberCredentialPresence.ReadFailed,
            VaultFailureReason.CorruptRecord,
        )
        assertEquals(
            credentialReadFailureMessage(VaultFailureReason.StorageInaccessible),
            storageBody,
        )
        assertEquals(credentialReadFailureMessage(VaultFailureReason.CorruptRecord), recordBody)
        assertFalse(storageBody == recordBody)
        assertTrue(storageBody.contains("not erased"))
        assertFalse(storageBody.contains("removed"))
        assertTrue(recordBody.contains("removed"))
        assertFalse(recordBody.contains("not erased"))

        val presentBody = lockedSavedLoginBody(MemberCredentialPresence.Present, null)
        assertTrue(presentBody.contains("couldn't be verified"))
        assertFalse(presentBody.contains("contract"))
        assertFalse(presentBody.contains("verifier"))
    }

    @Test
    fun retryOnlyOfferedWhenItCanChangeTheOutcome() {
        assertEquals(
            AccountRetryAction.ReadSavedLogin,
            accountRetryAction(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.ReadFailed,
                canVerifySession = false,
            ),
        )
        assertEquals(
            AccountRetryAction.None,
            accountRetryAction(
                hasSession = false,
                status = MemberSessionStatus.SignedOut,
                presence = MemberCredentialPresence.Present,
                canVerifySession = true,
            ),
        )
        assertEquals(
            AccountRetryAction.None,
            accountRetryAction(
                hasSession = true,
                status = MemberSessionStatus.Unavailable,
                presence = MemberCredentialPresence.Present,
                canVerifySession = false,
            ),
        )
        assertEquals(
            AccountRetryAction.VerifySession,
            accountRetryAction(
                hasSession = true,
                status = MemberSessionStatus.Unavailable,
                presence = MemberCredentialPresence.Present,
                canVerifySession = true,
            ),
        )
        assertEquals(
            AccountRetryAction.None,
            accountRetryAction(
                hasSession = true,
                status = MemberSessionStatus.IdentityLocked,
                presence = MemberCredentialPresence.Present,
                canVerifySession = true,
            ),
        )
    }

    @Test
    fun challengeCompletionReturnsToCredentialEntryNeverVaultRestore() {
        assertEquals(
            ChallengeCompletionAction.ReturnToCredentialEntry,
            challengeCompletionAction(canShowCredentialForm = true, hasSession = false),
        )
        assertEquals(
            ChallengeCompletionAction.RetryOriginalSession,
            challengeCompletionAction(canShowCredentialForm = false, hasSession = true),
        )
        assertEquals(
            ChallengeCompletionAction.RetryOriginalSession,
            challengeCompletionAction(canShowCredentialForm = true, hasSession = true),
        )
        assertEquals(
            ChallengeCompletionAction.None,
            challengeCompletionAction(canShowCredentialForm = false, hasSession = false),
        )
    }

    @Test
    fun removalOfferedOnlyWhenCredentialExistsAndNoRetryIsPending() {
        assertTrue(
            shouldOfferSavedLoginRemoval(MemberCredentialPresence.Present, vaultClearPending = false),
        )
        assertTrue(
            shouldOfferSavedLoginRemoval(MemberCredentialPresence.ReadFailed, vaultClearPending = false),
        )
        assertFalse(
            shouldOfferSavedLoginRemoval(MemberCredentialPresence.Present, vaultClearPending = true),
        )
        assertFalse(
            shouldOfferSavedLoginRemoval(MemberCredentialPresence.Absent, vaultClearPending = false),
        )
        assertFalse(
            shouldOfferSavedLoginRemoval(MemberCredentialPresence.Checking, vaultClearPending = false),
        )
        assertTrue(shouldOfferVaultClearRetry(vaultClearPending = true))
        assertFalse(shouldOfferVaultClearRetry(vaultClearPending = false))
    }

    @Test
    fun removalConfirmationAppearsOnlyForSavedCredentialAndClaimsDeviceOnlyScope() {
        assertNull(savedLoginRemovalConfirmation(MemberCredentialPresence.Absent))
        assertNull(savedLoginRemovalConfirmation(MemberCredentialPresence.Checking))

        listOf(MemberCredentialPresence.Present, MemberCredentialPresence.ReadFailed).forEach { presence ->
            val confirmation = savedLoginRemovalConfirmation(presence)
            assertNotNull(confirmation)
            confirmation!!
            assertEquals("Remove saved login from this device", confirmation.buttonLabel)
            assertEquals("Remove saved login?", confirmation.dialogTitle)
            assertEquals("Remove", confirmation.confirmLabel)
            assertEquals("Cancel", confirmation.dismissLabel)
            listOf(confirmation.helperText, confirmation.dialogMessage).forEach { copy ->
                assertTrue(copy.contains("this device"))
                assertTrue(copy.contains("does not sign"))
                assertTrue(copy.contains("Local Library"))
                assertFalse(copy.contains("Signed out on the site"))
                assertFalse(copy.contains("server"))
                assertFalse(copy.contains("Literotica"))
            }
        }
    }

    @Test
    fun listsAndCollectionsResolveToTheSameSectionAndDetail() {
        assertEquals(AccountSection.Collections, normalizeAccountSection(AccountSection.Lists))
        assertEquals(AccountSection.Collections, normalizeAccountSection(AccountSection.Collections))
        assertEquals(AccountSection.Activity, normalizeAccountSection(AccountSection.Activity))

        assertEquals(
            AccountSection.Collections,
            accountSectionForRoute(PendingMemberRoute(AccountSection.Lists)),
        )
        assertEquals(
            AccountSection.Collections,
            accountSectionForRoute(PendingMemberRoute(AccountSection.Collections, listId = 7)),
        )

        assertTrue(isMemberListDetail(AccountSection.Collections, hasSelectedList = true))
        assertTrue(isMemberListDetail(AccountSection.Lists, hasSelectedList = true))
        assertFalse(isMemberListDetail(AccountSection.Home, hasSelectedList = true))
        assertFalse(isMemberListDetail(AccountSection.Collections, hasSelectedList = false))
    }

    @Test
    fun resumedRouteKeepsListIdUntilIndexLoadsThenClearsIfMissing() {
        assertEquals(
            7,
            resumedRouteListId(PendingMemberRoute(AccountSection.Collections, listId = 7)),
        )
        assertEquals(
            9,
            resumedRouteListId(PendingMemberRoute(AccountSection.Lists, listId = 9)),
        )
        assertNull(resumedRouteListId(PendingMemberRoute(AccountSection.Home, listId = 7)))
        assertNull(resumedRouteListId(null))

        assertEquals(7, resolveResumedListId(7, setOf(7), listsLoaded = true))
        assertEquals(7, resolveResumedListId(7, emptySet(), listsLoaded = false))
        assertNull(resolveResumedListId(7, emptySet(), listsLoaded = true))
        assertNull(resolveResumedListId(null, setOf(7), listsLoaded = true))
    }

    @Test
    fun collectionShortcutDistinguishesLoadingAndFailureFromMissingRow() {
        val favorite = classifyMemberList(1, "favorite-stories", "story", 0)
        val native = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = favorite,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertTrue(native.useNativeRead)
        assertEquals(favorite.explanation, native.subtitle)
        assertEquals("Native read-only · website list", native.sourceLabel)

        val unsupported = collectionShortcutPresentation(
            title = "Other media",
            info = classifyMemberList(2, "gallery", "image", 0),
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertFalse(unsupported.useNativeRead)
        assertEquals("Website", unsupported.sourceLabel)

        val failed = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = true,
        )
        assertFalse(failed.useNativeRead)
        assertTrue(failed.subtitle.contains("couldn't load"))
        assertFalse(failed.subtitle.contains("was not returned"))

        val loading = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = false,
            listsLoading = true,
            listsFailed = false,
        )
        assertFalse(loading.useNativeRead)
        assertTrue(loading.subtitle.contains("Loading"))
        assertFalse(loading.subtitle.contains("was not returned"))

        val notLoaded = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = false,
            listsLoading = false,
            listsFailed = false,
        )
        assertFalse(notLoaded.useNativeRead)
        assertFalse(notLoaded.subtitle.contains("was not returned"))

        val missing = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertFalse(missing.useNativeRead)
        assertTrue(missing.subtitle.contains("was not returned"))
        assertEquals("Website", missing.sourceLabel)
    }
}
