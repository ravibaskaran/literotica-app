package com.litapp.core

/**
 * Shared actions offered on story surfaces. This policy is pure: it never
 * performs I/O, builds URLs or contains secrets. Callers apply its state.
 */
internal enum class StoryAction {
    Read,
    Details,
    AddToQueue,
    RemoveFromQueue,
    AddToDeviceList,
    RemoveFromDeviceList,
    Download,
    RemoveDownload,
    OpenAuthor,
    OpenSeries,
    Share,
    ManageOnWebsite,
}

/** Author download permission is tri-state because an unknown value must not unlock saving. */
internal enum class DownloadEligibility {
    KnownAllowed,
    KnownDenied,
    Unknown,
}

internal enum class ActionReason {
    MissingPublicIdentity,
    Offline,
    NetworkUnavailable,
    UnknownEligibility,
    DownloadDenied,
    AlreadySaved,
    NotSaved,
    DeferredMedia,
    MissingAuthor,
    MissingSeries,
    AlreadyQueued,
    NotQueued,
    AlreadyInDeviceList,
    NotInDeviceList,
    WebsiteManagementUnavailable,
}

internal data class ActionState(
    val visible: Boolean,
    val enabled: Boolean,
    val reason: ActionReason? = null,
)

/**
 * Inputs to the shared story action policy.
 *
 * [hasPublicIdentity] must be true only for a valid non-blank public slug or
 * site work identity. Partial local sessions count as [hasLocalText] and
 * [localPartialIncomplete] so Read/Resume stays available while pages load.
 * A partial session is never treated as [isDownloaded]; only a complete saved
 * copy is.
 */
internal data class StoryActionContext(
    val hasPublicIdentity: Boolean = false,
    val hasLocalText: Boolean = false,
    val localPartialIncomplete: Boolean = false,
    val isDownloaded: Boolean = false,
    val allowDownload: DownloadEligibility = DownloadEligibility.Unknown,
    val canDownloadNow: Boolean = false,
    val offline: Boolean = false,
    val hasAuthorId: Boolean = false,
    val hasSeries: Boolean = false,
    val isDeferredMedia: Boolean = false,
    val canManageOnWebsite: Boolean = false,
    val inReadingQueue: Boolean = false,
    val inDeviceList: Boolean = false,
)

internal data class StoryActionStates(
    val read: ActionState,
    val details: ActionState,
    val addToQueue: ActionState,
    val removeFromQueue: ActionState,
    val addToDeviceList: ActionState,
    val removeFromDeviceList: ActionState,
    val download: ActionState,
    val removeDownload: ActionState,
    val openAuthor: ActionState,
    val openSeries: ActionState,
    val share: ActionState,
    val manageOnWebsite: ActionState,
) {
    fun stateFor(action: StoryAction): ActionState = when (action) {
        StoryAction.Read -> read
        StoryAction.Details -> details
        StoryAction.AddToQueue -> addToQueue
        StoryAction.RemoveFromQueue -> removeFromQueue
        StoryAction.AddToDeviceList -> addToDeviceList
        StoryAction.RemoveFromDeviceList -> removeFromDeviceList
        StoryAction.Download -> download
        StoryAction.RemoveDownload -> removeDownload
        StoryAction.OpenAuthor -> openAuthor
        StoryAction.OpenSeries -> openSeries
        StoryAction.Share -> share
        StoryAction.ManageOnWebsite -> manageOnWebsite
    }
}

internal object StoryActionPolicy {

    fun states(context: StoryActionContext): StoryActionStates = StoryActionStates(
        read = readState(context),
        details = identityState(context.hasPublicIdentity),
        addToQueue = addToggleState(
            hasIdentity = context.hasPublicIdentity,
            present = context.inReadingQueue,
            presentReason = ActionReason.AlreadyQueued,
        ),
        removeFromQueue = removeToggleState(
            hasIdentity = context.hasPublicIdentity,
            present = context.inReadingQueue,
            absentReason = ActionReason.NotQueued,
        ),
        addToDeviceList = addToggleState(
            hasIdentity = context.hasPublicIdentity,
            present = context.inDeviceList,
            presentReason = ActionReason.AlreadyInDeviceList,
        ),
        removeFromDeviceList = removeToggleState(
            hasIdentity = context.hasPublicIdentity,
            present = context.inDeviceList,
            absentReason = ActionReason.NotInDeviceList,
        ),
        download = downloadState(context),
        removeDownload = if (context.isDownloaded) {
            ActionState(visible = true, enabled = true)
        } else {
            ActionState(visible = false, enabled = false, reason = ActionReason.NotSaved)
        },
        openAuthor = authorState(context),
        openSeries = seriesState(context),
        share = identityState(context.hasPublicIdentity),
        manageOnWebsite = manageState(context),
    )

