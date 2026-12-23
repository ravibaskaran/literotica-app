package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryActionPolicyTest {

    private fun context(
        hasPublicIdentity: Boolean = false,
        hasLocalText: Boolean = false,
        localPartialIncomplete: Boolean = false,
        isDownloaded: Boolean = false,
        allowDownload: DownloadEligibility = DownloadEligibility.Unknown,
        canDownloadNow: Boolean = false,
        offline: Boolean = false,
        hasAuthorId: Boolean = false,
        hasSeries: Boolean = false,
        isDeferredMedia: Boolean = false,
        canManageOnWebsite: Boolean = false,
        inReadingQueue: Boolean = false,
        inDeviceList: Boolean = false,
    ) = StoryActionContext(
        hasPublicIdentity = hasPublicIdentity,
        hasLocalText = hasLocalText,
        localPartialIncomplete = localPartialIncomplete,
        isDownloaded = isDownloaded,
        allowDownload = allowDownload,
        canDownloadNow = canDownloadNow,
        offline = offline,
        hasAuthorId = hasAuthorId,
        hasSeries = hasSeries,
        isDeferredMedia = isDeferredMedia,
        canManageOnWebsite = canManageOnWebsite,
        inReadingQueue = inReadingQueue,
        inDeviceList = inDeviceList,
    )

    private fun assertHidden(state: ActionState, reason: ActionReason) {
        assertFalse(state.visible)
        assertFalse(state.enabled)
        assertEquals(reason, state.reason)
    }

    private fun assertDisabled(state: ActionState, reason: ActionReason) {
        assertTrue(state.visible)
        assertFalse(state.enabled)
        assertEquals(reason, state.reason)
    }

    private fun assertEnabled(state: ActionState) {
        assertTrue(state.visible)
        assertTrue(state.enabled)
        assertNull(state.reason)
    }

    @Test
    fun missingPublicIdentityHidesPublicActions() {
        val states = storyActionPolicy(context())
        assertHidden(states.details, ActionReason.MissingPublicIdentity)
        assertHidden(states.share, ActionReason.MissingPublicIdentity)
        assertHidden(states.addToQueue, ActionReason.MissingPublicIdentity)
        assertHidden(states.removeFromQueue, ActionReason.MissingPublicIdentity)
        assertHidden(states.addToDeviceList, ActionReason.MissingPublicIdentity)
        assertHidden(states.removeFromDeviceList, ActionReason.MissingPublicIdentity)
        assertHidden(states.download, ActionReason.MissingPublicIdentity)
        assertHidden(states.openAuthor, ActionReason.MissingPublicIdentity)
        assertHidden(states.openSeries, ActionReason.MissingPublicIdentity)
        assertHidden(states.manageOnWebsite, ActionReason.MissingPublicIdentity)
        assertHidden(states.read, ActionReason.MissingPublicIdentity)
        assertTrue(availableActions(context()).isEmpty())
    }

    @Test
    fun identityEnablesDetailsShareAndWebsiteManagementWhenAllowed() {
        val states = storyActionPolicy(
            context(hasPublicIdentity = true, canManageOnWebsite = true),
        )
        assertEnabled(states.details)
        assertEnabled(states.share)
        assertEnabled(states.manageOnWebsite)
        val disabledWebsite = storyActionPolicy(context(hasPublicIdentity = true))
        assertHidden(disabledWebsite.manageOnWebsite, ActionReason.WebsiteManagementUnavailable)
    }

    @Test
    fun readStaysEnabledOfflineWithCompleteLocalText() {
        val state = storyActionPolicy(
            context(hasPublicIdentity = true, hasLocalText = true, offline = true),
        ).read
        assertEnabled(state)
    }

    @Test
    fun readStaysEnabledOfflineForPartialIncompleteLocalSession() {
        val state = storyActionPolicy(
            context(
                hasPublicIdentity = true,
                hasLocalText = true,
                localPartialIncomplete = true,
                offline = true,
            ),
        ).read
        assertEnabled(state)
    }

    @Test
    fun readWithoutLocalTextRequiresNetworkAndIdentity() {
        assertDisabled(
            storyActionPolicy(
                context(hasPublicIdentity = true, offline = true, canDownloadNow = false),
            ).read,
            ActionReason.Offline,
        )
        assertDisabled(
            storyActionPolicy(
                context(hasPublicIdentity = true, offline = false, canDownloadNow = false),
            ).read,
            ActionReason.NetworkUnavailable,
        )
        assertEnabled(
            storyActionPolicy(
                context(hasPublicIdentity = true, offline = false, canDownloadNow = true),
            ).read,
        )
    }

    @Test
    fun deferredMediaReadingDisabledUnlessLocalPoetryTextIsSupported() {
        val audio = storyActionPolicy(
            context(hasPublicIdentity = true, isDeferredMedia = true, canDownloadNow = true),
        )
        assertHidden(audio.read, ActionReason.DeferredMedia)
        assertHidden(audio.download, ActionReason.DeferredMedia)

        val localPoetry = storyActionPolicy(
            context(
                hasPublicIdentity = true,
                hasLocalText = true,
                isDeferredMedia = true,
                offline = true,
            ),
        )
        assertEnabled(localPoetry.read)
        assertHidden(localPoetry.download, ActionReason.DeferredMedia)
    }

    @Test
    fun downloadRequiresKnownAllowedEligibilityAndNetwork() {
        val state = storyActionPolicy(
            context(
                hasPublicIdentity = true,
                allowDownload = DownloadEligibility.KnownAllowed,
                canDownloadNow = true,
                offline = false,
            ),
        ).download
        assertEnabled(state)
    }

    @Test
    fun downloadUnknownEligibilityIsDisabled() {
        assertDisabled(
            storyActionPolicy(
                context(
                    hasPublicIdentity = true,
                    allowDownload = DownloadEligibility.Unknown,
                    canDownloadNow = true,
                ),
            ).download,
            ActionReason.UnknownEligibility,
        )
    }

    @Test
    fun downloadDeniedIsDisabled() {
        assertDisabled(
            storyActionPolicy(
                context(
                    hasPublicIdentity = true,
                    allowDownload = DownloadEligibility.KnownDenied,
                    canDownloadNow = true,
                ),
            ).download,
            ActionReason.DownloadDenied,
        )
    }

    @Test
    fun downloadOfflineOrUnavailableNetworkIsDisabledWithReason() {
        assertDisabled(
            storyActionPolicy(
                context(
                    hasPublicIdentity = true,
                    allowDownload = DownloadEligibility.KnownAllowed,
                    canDownloadNow = false,
                    offline = true,
                ),
            ).download,
            ActionReason.Offline,
        )
        assertDisabled(
            storyActionPolicy(
                context(
                    hasPublicIdentity = true,
                    allowDownload = DownloadEligibility.KnownAllowed,
                    canDownloadNow = false,
                    offline = false,
                ),
            ).download,
            ActionReason.NetworkUnavailable,
        )
    }

    @Test
    fun downloadAlreadySavedIsDisabledAndRemoveCopyIsEnabled() {
        val states = storyActionPolicy(
            context(
                hasPublicIdentity = true,
                isDownloaded = true,
                allowDownload = DownloadEligibility.KnownAllowed,
                canDownloadNow = true,
            ),
        )
        assertDisabled(states.download, ActionReason.AlreadySaved)
        assertEnabled(states.removeDownload)
    }

    @Test
    fun removeCopyIsHiddenWhenNothingIsSaved() {
        val state = storyActionPolicy(context(hasPublicIdentity = true)).removeDownload
        assertHidden(state, ActionReason.NotSaved)
    }

    @Test
    fun partialSessionIsNotTreatedAsSavedCopy() {
        val states = storyActionPolicy(
            context(
                hasPublicIdentity = true,
                hasLocalText = true,
                localPartialIncomplete = true,
                isDownloaded = false,
                allowDownload = DownloadEligibility.KnownAllowed,
                canDownloadNow = true,
            ),
        )
        assertEnabled(states.read)
        assertEnabled(states.download)
        assertHidden(states.removeDownload, ActionReason.NotSaved)
    }

    @Test
    fun queueToggleIsIndependentOfDownloadAndOfflineState() {
        val offlineNotSaved = context(
            hasPublicIdentity = true,
            allowDownload = DownloadEligibility.KnownDenied,
            canDownloadNow = false,
            offline = true,
        )
        val notQueued = storyActionPolicy(offlineNotSaved)
        assertEnabled(notQueued.addToQueue)
        assertHidden(notQueued.removeFromQueue, ActionReason.NotQueued)

        val queued = storyActionPolicy(offlineNotSaved.copy(inReadingQueue = true))
        assertHidden(queued.addToQueue, ActionReason.AlreadyQueued)
        assertEnabled(queued.removeFromQueue)
    }

    @Test
    fun deviceListToggleIsIndependentOfDownloadAndOfflineState() {
        val base = context(
            hasPublicIdentity = true,
            isDownloaded = false,
            allowDownload = DownloadEligibility.KnownDenied,
            offline = true,
        )
        val notListed = storyActionPolicy(base)
        assertEnabled(notListed.addToDeviceList)
        assertHidden(notListed.removeFromDeviceList, ActionReason.NotInDeviceList)

        val listed = storyActionPolicy(base.copy(inDeviceList = true))
        assertHidden(listed.addToDeviceList, ActionReason.AlreadyInDeviceList)
        assertEnabled(listed.removeFromDeviceList)
    }

    @Test
    fun authorAndSeriesRequireIdentityAndTheirOwnMetadata() {
        val states = storyActionPolicy(
            context(hasPublicIdentity = true, hasAuthorId = false, hasSeries = false),
        )
        assertHidden(states.openAuthor, ActionReason.MissingAuthor)
        assertHidden(states.openSeries, ActionReason.MissingSeries)

        val withMetadata = storyActionPolicy(
            context(hasPublicIdentity = true, hasAuthorId = true, hasSeries = true),
        )
        assertEnabled(withMetadata.openAuthor)
        assertEnabled(withMetadata.openSeries)

        val noIdentity = storyActionPolicy(
            context(hasPublicIdentity = false, hasAuthorId = true, hasSeries = true),
        )
        assertHidden(noIdentity.openAuthor, ActionReason.MissingPublicIdentity)
        assertHidden(noIdentity.openSeries, ActionReason.MissingPublicIdentity)
    }

    @Test
    fun shareRequiresPublicIdentityAndWorksOffline() {
        val offline = storyActionPolicy(
            context(hasPublicIdentity = true, offline = true),
        ).share
        assertEnabled(offline)
        assertHidden(
            storyActionPolicy(context(hasPublicIdentity = false)).share,
            ActionReason.MissingPublicIdentity,
        )
    }

    @Test
    fun availableActionsIsDeterministicAndMatchesActionFor() {
        val ctx = context(
            hasPublicIdentity = true,
            hasLocalText = true,
            isDownloaded = false,
            allowDownload = DownloadEligibility.KnownAllowed,
            canDownloadNow = true,
            hasAuthorId = true,
            hasSeries = true,
            canManageOnWebsite = true,
        )
        val states = storyActionPolicy(ctx)
        val available = availableActions(ctx)
        assertEquals(
            listOf(
                StoryAction.Read,
                StoryAction.Details,
                StoryAction.AddToQueue,
                StoryAction.AddToDeviceList,
                StoryAction.Download,
                StoryAction.OpenAuthor,
                StoryAction.OpenSeries,
                StoryAction.Share,
                StoryAction.ManageOnWebsite,
            ),
            available,
        )
        StoryAction.values().forEach { action ->
            val state = states.stateFor(action)
            assertEquals(actionFor(action, ctx), state)
            assertEquals(action in available, state.visible && state.enabled)
        }
    }

    @Test
    fun savedCompleteCopyStaysReadableOfflineWhileDownloadRemainsUnavailable() {
        val ctx = context(
            hasPublicIdentity = true,
            hasLocalText = true,
            isDownloaded = true,
            allowDownload = DownloadEligibility.KnownAllowed,
            canDownloadNow = false,
            offline = true,
        )
        val states = storyActionPolicy(ctx)
        assertEnabled(states.read)
        assertDisabled(states.download, ActionReason.AlreadySaved)
        assertEnabled(states.removeDownload)
        assertFalse(StoryAction.Download in availableActions(ctx))
    }

    @Test
    fun partialLocalCopyOfflineKeepsReadAvailableWithoutMarkingItSaved() {
        val ctx = context(
            hasPublicIdentity = true,
            hasLocalText = true,
            localPartialIncomplete = true,
            isDownloaded = false,
            allowDownload = DownloadEligibility.KnownAllowed,
            canDownloadNow = false,
            offline = true,
        )
        val states = storyActionPolicy(ctx)
        assertEnabled(states.read)
        assertDisabled(states.download, ActionReason.Offline)
        assertHidden(states.removeDownload, ActionReason.NotSaved)
    }

    @Test
    fun missingPublicIdentityHidesRemoteActionsButKeepsLocalCopyReadable() {
        val ctx = context(
            hasPublicIdentity = false,
            hasLocalText = true,
            isDownloaded = true,
            offline = true,
        )
        val states = storyActionPolicy(ctx)
        assertEnabled(states.read)
        assertEnabled(states.removeDownload)
        assertHidden(states.details, ActionReason.MissingPublicIdentity)
        assertHidden(states.share, ActionReason.MissingPublicIdentity)
        assertHidden(states.manageOnWebsite, ActionReason.MissingPublicIdentity)
        assertHidden(states.addToQueue, ActionReason.MissingPublicIdentity)
        assertHidden(states.removeFromQueue, ActionReason.MissingPublicIdentity)
        assertHidden(states.addToDeviceList, ActionReason.MissingPublicIdentity)
        assertHidden(states.removeFromDeviceList, ActionReason.MissingPublicIdentity)
        assertHidden(states.download, ActionReason.MissingPublicIdentity)
        assertHidden(states.openAuthor, ActionReason.MissingPublicIdentity)
        assertHidden(states.openSeries, ActionReason.MissingPublicIdentity)
        assertEquals(listOf(StoryAction.Read, StoryAction.RemoveDownload), availableActions(ctx))
    }

    @Test
    fun downloadUnknownOrDeniedStaysDisabledEvenWithLocalTextAndNetwork() {
        val base = context(
            hasPublicIdentity = true,
            hasLocalText = true,
            isDownloaded = false,
            allowDownload = DownloadEligibility.Unknown,
            canDownloadNow = true,
            offline = false,
        )
        val unknown = storyActionPolicy(base)
        assertEnabled(unknown.read)
        assertDisabled(unknown.download, ActionReason.UnknownEligibility)
        assertHidden(unknown.removeDownload, ActionReason.NotSaved)
        assertFalse(StoryAction.Download in availableActions(base))

        val deniedCtx = base.copy(allowDownload = DownloadEligibility.KnownDenied)
        val denied = storyActionPolicy(deniedCtx)
        assertEnabled(denied.read)
        assertDisabled(denied.download, ActionReason.DownloadDenied)
        assertHidden(denied.removeDownload, ActionReason.NotSaved)
        assertFalse(StoryAction.Download in availableActions(deniedCtx))
    }

    @Test
    fun offlineSavedStoryWithLocalMembershipAllowsLocalTogglesOnly() {
        val ctx = context(
            hasPublicIdentity = true,
            hasLocalText = true,
            isDownloaded = true,
            allowDownload = DownloadEligibility.KnownAllowed,
            canDownloadNow = false,
            offline = true,
            hasAuthorId = true,
            hasSeries = true,
            canManageOnWebsite = false,
            inReadingQueue = true,
            inDeviceList = true,
        )
        val states = storyActionPolicy(ctx)
        assertEnabled(states.read)
        assertEnabled(states.details)
        assertHidden(states.addToQueue, ActionReason.AlreadyQueued)
        assertEnabled(states.removeFromQueue)
        assertHidden(states.addToDeviceList, ActionReason.AlreadyInDeviceList)
        assertEnabled(states.removeFromDeviceList)
        assertDisabled(states.download, ActionReason.AlreadySaved)
        assertEnabled(states.removeDownload)
        assertEnabled(states.openAuthor)
        assertEnabled(states.openSeries)
        assertEnabled(states.share)
        assertHidden(states.manageOnWebsite, ActionReason.WebsiteManagementUnavailable)
        assertEquals(
            listOf(
                StoryAction.Read,
                StoryAction.Details,
                StoryAction.RemoveFromQueue,
                StoryAction.RemoveFromDeviceList,
                StoryAction.RemoveDownload,
                StoryAction.OpenAuthor,
                StoryAction.OpenSeries,
                StoryAction.Share,
            ),
            availableActions(ctx),
        )
    }

    @Test
    fun deferredMediaWithoutLocalTextHidesReadEvenOffline() {
        val ctx = context(
            hasPublicIdentity = true,
            isDeferredMedia = true,
            hasLocalText = false,
            isDownloaded = false,
            allowDownload = DownloadEligibility.KnownAllowed,
            canDownloadNow = false,
            offline = true,
        )
        val states = storyActionPolicy(ctx)
        assertHidden(states.read, ActionReason.DeferredMedia)
        assertHidden(states.download, ActionReason.DeferredMedia)
        assertHidden(states.removeDownload, ActionReason.NotSaved)
        assertFalse(StoryAction.Read in availableActions(ctx))
        assertFalse(StoryAction.Download in availableActions(ctx))
    }

    @Test
    fun authorAndSeriesAvailabilityAreIndependent() {
        val authorOnly = storyActionPolicy(
            context(hasPublicIdentity = true, hasAuthorId = true, hasSeries = false),
        )
        assertEnabled(authorOnly.openAuthor)
        assertHidden(authorOnly.openSeries, ActionReason.MissingSeries)

        val seriesOnly = storyActionPolicy(
            context(hasPublicIdentity = true, hasAuthorId = false, hasSeries = true),
        )
        assertHidden(seriesOnly.openAuthor, ActionReason.MissingAuthor)
        assertEnabled(seriesOnly.openSeries)
    }

    @Test
    fun publicStoryWithDeniedSaveAndNoWebsiteManagementOffersNoWriteActions() {
        val ctx = context(
            hasPublicIdentity = true,
            hasLocalText = false,
            isDownloaded = false,
            allowDownload = DownloadEligibility.KnownDenied,
            canDownloadNow = true,
            offline = false,
            canManageOnWebsite = false,
        )
        val states = storyActionPolicy(ctx)
        assertDisabled(states.download, ActionReason.DownloadDenied)
        assertHidden(states.removeDownload, ActionReason.NotSaved)
        assertHidden(states.manageOnWebsite, ActionReason.WebsiteManagementUnavailable)
        assertEquals(
            listOf(
                StoryAction.Read,
                StoryAction.Details,
                StoryAction.AddToQueue,
                StoryAction.AddToDeviceList,
                StoryAction.Share,
            ),
            availableActions(ctx),
        )
    }
}
