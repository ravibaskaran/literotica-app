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

    @Test
    fun guestAndExpiredCopyStayShortWithoutGenericControlPanelOrBrowserCta() {
        val guest = guestNoCredentialBody()
        assertTrue(guest.contains("Reading"))
        assertTrue(guest.contains("local Library"))
        listOf("browser", "website", "control panel", "contract", "verifier").forEach { word ->
            assertFalse("Guest copy mentions $word", guest.contains(word, ignoreCase = true))
        }

        val expired = expiredSignedOutBody(canSignIn = true)
        assertTrue(expired.contains("session has ended"))
        assertTrue(expired.contains("Sign in again"))
        assertTrue(expired.contains("local Library"))
        listOf("browser", "website", "control panel").forEach { word ->
            assertFalse("Expired copy mentions $word", expired.contains(word, ignoreCase = true))
        }

        val expiredUnavailable = expiredSignedOutBody(canSignIn = false)
        assertTrue(expiredUnavailable.contains("session has ended"))
        assertTrue(expiredUnavailable.contains("local Library"))
        assertFalse(expiredUnavailable.contains("Sign in again"))
        assertFalse(expiredUnavailable.contains("browser", ignoreCase = true))
    }

    @Test
    fun signInValidationRequiresUsernameThenPasswordWithClearCopy() {
        assertEquals(MemberSignInFieldError.UsernameRequired, memberSignInValidation("", "pw"))
        assertEquals(MemberSignInFieldError.UsernameRequired, memberSignInValidation("   ", "pw"))
        assertEquals(MemberSignInFieldError.PasswordRequired, memberSignInValidation("user", ""))
        assertEquals(MemberSignInFieldError.PasswordRequired, memberSignInValidation("user", "   "))
        assertNull(memberSignInValidation("user", "secret"))

        assertEquals(
            "Enter your Literotica username or email.",
            memberSignInValidationMessage(MemberSignInFieldError.UsernameRequired),
        )
        assertEquals("Enter your password.", memberSignInValidationMessage(MemberSignInFieldError.PasswordRequired))
        MemberSignInFieldError.entries.forEach { error ->
            val message = memberSignInValidationMessage(error)
            assertTrue(message.isNotBlank())
            assertFalse(message.contains("control panel", ignoreCase = true))
            assertFalse(message.contains("browser", ignoreCase = true))
        }
    }

    @Test
    fun rememberOptionIsOfferedOnlyForExplicitPersistentOptIn() {
        assertFalse(shouldOfferRememberOption(NativeAuthMode.SessionOnly, persistenceOptInRequired = true))
        assertFalse(shouldOfferRememberOption(NativeAuthMode.SessionOnly, persistenceOptInRequired = false))
        assertFalse(shouldOfferRememberOption(NativeAuthMode.Unavailable, persistenceOptInRequired = true))
        assertTrue(shouldOfferRememberOption(NativeAuthMode.Persistent, persistenceOptInRequired = true))
        assertFalse(shouldOfferRememberOption(NativeAuthMode.Persistent, persistenceOptInRequired = false))
    }

    @Test
    fun signedInStatusIsNeutralAndDistinguishesLocalFromWebsiteData() {
        assertEquals("Signed in", signedInStatusLabel())
        assertFalse(signedInStatusLabel().contains("as ", ignoreCase = true))

        val sessionOnly = signedInSourceNote(NativeAuthMode.SessionOnly, savedForCurrentAccount = false)
        assertTrue(sessionOnly.contains("App session only"))
        assertTrue(sessionOnly.contains("not saved on this device"))
        assertTrue(sessionOnly.contains("Website sign-in stays separate"))
        assertFalse(sessionOnly.contains("Saved login on this device"))

        val saved = signedInSourceNote(NativeAuthMode.Persistent, savedForCurrentAccount = true)
        assertTrue(saved.contains("Saved login on this device"))
        assertTrue(saved.contains("Website sign-in stays separate"))

        val notSaved = signedInSourceNote(NativeAuthMode.Persistent, savedForCurrentAccount = false)
        assertTrue(notSaved.contains("Login not saved for this account on this device"))
        assertFalse(notSaved.contains("Saved login on this device"))

        val signOutNote = signedInSignOutNote()
        assertTrue(signOutNote.contains("immediately"))
        assertTrue(signOutNote.contains("Local Library"))
        assertTrue(signOutNote.contains("Website sign-out"))
        assertTrue(signOutNote.contains("separately"))
        assertTrue(signOutNote.contains("may not complete"))
        assertFalse(signOutNote.contains("server"))
    }

    @Test
    fun authRecoverySeparatesBadCredentialsOfflineTimeoutChallengeDenialAndExpiry() {
        val bad = memberAuthRecovery(
            authError = "Invalid username or password.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.SignedOut,
            hasSession = false,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.BadCredentials, bad.kind)
        assertEquals("Sign-in failed", bad.title)
        assertFalse(bad.canRetry)
        assertTrue(bad.requiresReEntry)
        assertFalse(bad.isChallenge)
        assertTrue(bad.message.contains("Re-enter"))

        val rejectedFreshSignIn = memberAuthRecovery(
            authError = "Sign in required or session expired.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.SignedOut,
            hasSession = false,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.BadCredentials, rejectedFreshSignIn.kind)
        assertTrue(rejectedFreshSignIn.requiresReEntry)

        val offline = memberAuthRecovery(
            authError = "Could not reach Literotica. Check your connection and retry.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.Unavailable,
            hasSession = true,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.Offline, offline.kind)
        assertEquals("Offline", offline.title)
        assertTrue(offline.canRetry)

        val timeout = memberAuthRecovery(
            authError = "The request timed out.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.Unavailable,
            hasSession = false,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.Timeout, timeout.kind)
        assertEquals("Sign-in timed out", timeout.title)
        assertTrue(timeout.canRetry)
        assertTrue(timeout.requiresReEntry)

        val challenge = memberAuthRecovery(
            authError = "Cloudflare verification required.",
            challengeUrl = "https://www.literotica.com/",
            sessionStatus = MemberSessionStatus.SignedOut,
            hasSession = false,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.ManualChallenge, challenge.kind)
        assertEquals("Verification required", challenge.title)
        assertTrue(challenge.isChallenge)
        assertFalse(challenge.canRetry)
        assertTrue(challenge.requiresReEntry)

        val denial = memberAuthRecovery(
            authError = "Access denied for this section. Private views stay locked; sign in again to retry.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.Unavailable,
            hasSession = true,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.SectionDenied, denial.kind)
        assertEquals("Access denied", denial.title)
        assertFalse(denial.canRetry)
        assertTrue(denial.requiresReEntry)

        val expired = memberAuthRecovery(
            authError = null,
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.ExpiredOrRevoked,
            hasSession = false,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.ExpiredSession, expired.kind)
        assertEquals("Session expired", expired.title)
        assertFalse(expired.canRetry)
        assertTrue(expired.requiresReEntry)

        val rateLimited = memberAuthRecovery(
            authError = "Too many requests. Please wait a moment and retry.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.RateLimited,
            hasSession = true,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.RateLimited, rateLimited.kind)
        assertTrue(rateLimited.canRetry)

        val none = memberAuthRecovery(
            authError = null,
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.SignedOut,
            hasSession = false,
            canShowCredentialForm = true,
        )
        assertEquals(MemberAuthRecoveryKind.None, none.kind)
        assertTrue(none.title.isBlank())
        assertTrue(none.message.isBlank())
        assertFalse(none.isChallenge)
    }

    @Test
    fun recoveryOffersSessionRetryOrExplicitReEntryWithoutLoops() {
        val offline = memberAuthRecovery(
            authError = "Could not reach Literotica. Check your connection and retry.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.Unavailable,
            hasSession = true,
            canShowCredentialForm = true,
        )
        val denial = memberAuthRecovery(
            authError = "Access denied for this section.",
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.Unavailable,
            hasSession = true,
            canShowCredentialForm = true,
        )
        val expired = memberAuthRecovery(
            authError = null,
            challengeUrl = null,
            sessionStatus = MemberSessionStatus.ExpiredOrRevoked,
            hasSession = true,
            canShowCredentialForm = true,
        )
        val challenge = memberAuthRecovery(
            authError = "Cloudflare verification required.",
            challengeUrl = "https://www.literotica.com/",
            sessionStatus = MemberSessionStatus.ChallengeRequired,
            hasSession = true,
            canShowCredentialForm = true,
        )

        assertTrue(shouldOfferSessionRetry(offline, AccountRetryAction.VerifySession, hasSession = true))
        assertFalse(shouldOfferSessionRetry(offline, AccountRetryAction.None, hasSession = true))
        assertFalse(shouldOfferSessionRetry(offline, AccountRetryAction.VerifySession, hasSession = false))
        assertFalse(shouldOfferSessionRetry(challenge, AccountRetryAction.VerifySession, hasSession = true))
        assertFalse(shouldOfferSessionRetry(denial, AccountRetryAction.VerifySession, hasSession = true))
        assertFalse(shouldOfferSessionRetry(expired, AccountRetryAction.VerifySession, hasSession = true))

        assertTrue(shouldOfferReEntry(denial, hasSession = true, canShowCredentialForm = true))
        assertTrue(shouldOfferReEntry(expired, hasSession = true, canShowCredentialForm = true))
        assertFalse(shouldOfferReEntry(denial, hasSession = true, canShowCredentialForm = false))
        assertFalse(shouldOfferReEntry(denial, hasSession = false, canShowCredentialForm = true))
        assertFalse(shouldOfferReEntry(offline, hasSession = true, canShowCredentialForm = true))
    }

    @Test
    fun collectionSortsStayLimitedToObservedOptions() {
        assertEquals(
            listOf(MemberListSort.DateAdded, MemberListSort.TitleAZ, MemberListSort.DatePublished),
            memberListAllowedSorts(MemberCollectionKind.FavoriteStories),
        )
        listOf(
            MemberCollectionKind.ReadLater,
            MemberCollectionKind.CustomStoryList,
            MemberCollectionKind.UnsupportedMedia,
            MemberCollectionKind.Unknown,
        ).forEach { kind ->
            assertEquals(listOf(MemberListSort.DateAdded), memberListAllowedSorts(kind))
        }
    }

    @Test
    fun mx03FollowingAndToolsShareOneWebsiteToolsSectionAndPrimaryTabsStayNative() {
        assertEquals(AccountSection.Tools, normalizeAccountSection(AccountSection.Following))
        assertEquals(
            AccountSection.Tools,
            accountSectionForRoute(PendingMemberRoute(AccountSection.Following)),
        )
        assertEquals("Website tools", accountSectionLabel(AccountSection.Following))
        assertEquals("Website tools", accountSectionLabel(AccountSection.Tools))
        assertEquals("Collections", accountSectionLabel(AccountSection.Collections))
        assertEquals("Collections", accountSectionLabel(AccountSection.Lists))

        val tabs = primaryAccountTabs()
        assertEquals(
            listOf(AccountSection.Home, AccountSection.Activity, AccountSection.Collections),
            tabs.map { it.section },
        )
        assertEquals(listOf("Home", "Activity", "Collections"), tabs.map { it.label })
        assertFalse(tabs.any { it.section == AccountSection.Following || it.section == AccountSection.Tools })

        assertEquals("Latest published stories", HOME_PREVIEW_HEADING)
        assertTrue(HOME_PREVIEW_HEADING.contains("published stories"))
        assertEquals("Continue reading", HOME_CONTINUE_HEADING)
        assertEquals("On this device", LOCAL_DEVICE_SOURCE_LABEL)
        assertTrue(WEBSITE_TOOLS_ENTRY_SUBTITLE.contains("Following"))
        assertTrue(WEBSITE_TOOLS_ENTRY_SUBTITLE.contains("literotica.com"))
        assertTrue(WEBSITE_TOOLS_ENTRY_SUBTITLE.contains("Website sign-in is separate"))
    }

    @Test
    fun mx03CollectionShortcutLaunchPolicyIsOneTapNativeAndFallsBackToBrowser() {
        val favoriteInfo = classifyMemberList(1, "favorite-stories", "story", 0)
        val unsupportedInfo = classifyMemberList(2, "favorite-stories", "audio", 0)
        val native = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = favoriteInfo,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertEquals(
            CollectionShortcutOpenMode.NativeList,
            collectionShortcutOpenMode(native, favoriteInfo, listsLoading = false, listsLoaded = true, listsFailed = false),
        )
        val loading = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = false,
            listsLoading = true,
            listsFailed = false,
        )
        assertEquals(
            CollectionShortcutOpenMode.PendingNativeShortcut,
            collectionShortcutOpenMode(loading, null, listsLoading = true, listsLoaded = false, listsFailed = false),
        )
        val notLoaded = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = false,
            listsLoading = false,
            listsFailed = false,
        )
        assertEquals(
            CollectionShortcutOpenMode.WebsiteFallback,
            collectionShortcutOpenMode(notLoaded, null, listsLoading = false, listsLoaded = false, listsFailed = false),
        )
        val restricted = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = false,
            listsLoading = false,
            listsFailed = false,
            listsRestricted = true,
        )
        assertFalse(restricted.useNativeRead)
        assertTrue(restricted.subtitle.contains("can't be loaded"))
        assertEquals(
            CollectionShortcutOpenMode.WebsiteFallback,
            collectionShortcutOpenMode(
                restricted, null, listsLoading = false, listsLoaded = false, listsFailed = false,
                listsRestricted = true,
            ),
        )
        val interrupted = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = false,
            listsLoading = false,
            listsFailed = false,
            listsInterrupted = true,
        )
        assertTrue(interrupted.subtitle.contains("interrupted"))
        assertEquals(
            CollectionShortcutOpenMode.WebsiteFallback,
            collectionShortcutOpenMode(
                interrupted, null, listsLoading = false, listsLoaded = false, listsFailed = false,
                listsInterrupted = true,
            ),
        )
        val failed = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = true,
        )
        assertEquals(
            CollectionShortcutOpenMode.WebsiteFallback,
            collectionShortcutOpenMode(failed, null, listsLoading = false, listsLoaded = true, listsFailed = true),
        )
        val missing = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = null,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertEquals(
            CollectionShortcutOpenMode.WebsiteFallback,
            collectionShortcutOpenMode(missing, null, listsLoading = false, listsLoaded = true, listsFailed = false),
        )
        val unsupported = collectionShortcutPresentation(
            title = "Favorite Stories",
            info = unsupportedInfo,
            listsLoaded = true,
            listsLoading = false,
            listsFailed = false,
        )
        assertEquals(
            CollectionShortcutOpenMode.WebsiteFallback,
            collectionShortcutOpenMode(unsupported, unsupportedInfo, listsLoading = false, listsLoaded = true, listsFailed = false),
        )
    }
}