    fun actionFor(action: StoryAction, context: StoryActionContext): ActionState =
        states(context).stateFor(action)

    /** Actions that should be rendered now, in deterministic enum order. */
    fun availableActions(context: StoryActionContext): List<StoryAction> {
        val states = states(context)
        return StoryAction.values().filter { action ->
            val state = states.stateFor(action)
            state.visible && state.enabled
        }
    }

    private fun identityState(hasIdentity: Boolean): ActionState =
        if (hasIdentity) ActionState(visible = true, enabled = true)
        else ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)

    private fun readState(context: StoryActionContext): ActionState {
        // Locally stored text (including supported local poetry) stays readable offline.
        // Partial sessions read/resume loaded pages; the reader owns the loading state.
        if (context.hasLocalText) return ActionState(visible = true, enabled = true)
        // Deferred audio has no local story text and stays out of the story reader.
        if (context.isDeferredMedia) {
            return ActionState(visible = false, enabled = false, reason = ActionReason.DeferredMedia)
        }
        if (!context.hasPublicIdentity) {
            return ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        }
        if (context.offline) {
            return ActionState(visible = true, enabled = false, reason = ActionReason.Offline)
        }
        if (!context.canDownloadNow) {
            return ActionState(visible = true, enabled = false, reason = ActionReason.NetworkUnavailable)
        }
        return ActionState(visible = true, enabled = true)
    }

    private fun addToggleState(
        hasIdentity: Boolean,
        present: Boolean,
        presentReason: ActionReason,
    ): ActionState = when {
        !hasIdentity -> ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        present -> ActionState(visible = false, enabled = false, reason = presentReason)
        else -> ActionState(visible = true, enabled = true)
    }

    private fun removeToggleState(
        hasIdentity: Boolean,
        present: Boolean,
        absentReason: ActionReason,
    ): ActionState = when {
        !hasIdentity -> ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        present -> ActionState(visible = true, enabled = true)
        else -> ActionState(visible = false, enabled = false, reason = absentReason)
    }

    private fun downloadState(context: StoryActionContext): ActionState {
        if (!context.hasPublicIdentity) {
            return ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        }
        // Deferred audio/poetry is not offered as an offline story download.
        if (context.isDeferredMedia) {
            return ActionState(visible = false, enabled = false, reason = ActionReason.DeferredMedia)
        }
        // Only a complete saved copy blocks Download; partial local sessions are not promoted to saved.
        if (context.isDownloaded) {
            return ActionState(visible = true, enabled = false, reason = ActionReason.AlreadySaved)
        }
        if (context.offline) {
            return ActionState(visible = true, enabled = false, reason = ActionReason.Offline)
        }
        if (!context.canDownloadNow) {
            return ActionState(visible = true, enabled = false, reason = ActionReason.NetworkUnavailable)
        }
        return when (context.allowDownload) {
            DownloadEligibility.Unknown ->
                ActionState(visible = true, enabled = false, reason = ActionReason.UnknownEligibility)
            DownloadEligibility.KnownDenied ->
                ActionState(visible = true, enabled = false, reason = ActionReason.DownloadDenied)
            DownloadEligibility.KnownAllowed -> ActionState(visible = true, enabled = true)
        }
    }

    private fun authorState(context: StoryActionContext): ActionState = when {
        !context.hasPublicIdentity ->
            ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        !context.hasAuthorId ->
            ActionState(visible = false, enabled = false, reason = ActionReason.MissingAuthor)
        else -> ActionState(visible = true, enabled = true)
    }

    private fun seriesState(context: StoryActionContext): ActionState = when {
        !context.hasPublicIdentity ->
            ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        !context.hasSeries ->
            ActionState(visible = false, enabled = false, reason = ActionReason.MissingSeries)
        else -> ActionState(visible = true, enabled = true)
    }

    private fun manageState(context: StoryActionContext): ActionState = when {
        !context.hasPublicIdentity ->
            ActionState(visible = false, enabled = false, reason = ActionReason.MissingPublicIdentity)
        !context.canManageOnWebsite ->
            ActionState(visible = false, enabled = false, reason = ActionReason.WebsiteManagementUnavailable)
        else -> ActionState(visible = true, enabled = true)
    }
}

internal fun storyActionPolicy(context: StoryActionContext): StoryActionStates =
    StoryActionPolicy.states(context)

internal fun actionFor(action: StoryAction, context: StoryActionContext): ActionState =
    StoryActionPolicy.actionFor(action, context)

internal fun availableActions(context: StoryActionContext): List<StoryAction> =
    StoryActionPolicy.availableActions(context)
