package com.litapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.litapp.account.AccountSection
import com.litapp.account.ActivityFeedPage
import com.litapp.account.ActivityFeedState
import com.litapp.account.LatestOperation
import com.litapp.account.MemberActivityRequestContext
import com.litapp.account.MemberActivityScrollAnchors
import com.litapp.account.MemberCheckOutcome
import com.litapp.account.SavedLoginDiagnosis
import com.litapp.account.savedLoginDiagnosisForCheck
import com.litapp.account.savedLoginDiagnosisForRead
import com.litapp.account.savedLoginDiagnosisForVerification
import com.litapp.account.savedLoginDiagnosisForWrite
import com.litapp.account.savedLoginExplanation
import com.litapp.account.MemberScrollAnchor
import com.litapp.account.toRawMemberList
import com.litapp.account.MemberCredentialPresence
import com.litapp.account.MemberCollectionLoadState
import com.litapp.account.MemberCollectionKind
import com.litapp.account.MemberCollectionShortcutResolution
import com.litapp.account.classifyMemberList
import com.litapp.account.findMemberCollection
import com.litapp.account.resolveMemberCollectionShortcut
import com.litapp.account.memberListIntentStillOwned
import com.litapp.account.mergeMemberListMetadata
import com.litapp.account.memberListMayRenderRestrictedState
import com.litapp.account.MemberListRequestContext
import com.litapp.account.MemberListSort
import com.litapp.account.memberCollectionLoadState
import com.litapp.account.nextMemberListQueryDraft
import com.litapp.account.normalizeMemberListSlug
import com.litapp.account.MemberSignOutKind
import com.litapp.account.APPROVED_IDENTITY_VERIFIER_INSTALLED
import com.litapp.account.APPROVED_RESTART_PROOF_INSTALLED
import com.litapp.account.ActivationCandidateCheck
import com.litapp.account.MemberLoginPolicy
import com.litapp.account.NativeMemberRecheckOutcome
import com.litapp.account.MemberVaultOwner
import com.litapp.account.VaultInvalidationToken
import com.litapp.account.NativeAuthMode
import com.litapp.account.NativeAuthOrchestrator
import com.litapp.account.NativeAuthOutcome
import com.litapp.account.NativeAuthPersistence
import com.litapp.account.NativeAuthTransport
import com.litapp.account.checkActivationCandidate
import com.litapp.account.MemberVaultReadResult
import com.litapp.account.canOfferRemoveSavedLogin
import com.litapp.account.credentialPresenceAfterClearAttempt
import com.litapp.account.credentialPresenceForReadResult
import com.litapp.account.credentialReadFailureMessage
import com.litapp.account.localSignOutResultMessage
import com.litapp.account.clearRejectedSavedCredential
import com.litapp.account.memberCheckOutcomeForRecheck
import com.litapp.account.memberLoginGate
import com.litapp.account.shouldCallRemoteLogout
import com.litapp.account.signOutKindForCurrentState
import com.litapp.account.memberSignInAllowed
import com.litapp.account.shouldClearBusy
import com.litapp.account.shouldPublishSectionResult
import com.litapp.account.MemberMemoryPersistence
import com.litapp.account.MemberSessionRestore
import com.litapp.account.MemberSessionStateRegistry
import com.litapp.account.MemberVerificationOrigin
import com.litapp.account.identityContractAvailability
import com.litapp.account.MemberSessionCoordinator
import com.litapp.account.MemberSessionStatus
import com.litapp.account.PendingMemberRoute
import com.litapp.account.SeenMarkerSnapshot
import com.litapp.account.SeenMarkerStore
import com.litapp.account.VaultClearOutcome
import com.litapp.account.VaultFailureReason
import com.litapp.account.VaultReadOutcome
import com.litapp.account.isDurableSuccess
import com.litapp.account.logoutWarningForClear
import com.litapp.account.savedLoginClearWarningFor
import com.litapp.account.activityEmptyMessage
import com.litapp.account.applyDeliberateOpen
import com.litapp.account.canUseMemberCredentials
import com.litapp.account.feedEventFrom
import com.litapp.account.initializeSeenBaseline
import com.litapp.account.isAccountSwitchStale
import com.litapp.account.isStaleMemberResult
import com.litapp.account.isValidRestoredSession
import com.litapp.account.mergeActivityPage
import com.litapp.account.needsVerificationBeforeUse
import com.litapp.account.newEventIds
import com.litapp.account.persistenceWarningForWrite
import com.litapp.account.resetForLogout
import com.litapp.account.sanitizeSeenIds
import com.litapp.account.shouldOfferLoadMore
import com.litapp.core.PageIdentity
import com.litapp.core.PageIntegrityProblem
import com.litapp.core.proseCandidateIsCurrent
import com.litapp.core.StoryDownloadSequence
import com.litapp.core.shouldAbortMultiPageDownload
import com.litapp.core.message
import com.litapp.core.CommentSort
import com.litapp.core.DownloadConnection
import com.litapp.core.DownloadEligibility
import com.litapp.core.DownloadPermission
import com.litapp.core.DetailsRecoveryAction
import com.litapp.core.chooseDetailsRecoveryAction
import com.litapp.core.availabilityCheckMessage
import com.litapp.core.availabilityOutcomeForPage
import com.litapp.core.downloadEligibilityFor
import com.litapp.core.downloadEnqueueBlockMessage
import com.litapp.core.downloadPermissionRefusalMessage
import com.litapp.core.DownloadFailureCategory
import com.litapp.core.DownloadFailureInput
import com.litapp.core.classifyDownloadFailure
import com.litapp.core.LiteroticaApiClient
import com.litapp.core.StoryActionContext
import com.litapp.core.StoryActionPolicy
import com.litapp.core.StoryActionStates
import com.litapp.core.downloadJobStatusText
import com.litapp.core.downloadNetworkBlockReason
import com.litapp.core.isDownloadStateActive
import com.litapp.core.LiveActivityRow
import com.litapp.core.LiveAuthorDirectoryItem
import com.litapp.core.LiveAuthorProfile
import com.litapp.core.LiveCategory
import com.litapp.core.LiveComment
import com.litapp.core.LiveFeedOrder
import com.litapp.core.LivePagedAuthors
import com.litapp.core.LivePeriod
import com.litapp.core.LiveResult
import com.litapp.core.LiveSearchSort
import com.litapp.core.LiveSeriesInfo
import com.litapp.core.LiveSeriesItem
import com.litapp.core.LiveSeriesMeta
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveTag
import com.litapp.core.seriesWorkId
import com.litapp.core.LiveUserList
import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.LitLanguage
import com.litapp.core.MemberSession
import com.litapp.core.ReadingSuggestion
import com.litapp.core.ReaderProfileMode
import com.litapp.core.ReadingInsightsState
import com.litapp.core.ReadingSession as InsightReadingSession
import com.litapp.core.beginReadingSession
import com.litapp.core.endReadingSession
import com.litapp.core.pauseReadingSession
import com.litapp.core.resumeReadingSession
import com.litapp.core.recordReaderActivity
import com.litapp.core.calibratedWordsPerMinute
import com.litapp.core.estimateReadingTime
import com.litapp.core.ReadingTimeSource
import com.litapp.core.ReadingInsightsSummary
import com.litapp.core.buildReadingInsightsSummary
import com.litapp.core.insightsWork
import com.litapp.core.SeriesEndBoundary
import com.litapp.core.SeriesEndContinuationResult
import com.litapp.core.SeriesEndTarget
import com.litapp.core.seriesEndContinuation
import com.litapp.core.seriesEndBoundary
import com.litapp.core.ReaderTimeline
import com.litapp.core.buildReaderTimeline
import com.litapp.core.AvailableTimeOption
import com.litapp.core.DiscoveryPreferences
import com.litapp.core.ExplainableDiscoveryResult
import com.litapp.core.buildExplainableDiscovery
import com.litapp.core.Repo
import com.litapp.core.TagSort
import com.litapp.core.buildLocalSuggestions
import com.litapp.core.ContinueOpenDecision
import com.litapp.core.LiveRetryTarget
import com.litapp.core.cachedSeriesNextUnread
import com.litapp.core.continueOpenDecision
import com.litapp.core.continueReadingIds
import com.litapp.core.resolveLiveRetryTarget
import com.litapp.core.resolveSuggestionFilters
import com.litapp.core.RemovedSearchConstraint
import com.litapp.core.SearchConstraintKind
import com.litapp.core.SearchDraftState
import com.litapp.core.SearchResultCounts
import com.litapp.core.activeSearchConstraints
import com.litapp.core.effectiveSearchQuery
import com.litapp.core.isExcludedSubmission
import com.litapp.core.normalizeRandomAuthors
import com.litapp.core.normalizeSearchTerms
import com.litapp.core.LiveStoryPage
import com.litapp.core.BookmarkTap
import com.litapp.core.ReaderFetchStatus
import com.litapp.core.ReaderFindState
import com.litapp.core.ReaderOpenMetrics
import com.litapp.core.bookmarkAlreadySavedMessage
import com.litapp.core.bookmarkAnchor
import com.litapp.core.bookmarkSaveFailedMessage
import com.litapp.core.bookmarkSavedMessage
import com.litapp.core.bookmarkUnavailableMessage
import com.litapp.core.canAppendStoryPage
import com.litapp.core.findCoverageKey
import com.litapp.core.findMatchOffset
import com.litapp.core.findResultIsCurrent
import com.litapp.core.findSearchSkippable
import com.litapp.core.findStateFor
import com.litapp.core.isAccidentalDuplicateBookmark
import com.litapp.core.isSameBookmarkPosition
import com.litapp.core.cleanedQueryTerms
import com.litapp.core.LITXDB_PAGE_SIZE
import com.litapp.core.SearchEnginePreference
import com.litapp.core.SearchEnginePreferenceOption
import com.litapp.core.SearchEngineSessions
import com.litapp.core.SearchEngineSnapshot
import com.litapp.core.backFromReader
import com.litapp.core.canSelectEngine
import com.litapp.core.initialSearchEngineSessions
import com.litapp.core.litxdbSupportsLanguage
import com.litapp.core.normalizedLitxdbOptions
import com.litapp.core.onEngineDisabled
import com.litapp.core.recordLastUsed
import com.litapp.core.resolveDefaultEngine
import com.litapp.core.resolveLitxdbPage
import com.litapp.core.switchEngine
import com.litapp.core.updateDraft
import com.litapp.core.validateLitxdbRequest
import com.litapp.core.validateLitxdbSpec
import com.litapp.data.LitXdbLookupSuggestion
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.SearchEngine
import com.litapp.litxdb.LITXDB_LIVE_NETWORK_POLICY_APPROVED
import com.litapp.litxdb.LITXDB_SELECT_CONSENT_FAILED_MESSAGE
import com.litapp.litxdb.LITXDB_SELECT_UNAVAILABLE_MESSAGE
import com.litapp.litxdb.LitxdbSelectAction
import com.litapp.litxdb.LitxdbSelectIntentHolder
import com.litapp.litxdb.LitxdbSelectOutcome
import com.litapp.litxdb.LitxdbSelectState
import com.litapp.litxdb.LitxdbSelectTrigger
import com.litapp.litxdb.captureLitxdbSelectIntent
import com.litapp.litxdb.litxdbSelectionSearchSpec
import com.litapp.litxdb.LitXdbAgeHandoffMechanism
import com.litapp.litxdb.LitXdbAgeHandoffResult
import com.litapp.litxdb.LitXdbTermsPolicy
import com.litapp.litxdb.LitXdbTermsRepository
import com.litapp.litxdb.LitXdbTermsStatus
import com.litapp.litxdb.LitXdbTermsStore
import com.litapp.litxdb.LitXdbWithdrawalOutcome
import com.litapp.litxdb.LitxdbActivationOutcome
import com.litapp.litxdb.LitxdbAgeHandoffController
import com.litapp.litxdb.LitXdbAgeHandoffMode
import com.litapp.litxdb.LitxdbClientOutcome
import com.litapp.litxdb.LitxdbDisabledReason
import com.litapp.litxdb.LitxdbLookupOutcome
import com.litapp.litxdb.LitxdbOkHttpTransport
import com.litapp.litxdb.LitxdbProviderAvailability
import com.litapp.litxdb.LitxdbSearchClient
import com.litapp.litxdb.UnsupportedLitxdbAgeHandoff
import com.litapp.litxdb.litxdbProviderAvailability
import com.litapp.core.isPartialIncomplete
import com.litapp.core.isPartialPageRevision
import com.litapp.core.isStaleReaderPageResponse
import com.litapp.core.mergeAppendedBlocks
import com.litapp.core.nextPageToFetch
import com.litapp.core.parseSharedStorySlug
import com.litapp.core.removeConstraint
import com.litapp.core.resolveReaderStart
import com.litapp.core.shouldAutoApplyDefaultPreset
import com.litapp.core.shouldIgnoreSharedOpen
import com.litapp.core.sortPopularSubmissions
import com.litapp.core.toLiveSort
import com.litapp.core.validateSearchExclusions
import com.litapp.data.Anchor
import com.litapp.data.BackupExportResult
import com.litapp.data.Block
import com.litapp.data.Bookmark
import com.litapp.data.ChapterProgress
import com.litapp.data.ContentsState
import com.litapp.data.DownloadJob
import com.litapp.data.DownloadStorageUsage
import com.litapp.data.GlobalHit
import com.litapp.data.Highlight
import com.litapp.data.LocalList
import com.litapp.data.ReadingJump
import com.litapp.data.ReadingNote
import com.litapp.data.ReadingSession as StoredReadingSession
import com.litapp.data.Located
import com.litapp.data.ReaderManifest
import com.litapp.data.ReaderWindowModel
import com.litapp.data.ReadingEstimate
import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.RestorePreview
import com.litapp.data.RestoreSummary
import com.litapp.data.SavedSearch
import com.litapp.data.SearchHit
import com.litapp.data.SearchCursor
import com.litapp.data.SearchConstraint
import com.litapp.data.SearchFilters
import com.litapp.data.SearchListPosition
import com.litapp.data.SearchOutcome
import com.litapp.data.SearchPage
import com.litapp.data.SearchSort
import com.litapp.data.SearchSourceCapabilities
import com.litapp.data.SearchSpec
import com.litapp.data.SearchPresetCodec
import com.litapp.data.SearchPresetEncodeResult
import com.litapp.data.LiteroticaStorySearchProvider
import com.litapp.data.StorySearchProviderOutcome
import com.litapp.data.StorySearchProviderRequest
import com.litapp.data.StorySearchRequests
import com.litapp.data.literoticaCategoryIds
import com.litapp.data.normalizeSearchTags
import com.litapp.data.progressFraction
import com.litapp.data.readingEstimateForStatus
import com.litapp.data.readingStatusFromRow
import com.litapp.data.StorageStats
import com.litapp.data.Work
import com.litapp.data.isDeferredMedia
import com.litapp.listen.AudioOutputState
import com.litapp.listen.ListenActiveRange
import com.litapp.listen.ListenAnchor
import com.litapp.listen.ListenConsentChoice
import com.litapp.listen.ListenConsentState
import com.litapp.listen.ListenDocument
import com.litapp.listen.ListenPauseReason
import com.litapp.listen.ListenPlaybackController
import com.litapp.listen.ListenPlaybackEvent
import com.litapp.listen.ListenPlaybackRuntime
import com.litapp.listen.ListenPlaybackState
import com.litapp.listen.ListenPlaybackStatus
import com.litapp.listen.ListenPreferenceEntry
import com.litapp.listen.ListenPreferences
import com.litapp.listen.ListenTimerOption
import com.litapp.listen.ListenTimerState
import com.litapp.listen.ListenVoiceApplyOutcome
import com.litapp.listen.productionListenDocument
import com.litapp.listen.SpeechEngineInstall
import com.litapp.listen.SpeechRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class Route {
    Browse, Search, AdvancedFilters, Library, LiveAccount, CloudflareVerify,
    Details, Reader, Appearance, Contents, Find, History, Privacy,
    ReaderSettings, ListeningSettings, SaveDestination, DeviceLists, Offline, Journal, ReadingInsights,
    CategoryFeed, Series, Author,
    TagsHub, Contests, AuthorsHub, NewStories, StoryComments, HelpEditorial,
    Settings,
}

internal fun maySaveProsePosition(
    sampledWorkId: String,
    sampledRevisionId: Long,
    sampledEpoch: Long,
    currentWorkId: String,
    currentRevisionId: Long,
    currentEpoch: Long,
    contentType: String,
): Boolean = sampledWorkId == currentWorkId &&
    sampledRevisionId > 0L && sampledRevisionId == currentRevisionId &&
    sampledEpoch == currentEpoch &&
    contentType != "poetry" && contentType != "audio"

data class ReaderPositionTarget(val ordinal: Long, val utf16Offset: Long)

internal fun readerResumeOrdinal(
    passivePosition: ReaderPositionTarget?,
    explicitOrdinal: Long?,
    restoredOrdinal: Long?,
): Long? = passivePosition?.ordinal ?: explicitOrdinal ?: restoredOrdinal

internal fun readerResumeOffset(passivePosition: ReaderPositionTarget?, explicitOffset: Long): Long =
    passivePosition?.utf16Offset ?: explicitOffset

internal fun readerReturnRoute(origin: Route, previous: Route): Route = when (origin) {
    Route.Reader, Route.Contents, Route.Find, Route.ReaderSettings -> previous
    else -> origin
}

/** A paused live Listen session still owns a follow anchor, so manual moves must suspend follow. */
internal fun listenFollowSessionIsLive(workId: String?, status: ListenPlaybackStatus): Boolean =
    workId != null &&
        status != ListenPlaybackStatus.Idle &&
        status != ListenPlaybackStatus.Completed &&
        status != ListenPlaybackStatus.Failed &&
        status != ListenPlaybackStatus.Exhausted

/** Explicit selection wins over an older passive sample; a newer passive sample wins over selection. */
internal fun preferredReaderListenAnchor(
    hasExplicitSelection: Boolean,
    passiveSinceSelection: Boolean,
    selectedOrdinal: Long?,
    selectedOffset: Long,
    passiveOrdinal: Long?,
    passiveOffset: Long?,
    focusOrdinal: Long?,
    restoredOrdinal: Long?,
    restoredOffset: Long?,
): ListenAnchor {
    fun selected(): ListenAnchor? = selectedOrdinal?.let {
        ListenAnchor(it, selectedOffset.coerceAtLeast(0L))
    }
    fun passive(): ListenAnchor? = passiveOrdinal?.let {
        ListenAnchor(it, (passiveOffset ?: 0L).coerceAtLeast(0L))
    }
    if (hasExplicitSelection && !passiveSinceSelection) {
        selected()?.let { return it }
    }
    passive()?.let { return it }
    selected()?.let { return it }
    focusOrdinal?.let { return ListenAnchor(it, 0L) }
    restoredOrdinal?.let { return ListenAnchor(it, (restoredOffset ?: 0L).coerceAtLeast(0L)) }
    return ListenAnchor(0L, 0L)
}

/**
 * A programmatic Listen follow restarts the prose sampler whenever the target position moves,
 * including same-paragraph offset changes, so a pending prose candidate cannot overwrite it.
 */
internal fun nextListenFollowSelectionGeneration(
    currentFocusOrdinal: Long?,
    targetOrdinal: Long,
    currentOffset: Long?,
    targetOffset: Long,
    currentSelectionGeneration: Long,
): Long = if (currentFocusOrdinal != targetOrdinal || currentOffset != targetOffset) {
    currentSelectionGeneration + 1
} else {
    currentSelectionGeneration
}

/** Persistent mode alone touches the vault; SessionOnly behavior must stay vault-free. */
internal fun shouldFenceMemberVault(mode: NativeAuthMode, canSaveToken: Boolean): Boolean =
    mode == NativeAuthMode.Persistent && canSaveToken

/** Panels owned by the Browse home surfaces are replaced by mode changes; other list panels stay. */
internal fun storyInfoPanelBelongsToBrowseHome(listKey: String): Boolean =
    listKey.substringBefore('|') in setOf("BrowseHome", "Browse", "NewStories")

/** Exact list-identity ownership, or visible-list ownership for local query lists. */
internal fun storyInfoPanelOwnedBy(
    tab: Route,
    listKey: String,
    expectedListKey: String?,
    visibleListKey: String?,
): Boolean {
    if (listKey.isBlank()) return false
    val route = listKey.substringBefore('|')
    return when (tab) {
        Route.Search, Route.Offline, Route.DeviceLists, Route.LiveAccount, Route.Details,
        Route.Browse, Route.NewStories, Route.CategoryFeed, Route.Series, Route.Author, Route.Contests,
        -> expectedListKey != null && listKey == expectedListKey
        Route.History -> route == "History" && visibleListKey == listKey
        Route.Library -> route == "Library" && visibleListKey == listKey
        else -> false
    }
}

data class ReaderState(
    val epoch: Long,
    val work: Work,
    val manifest: ReaderManifest,
    val blocks: List<Block>,
    val restored: Located?,
    val restoredAnchor: Anchor?,
    val selectedOrdinal: Long?,
    val selectedOffset: Long,
    val message: String?,
    /** The paragraph the reader must scroll to, which may differ from the stored position. */
    val focusOrdinal: Long? = null,
    val window: ReaderWindowModel? = null,
    /** Latest passive progress, distinct from the explicit selected/bookmark marker. */
    val passivePosition: ReaderPositionTarget? = null,
    /** True only after an intentional reader choice; restored focus is not a selection. */
    val hasExplicitSelection: Boolean = false,
    /** True after a passive viewport sample commits following an explicit selection. */
    val passiveSinceSelection: Boolean = false,
    /** Increments on each intentional selection so older viewport samples cannot win. */
    val selectionGeneration: Long = 0L,
)

/** Immediate, work-scoped bookmark result for accessible announcements. */
data class BookmarkFeedback(
    val workId: String,
    val message: String,
)

private data class PendingReaderOpen(
    val startNanos: Long,
    val strategy: String,
    val pagesTotal: Int,
    val pagesFetched: Int,
    val loadedNanos: Long? = null,
)


private data class ProgressiveOpenResult(
    val opened: Boolean,
    val offline: Boolean = false,
    val challengeUrl: String? = null,
    val message: String? = null,
    val cancelled: Boolean = false,
)

data class SeriesInfoLoadState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val offline: Boolean = false,
    val error: String? = null,
    val challengeUrl: String? = null,
)

data class ContinueReadingEntry(
    val workId: String,
    val title: String,
    val author: String,
    val status: ReadingStatus,
    val estimate: ReadingEstimate?,
    val partialIncomplete: Boolean,
    val queueItem: ReadingQueueItem?,
    val work: Work?,
    val nextUnread: LiveSeriesItem?,
    val nextUnreadPartNumber: Int?,
)

/**
 * Route state for the offline build. Loading happens off the main thread, state
 * lives in one place, and nothing here infers anything about the site.
 */
class AppState(
    private val repo: Repo,
    private val themeStore: ThemeStore,
    private val readerSettingsStore: ReaderSettingsStore,
    private val apiClient: LiteroticaApiClient? = null,
    private val vaultOwner: MemberVaultOwner? = null,
    private val seenMarkerStore: SeenMarkerStore? = null,
    private val networkStatus: () -> DownloadConnection = { DownloadConnection.Wifi },
    private val listenController: ListenPlaybackController? = null,
    private val litxdbTermsStore: LitXdbTermsStore? = null,
    private val litxdbProviderEnabled: Boolean = false,
    private val litxdbNetworkPolicyApproved: Boolean = LITXDB_LIVE_NETWORK_POLICY_APPROVED,
    private val litxdbMechanism: LitXdbAgeHandoffMechanism = UnsupportedLitxdbAgeHandoff,
) {
    var ready by mutableStateOf(false)
        private set
    var failure by mutableStateOf<String?>(null)
        private set
    var works by mutableStateOf<List<Work>>(emptyList())
        private set
    var saved by mutableStateOf<List<Work>>(emptyList())
        private set
    var history by mutableStateOf<List<Work>>(emptyList())
        private set

    private var appearanceFrom by mutableStateOf(Route.Library)
    private var filtersFrom by mutableStateOf(Route.Search)
    private var settingsFrom by mutableStateOf(Route.Library)
    private var privacyFrom by mutableStateOf(Route.Library)
    private var offlineFrom by mutableStateOf(Route.Library)
    private var readerSettingsFrom by mutableStateOf(Route.Reader)
    private var tabState by mutableStateOf(Route.Browse)
    var tab: Route
        get() = tabState
        set(value) {
            val previous = tabState
            if (value == Route.Appearance && previous != Route.Appearance) appearanceFrom = previous
            if (value == Route.AdvancedFilters && previous != Route.AdvancedFilters) filtersFrom = previous
            if (value != Route.ListeningSettings) listenVoicePickerOpen = false
            tabState = value
            if (value != Route.Reader) invalidateReaderOpen()
        }
    /** Reading Desk NX-11: Browse home opens on New; tabs switch in place. */
    var browseHomeMode by mutableStateOf(BrowseHomePolicy.initialMode())
        private set
    var selected by mutableStateOf<Work?>(null)
    /** Where Back returns to from a work's details, so a list keeps its place. */
    private var detailsFrom by mutableStateOf(Route.Browse)
    var reader by mutableStateOf<ReaderState?>(null)
        private set
    var readerFetchState by mutableStateOf<ReaderFetchStatus?>(null)
        private set
    var lastReaderOpenMetrics by mutableStateOf<ReaderOpenMetrics?>(null)
        private set
    var contents by mutableStateOf<ContentsState?>(null)
        private set
    var readerTimeline by mutableStateOf<ReaderTimeline?>(null)
        private set
    var contentsTab by mutableStateOf(0)
    var findWork by mutableStateOf<Work?>(null)
    var findState by mutableStateOf(ReaderFindState())
        private set
    val findSearchFailed: Boolean get() = findState.searchFailed
    val findQuery: String get() = findState.query
    val findHits: List<SearchHit> get() = findState.hits
    val findSelectedIndex: Int get() = findState.selectedIndex
    val findSearchedQuery: String get() = findState.searchedQuery
    val findListIndex: Int get() = findState.listIndex
    val findListOffset: Int get() = findState.listOffset
    val findRevisionId: Long get() = findState.revisionId
    var bookmarkFeedback by mutableStateOf<BookmarkFeedback?>(null)
        private set
    private var lastBookmarkTap: BookmarkTap? = null
    private var lastBookmarkTapAtMs: Long = 0L
    val canBookmarkCurrentPosition: Boolean
        get() = reader?.let { current ->
            bookmarkAnchor(
                explicitSelection = current.hasExplicitSelection,
                selectedOrdinal = current.selectedOrdinal,
                selectedOffset = current.selectedOffset,
                passiveOrdinal = current.passivePosition?.ordinal,
                passiveOffset = current.passivePosition?.utf16Offset ?: 0L,
                blockCount = current.manifest.blockCount,
                passiveIsNewer = current.passiveSinceSelection,
            ) != null
        } == true
    var saveSheetWork by mutableStateOf<Work?>(null)
    private var saveFrom = Route.Details
    private var readerFrom = Route.Browse
    private var readerEpoch = 0L
    private var lastClosedSelectionGeneration = 0L
    var storageStats by mutableStateOf<StorageStats?>(null)
        private set

    // Staged backup work lives on AppState, not the Privacy screen, so an activity recreation
    // during the file picker or the confirm dialog cannot discard what the user chose.
    var pendingBackupExport by mutableStateOf<BackupExportResult?>(null)
    var pendingBackupRestoreJson by mutableStateOf<String?>(null)
    var pendingBackupRestorePreview by mutableStateOf<RestorePreview?>(null)
    var backupOperationBusy by mutableStateOf(false)
        private set
    var backupWriteRetry by mutableStateOf<BackupWriteRetry?>(null)
        private set
    var backupStatusMessage by mutableStateOf<String?>(null)
    var backupErrorMessage by mutableStateOf<String?>(null)
    /** True only after the restore committed but refreshing visible app state failed; Retry never reapplies restore. */
    var backupRestoreRefreshFailed by mutableStateOf(false)
        private set
    private var backupRestorePreviousSelectedList: LocalList? = null

    /** Drops both halves of a staged restore so a dismissed or stale preview cannot resurface. */
    fun clearBackupRestore() {
        pendingBackupRestoreJson = null
        pendingBackupRestorePreview = null
    }

    fun requestBackupExportPreview() {
        if (backupOperationBusy) return
        backupOperationBusy = true
        backupWriteRetry = null
        backupStatusMessage = null
        backupErrorMessage = null
        pendingBackupExport = null
        uiScope.launch {
            try {
                pendingBackupExport = exportLocalMetadataBackup()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                backupErrorMessage = backupExportErrorMessage(error)
            } finally {
                backupOperationBusy = false
            }
        }
    }

    fun cancelBackupExport() {
        val hadStaged = pendingBackupExport != null || backupWriteRetry != null
        pendingBackupExport = null
        backupWriteRetry = null
        backupErrorMessage = null
        if (hadStaged) backupStatusMessage = backupCancelledMessage(isExport = true)
    }

    fun startBackupExportWrite(destinationUri: String, sink: BackupByteSink) {
        val staged = pendingBackupExport ?: return
        writeStagedBackup(staged, destinationUri, sink)
    }

    fun retryBackupWrite(sink: BackupByteSink) {
        val retry = backupWriteRetry ?: return
        writeStagedBackup(retry.export, retry.destinationUri, sink)
    }

    private fun writeStagedBackup(staged: BackupExportResult, destinationUri: String, sink: BackupByteSink) {
        if (backupOperationBusy) return
        backupOperationBusy = true
        // Close the preview once the write starts so a late Cancel cannot be silently overwritten.
        pendingBackupExport = null
        backupStatusMessage = null
        backupErrorMessage = null
        uiScope.launch {
            try {
                // Never write previewed text: permission, revision or metadata changes refresh it.
                val fresh = exportLocalMetadataBackup()
                if (!isStagedExportStillCurrent(staged, fresh)) {
                    pendingBackupExport = fresh
                    backupWriteRetry = null
                    backupStatusMessage = BACKUP_PREVIEW_CHANGED_MESSAGE
                    return@launch
                }
                val outcome = sink.write(fresh.backupJson.toByteArray(Charsets.UTF_8), destinationUri)
                val feedback = backupWriteFeedback(outcome, fresh)
                backupStatusMessage = feedback.statusMessage
                backupErrorMessage = feedback.errorMessage
                backupWriteRetry = if (feedback.keepRetry) BackupWriteRetry(fresh, destinationUri) else null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                backupErrorMessage = backupExportErrorMessage(error)
            } finally {
                backupOperationBusy = false
            }
        }
    }

    fun startBackupRestore(backupJson: String) {
        if (backupOperationBusy) return
        clearBackupRestore()
        backupOperationBusy = true
        pendingBackupExport = null
        backupWriteRetry = null
        backupStatusMessage = null
        backupErrorMessage = null
        uiScope.launch {
            try {
                backupStatusMessage = buildRestoreDoneMessage(restoreLocalMetadataBackup(backupJson))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                backupErrorMessage = backupRestoreErrorMessage()
            } finally {
                backupOperationBusy = false
            }
        }
    }

    /** Private local lists, and the works in the one being viewed. */
    var lists by mutableStateOf<List<LocalList>>(emptyList())
        private set
    var listsRevision by mutableStateOf(0L)
        private set
    var selectedList by mutableStateOf<LocalList?>(null)
    var listItems by mutableStateOf<List<Work>>(emptyList())
        private set
    /** Work ids present in at least one local device list, for shared story action state. */
    var localListMemberWorkIds by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Works with stored text, which is what "ready offline" means here. */
    var offline by mutableStateOf<List<Work>>(emptyList())
        private set
    var globalQuery by mutableStateOf("")
    var globalHits by mutableStateOf<List<GlobalHit>>(emptyList())
        private set

    var searchSpec by mutableStateOf(SearchSpec())
        private set
    /** DS-02: local available-time filter over already loaded search results. */
    var availableTimeOption by mutableStateOf<AvailableTimeOption?>(null)
        private set

    /** DS-01: opt-in on-device discovery; no remote signals or private list ingestion. */
    var explainableDiscoveryEnabled by mutableStateOf(false)
        private set
    var discoveryHiddenIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var searchDraftQuery by mutableStateOf("")
        private set
    var searchAdvancedQuery by mutableStateOf("")
        private set
    var searchAdvancedTagsText by mutableStateOf("")
        private set
    var searchHasSubmitted by mutableStateOf(false)
        private set
    private var searchOrigin by mutableStateOf<Route?>(null)
    private var searchDetailsReturn by mutableStateOf<DetailsHistorySnapshot?>(null)
    val searchFromBrowse: Boolean get() = searchOrigin != null
    val searchOriginName: String? get() = searchOrigin?.name
    var searchEntryFocusRequested by mutableStateOf(false)
        private set
    var searchPage by mutableStateOf(SearchPage(searchSpec, emptyList(), 0, 0, null, null))
        private set
    var searchPending by mutableStateOf(false)
        private set
    var searchCancelled by mutableStateOf(false)
        private set
    var searchFailure by mutableStateOf<String?>(null)
        private set
    var searchUnsupportedConstraint by mutableStateOf<SearchConstraint?>(null)
        private set
    var searchGeneration by mutableStateOf(0L)
        private set

    // LitXDB (0.6.0): isolated provider state. Production defaults keep it disabled;
    // no LitXDB request or age handoff runs unless every policy gate is explicitly available.
    var searchEngine by mutableStateOf(SearchEngine.Literotica)
        private set
    var searchEnginePreference by mutableStateOf(SearchEnginePreference())
        private set
    var searchEngineNotice by mutableStateOf<String?>(null)
        private set
    var litxdbTermsStatus by mutableStateOf(LitXdbTermsStatus.MISSING)
        private set
    var litxdbTermsPromptVisible by mutableStateOf(false)
        private set
    var litxdbTermsMessage by mutableStateOf<String?>(null)
        private set
    /** True when withdrawal reached no durable record; the UI offers an explicit retry. */
    var litxdbWithdrawalFailed by mutableStateOf(false)
        private set
    var litxdbAvailability by mutableStateOf<LitxdbProviderAvailability>(
        LitxdbProviderAvailability.Disabled(
            LitxdbDisabledReason.ProviderDisabled,
            "LitXDB is currently unavailable.",
        ),
    )
        private set
    val litxdbEnabledForSearch: Boolean
        get() = litxdbAvailability is LitxdbProviderAvailability.Available
    var litxdbDraftOptions by mutableStateOf(LitXdbSearchOptions())
        private set
    var litxdbDraftError by mutableStateOf<String?>(null)
        private set
    var litxdbCategories by mutableStateOf<List<LitXdbLookupSuggestion>>(emptyList())
        private set
    var litxdbTagSuggestions by mutableStateOf<List<LitXdbLookupSuggestion>>(emptyList())
        private set
    var litxdbAuthorSuggestions by mutableStateOf<List<LitXdbLookupSuggestion>>(emptyList())
        private set
    var litxdbLookupLoading by mutableStateOf(false)
        private set
    var litxdbLookupMessage by mutableStateOf<String?>(null)
        private set
    var litxdbDescriptions by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    private var litxdbWorkIds: Set<String> = emptySet()
    private var litxdbSearchEngineSessions: SearchEngineSessions = initialSearchEngineSessions()
    private var litxdbAgeHandoffController: LitxdbAgeHandoffController? = null
    private var litxdbTermsRepository: LitXdbTermsRepository? = null
    private var litxdbScopeKey: String = "local"
    private var litxdbClient: LitxdbSearchClient? = null
    private var litxdbLookupGeneration = 0L
    private val litxdbSelectIntent = LitxdbSelectIntentHolder()
    private var litxdbSelectDraftGeneration = 0
    val litxdbTermsPromptForSelection: Boolean
        get() = litxdbSelectIntent.hasPending()
    private fun litxdbCanSendVisibleQuery(): Boolean =
        litxdbProviderAvailability(
            termsStatus = LitXdbTermsStatus.CONFIRMED,
            mode = litxdbAgeHandoffController?.lastMechanismMode ?: litxdbMechanism.mode,
            networkPolicyApproved = litxdbNetworkPolicyApproved,
            providerEnabled = litxdbProviderEnabled,
            languageSupported = litxdbSupportsLanguage(languageId),
        ) is LitxdbProviderAvailability.Available
    val litxdbSelectSendsSearch: Boolean
        get() = litxdbSelectIntent.hasPending() &&
            litxdbCanSendVisibleQuery() &&
            cleanedQueryTerms(searchDraftQuery).isNotEmpty() &&
            litxdbSelectState().validationError == null
    val litxdbSelectDisclosure: String?
        get() {
            if (searchEngine == SearchEngine.LitXdb || cleanedQueryTerms(searchDraftQuery).isEmpty()) return null
            if (!litxdbCanSendVisibleQuery()) return null
            return if (litxdbSelectState().validationError != null) {
                "Switching to LitXDB keeps this search text without sending it."
            } else {
                "Switching to LitXDB sends this search."
            }
        }
    private var litxdbMemoryStore = object : LitXdbTermsStore {
        private val values = mutableMapOf<String, String>()
        override fun read(scopeKey: String): String? = values[scopeKey]
        override fun write(scopeKey: String, value: String): Boolean { values[scopeKey] = value; return true }
        override fun clear(scopeKey: String): Boolean { values.remove(scopeKey); return true }
    }

    /** Reading Desk NX-12: at most one expanded Story info panel per active list. */
    private var storyDisclosure by mutableStateOf(StoryDisclosureState(""))
    private var storyInfoVisibleListKey by mutableStateOf<String?>(null)
    val hasOpenStoryInfo: Boolean get() = storyDisclosure.openWorkId != null

    fun storyInfoOpen(listKey: String, workId: String): Boolean =
        storyDisclosure.listKey == listKey && storyDisclosure.isOpen(workId)

    /** Same-work tags already held on device from live/provider metadata; never fetched here. */
    fun tagsForWork(work: Work): List<String> =
        liveSubmissions[work.id]?.tags
            ?: liveSubmissions[work.coverKey]?.tags
            ?: liveSubmissions["lit:${work.coverKey}"]?.tags
            ?: work.tags

    fun toggleStoryInfo(listKey: String, workId: String) {
        storyInfoVisibleListKey = listKey
        storyDisclosure = storyDisclosure.replacedBy(listKey).toggle(workId)
    }

    /** Collapses an open panel; true when a panel was closed (Back consumes it first). */
    fun collapseStoryInfo(): Boolean {
        if (storyDisclosure.openWorkId == null) return false
        storyDisclosure = storyDisclosure.collapse()
        return true
    }

    private fun expectedCategoryFeedInfoKey(): String? =
        activeLiveCategory?.let { category ->
            StoryDisclosureState.listKey(
                "Browse",
                "category-feed",
                query = "${category.id}|${liveFeedOrder.name}|${liveFeedPeriod.name}",
            )
        }

    private fun expectedStoryInfoListKey(tab: Route): String? = when (tab) {
        Route.Search -> StoryDisclosureState.listKey("Search", "results", query = searchSpec.toString())
        Route.Library, Route.History -> null
        Route.Offline -> if (globalQuery.isBlank()) {
            StoryDisclosureState.listKey("Offline", "works")
        } else {
            StoryDisclosureState.listKey("Offline", "hits", query = globalQuery)
        }
        Route.DeviceLists -> selectedList?.let { list ->
            StoryDisclosureState.listKey("DeviceList", "list:${list.id}")
        }
        Route.LiveAccount -> memberSelectedList?.let { list ->
            StoryDisclosureState.listKey(
                "AccountList",
                "list:${list.id}",
                query = "${memberListSort}|${memberListQuery}",
                sessionGeneration = memberSessionGeneration,
            )
        } ?: when (memberSection) {
            AccountSection.Home -> StoryDisclosureState.listKey(
                "AccountActivity",
                "home",
                sessionGeneration = memberSessionGeneration,
            )
            AccountSection.Activity -> StoryDisclosureState.listKey(
                "AccountActivity",
                if (memberActivityArchived) "archive" else "current",
                sessionGeneration = memberSessionGeneration,
            )
            else -> null
        }
        Route.Details -> selected?.let { work ->
            StoryDisclosureState.listKey("Details", "similar", query = work.id)
        }
        Route.Browse -> when (browseHomeMode) {
            BrowseHomeMode.New -> StoryDisclosureState.listKey("BrowseHome", "new", page = newStoriesPage)
            BrowseHomeMode.TopStories -> expectedCategoryFeedInfoKey()
            BrowseHomeMode.Categories, BrowseHomeMode.Tags -> null
        }
        Route.NewStories -> StoryDisclosureState.listKey("NewStories", "new", page = newStoriesPage)
        Route.CategoryFeed -> expectedCategoryFeedInfoKey()
        Route.Series -> StoryDisclosureState.listKey("Series", "works:${liveSeriesId ?: liveSeriesTitle}")
        Route.Author -> liveAuthorProfile?.let { profile ->
            StoryDisclosureState.listKey(
                "Author",
                "works",
                query = profile.userId.takeIf { it > 0 }?.toString() ?: profile.username,
            )
        }
        Route.Contests -> StoryDisclosureState.listKey(
            "Contests",
            "winners",
            query = "${contestsSort}:${contestsCategoryId}",
        )
        else -> null
    }

    /** NX-12/NX-04: Back collapses only the panel hosted by the list currently on screen. */
    fun storyInfoPanelOnTab(tab: Route): Boolean {
        if (storyDisclosure.openWorkId == null) return false
        return storyInfoPanelOwnedBy(
            tab = tab,
            listKey = storyDisclosure.listKey,
            expectedListKey = expectedStoryInfoListKey(tab),
            visibleListKey = storyInfoVisibleListKey,
        )
    }

    private fun collapseBrowseHomeStoryInfo() {
        if (storyDisclosure.openWorkId == null) return
        if (storyInfoPanelBelongsToBrowseHome(storyDisclosure.listKey)) {
            storyDisclosure = storyDisclosure.collapse()
        }
    }

    /** Read or Resume for the valid primary action of a story. */
    fun storyPrimaryLabel(workId: String): String =
        StorySelectorPolicy.primaryActionLabel(readingStatusFor(workId))

    /** Keeps the panel open across paging appends; closes it when the list key or work is gone. */
    fun syncStoryInfo(listKey: String, availableWorkIds: Collection<String>) {
        storyInfoVisibleListKey = listKey
        val next = storyDisclosure.reconcile(listKey, availableWorkIds.toSet())
        if (next != storyDisclosure) storyDisclosure = next
    }

    /**
     * NX-12: the work's own already-loaded description for an inline Story info panel.
     * Never falls back to series, list, author or collection text, and never fetches.
     */
    fun synopsisForWork(work: Work): String? {
        val live = liveSubmissions[work.id]
            ?: liveSubmissions[work.coverKey]
            ?: liveSubmissions["lit:${work.coverKey}"]
        return live?.description ?: litxdbDescriptions[work.id]
    }
    var searchListPosition by mutableStateOf(SearchListPosition())
        private set
    val searchListFirstVisibleIndex: Int get() = searchListPosition.index
    val searchListFirstVisibleOffset: Int get() = searchListPosition.offset
    private val searchRequests = StorySearchRequests()
    private var requestedSearchCursor: SearchCursor? = null
    var searchDraftFilters by mutableStateOf(SearchFilters())
        private set
    var searchDraftAvailableTimeOption by mutableStateOf<AvailableTimeOption?>(null)
        private set
    var searchDraftSort by mutableStateOf(SearchSort.Title)
        private set
    var searchDraftError by mutableStateOf<String?>(null)
        private set
    var searchAdvancedExcludedTagsText by mutableStateOf("")
        private set
    var searchHiddenCount by mutableStateOf(0)
        private set
    var searchResultCounts by mutableStateOf(SearchResultCounts(serverTotal = 0, shownOnPage = 0))
        private set
    var readingStates by mutableStateOf<Map<String, ReadingStateRow>>(emptyMap())
        private set
    var readingQueue by mutableStateOf<List<ReadingQueueItem>>(emptyList())
        private set
    var queueNotice by mutableStateOf<String?>(null)
        private set
    var savedSearches by mutableStateOf<List<SavedSearch>>(emptyList())
        private set
    var pinnedSavedSearchId by mutableStateOf<Long?>(null)
        private set
    var searchPresetMessage by mutableStateOf<String?>(null)
        private set
    var searchAutoPresetPending by mutableStateOf(false)
        private set
    var lastRemovedSearchConstraint by mutableStateOf<RemovedSearchConstraint?>(null)
        private set
    private var searchExplicitIncomingQuery = false

    // Phase 5 P5-02.4: incoming shared official story links
    var sharedStoryNotice by mutableStateOf<String?>(null)
        private set
    var sharedStoryOpening by mutableStateOf(false)
        private set
    var sharedStoryOpenSlug by mutableStateOf<String?>(null)
        private set

    companion object {
        private const val PINNED_SEARCH_PREF_KEY = "default_search_preset"
        private const val APPLIED_SEARCH_FILTERS_PREF_KEY = "applied_search_filters"
        private const val READING_INSIGHTS_PREF_KEY = "reading_insights_enabled"
        private const val DISCOVERY_ENABLED_PREF_KEY = "discovery_enabled"
        private const val DISCOVERY_HIDDEN_PREF_KEY = "discovery_hidden_works"
        private const val SHARED_STORY_UNAVAILABLE =
            "Couldn't open that shared story. Check your connection and try again."
        private const val SHARED_STORY_INVALID =
            "That shared text isn't a single official Literotica story link."
        private const val SEARCH_ENGINE_PREF_KEY = "search_engine_preference"
    }

    var themeMode by mutableStateOf(themeStore.mode)
        private set
    var layoutDensity by mutableStateOf(themeStore.density)
        private set
    var language by mutableStateOf(themeStore.language)
        private set
    val languageId: Int get() = language.id
    private var wifiOnlyDownloadsState by mutableStateOf(themeStore.wifiOnlyDownloads)
    val wifiOnlyDownloads: Boolean get() = wifiOnlyDownloadsState
    var showReadingHubCounts by mutableStateOf(themeStore.showReadingHubCounts)
        private set
    var showReadingHubSuggestions by mutableStateOf(themeStore.showReadingHubSuggestions)
        private set
    var readerSettings by mutableStateOf(readerSettingsStore.load())
        private set

    // RC-02 bounded per-work jump history, loaded from the local database.
    var readerJumps by mutableStateOf<List<ReadingJump>>(emptyList())
        private set

    // JR-01 local highlights and user notes attached to stored revision ranges.
    var currentHighlights by mutableStateOf<List<Highlight>>(emptyList())
        private set
    var journalNotes by mutableStateOf<List<ReadingNote>>(emptyList())
        private set
    var journalQuery by mutableStateOf("")
        private set
    var journalExportPreview by mutableStateOf<String?>(null)
        private set
    var journalNotice by mutableStateOf<String?>(null)
        private set

    // IN-01/02 opt-in local reading insights; disabled by default.
    var readingInsightsEnabled by mutableStateOf(false)
        private set
    var readingInsightsState by mutableStateOf(ReadingInsightsState())
        private set
    var readerAtVerifiedEnd by mutableStateOf(false)
        private set
    private var readerInsightClientId = ""
    private var readerInsightWorkId: String? = null
    private var readerInsightRevisionId = 0L

    // Interactive Cloudflare WebView challenge state (AGENTS.md)
    var cloudflareVerifyUrl by mutableStateOf<String?>(null)
        private set
    private var cloudflareVerifyReturnTo by mutableStateOf(Route.Browse)
    private var cloudflareRetryAction: (suspend () -> Unit)? = null
    private var lastAttemptedLiveSubmission: LiveSubmission? = null
    private var lastSeriesRetryItem: LiveSeriesItem? = null
    private var lastSharedStorySlug: String? = null
    @Volatile
    private var persistedAppliedFilters: SearchFilters? = null
    private val appliedFilterWriteMutex = Mutex()
    private var appliedFilterWriteGeneration = 0L

    // Live public discovery, search, reading, details, and downloads (RR-02, RR-04, RR-05, RR-10, RR-12)
    val isLiveEnabled: Boolean get() = apiClient != null
    var liveSubmissions by mutableStateOf<Map<String, LiveSubmission>>(emptyMap())
        private set
    var liveCategories by mutableStateOf<List<LiveCategory>>(emptyList())
        private set
    var liveCategoriesLoading by mutableStateOf(false)
        private set
    var liveCategoriesError by mutableStateOf<String?>(null)
        private set
    var liveBrowseChallengeUrl by mutableStateOf<String?>(null)
        private set
    var popularTags by mutableStateOf<List<LiveTag>>(emptyList())
        private set
    var popularTagsLoading by mutableStateOf(false)
        private set
    private var liveBrowseGeneration = 0L
    var activeLiveCategory by mutableStateOf<LiveCategory?>(null)
        private set
    var liveFeedOrder by mutableStateOf(LiveFeedOrder.TopRated)
        private set
    var liveFeedPeriod by mutableStateOf(LivePeriod.Month)
        private set
    private var liveFeedGeneration = 0L
    private var liveFeedRawPopularItems: List<LiveSubmission> = emptyList()
    var liveFeedItems by mutableStateOf<List<LiveSubmission>>(emptyList())
        private set
    var liveFeedPage by mutableStateOf(1)
        private set
    var liveFeedTotalPages by mutableStateOf(1)
        private set
    var liveFeedLoading by mutableStateOf(false)
        private set
    var liveFeedError by mutableStateOf<String?>(null)
        private set
    var liveFeedChallengeUrl by mutableStateOf<String?>(null)
        private set
    var searchChallengeUrl by mutableStateOf<String?>(null)
        private set
    var liveReaderLoading by mutableStateOf(false)
        private set
    var liveReaderError by mutableStateOf<String?>(null)
        private set
    var liveReaderChallengeUrl by mutableStateOf<String?>(null)
        private set

    // Phase 4 P4-06: Story Spinner (session-only seen works, retry target)
    var spinnerBusy by mutableStateOf(false)
        private set
    private val spinnerSeenWorkIds = mutableSetOf<String>()
    private var spinnerRetryCategory: LiveCategory? = null
    private var spinnerGeneration = 0L

    // Live Details: Similar stories, Series, Author, and Download state
    private val detailsStack = mutableListOf<Pair<Work, Route>>()
    var similarStories by mutableStateOf<List<LiveSubmission>>(emptyList())
        private set
    var similarLoading by mutableStateOf(false)
        private set
    var similarError by mutableStateOf<String?>(null)
        private set
    var similarChallengeUrl by mutableStateOf<String?>(null)
        private set
    var selectedIsDownloaded by mutableStateOf(false)
        private set
    var detailsDownloadBusy by mutableStateOf(false)
        private set
    var detailsDownloadMessage by mutableStateOf<String?>(null)
        private set
    var detailsDownloadError by mutableStateOf<String?>(null)
        private set
    var detailsDownloadChallengeUrl by mutableStateOf<String?>(null)
        private set
    var detailsAvailabilityChecking by mutableStateOf(false)
        private set
    private var detailsRecoveryWorkId: String? = null
    var detailsAvailabilityBlockedReason by mutableStateOf<String?>(null)
        private set
    var detailsRetryAction by mutableStateOf(DetailsRecoveryAction.Download)
        private set
    private var detailsAvailabilityRequestId = 0L

    // Phase 5 P5-01.2/P5-01.4: durable download jobs and storage breakdown
    var downloadJobs by mutableStateOf<List<DownloadJob>>(emptyList())
        private set
    private var downloadChallengeUrls by mutableStateOf<Map<String, String>>(emptyMap())

    fun downloadChallengeUrlFor(workId: String): String? = downloadChallengeUrls[workId]

    var downloadStorage by mutableStateOf<DownloadStorageUsage?>(null)
        private set
    val activeDownloadJobs: List<DownloadJob>
        get() = downloadJobs.filter { isDownloadStateActive(it.state) }
    val downloadedIds: Set<String>
        get() = offline.mapTo(mutableSetOf()) { it.id }
    fun downloadJobFor(workId: String): DownloadJob? = downloadJobs.firstOrNull { it.workId == workId }
    private val preferenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val listenScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var listenState by mutableStateOf(listenController?.state?.value ?: ListenPlaybackState())
        private set
    var listenConsentSaveError by mutableStateOf(listenController?.consentSaveError?.value)
        private set
    val listenConsentRetryAvailable: Boolean get() = listenConsentSaveError != null
    var listenActiveRange by mutableStateOf<ListenActiveRange?>(null)
        private set
    var listenTimer by mutableStateOf(ListenTimerState())
        private set
    var listenTimerRemainingMs by mutableStateOf<Long?>(null)
        private set
    var listenEngines by mutableStateOf<List<SpeechEngineInstall>>(emptyList())
        private set
    var listenConsent by mutableStateOf(listenController?.consent?.value ?: ListenConsentState())
        private set
    var listenPreferences by mutableStateOf(listenController?.preferences?.value ?: ListenPreferences.Default)
        private set
    var listenDiscovering by mutableStateOf(false)
        private set
    var listenConsentPrompt by mutableStateOf(false)
    var listenFollowSuspended by mutableStateOf(false)
        private set
    var listenPreviewMessage by mutableStateOf<String?>(null)
    var listenNotificationsAllowed by mutableStateOf<Boolean?>(null)
        private set
    var listenAudioOutput by mutableStateOf<AudioOutputState?>(null)
        private set
    private var listenPreviewRequestToken = 0L
    private var listeningSettingsFrom: Route = Route.Reader
    var listenVoicePickerOpen by mutableStateOf(false)
        private set
    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val activeDownloadLoops = mutableMapOf<String, Long>()
    private val readerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var readerFetchJob: Job? = null
    private var readerFetchGeneration = 0L
    private var pendingReaderOpen: PendingReaderOpen? = null
    private val readerOpenOwnership = ReaderOpenOwnership()

    init {
        listenController?.let(::bindListenController)
    }

    private fun bindListenController(controller: ListenPlaybackController) {
        listenScope.launch {
            controller.state.collect { listenState = it }
        }
        listenScope.launch { controller.activeRange.collect { listenActiveRange = it } }
        listenScope.launch { controller.timer.collect { listenTimer = it } }
        listenScope.launch { controller.timerRemainingMs.collect { listenTimerRemainingMs = it } }
        listenScope.launch { controller.engines.collect { listenEngines = it } }
        listenScope.launch { controller.consent.collect { listenConsent = it } }
        listenScope.launch {
            controller.consentSaveError.collect { error ->
                listenConsentSaveError = error
                if (error != null) {
                    listenPreviewMessage = error
                } else if (listenNeedsConsentSaveRetry(listenPreviewMessage)) {
                    listenPreviewMessage = null
                }
            }
        }
        listenScope.launch { controller.preferences.collect { listenPreferences = it } }
        listenScope.launch { controller.discovering.collect { listenDiscovering = it } }
        listenScope.launch {
            controller.events.collect { event ->
                when (event) {
                    is ListenPlaybackEvent.Confirmed -> {
                        applyListenAnchor(event.workId, event.revisionId, event.readerEpoch, event.anchor, follow = true)
                    }
                    is ListenPlaybackEvent.PositionChanged -> {
                        applyListenAnchor(event.workId, event.revisionId, event.readerEpoch, event.anchor, follow = true)
                    }
                    is ListenPlaybackEvent.Stopped -> Unit
                }
            }
        }
    }

    private suspend fun applyListenAnchor(
        workId: String,
        revisionId: Long,
        readerEpoch: Long,
        anchor: ListenAnchor,
        follow: Boolean,
    ) {
        val current = reader ?: return
        if (current.work.id != workId || current.manifest.revisionId != revisionId) return
        if (readerEpoch != 0L && current.epoch != readerEpoch) return
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                val stored = repo.anchorForBlock(revisionId, anchor.ordinal, anchor.utf16Offset) ?: return@runCatching null
                if (stored.revisionId != revisionId || stored.ordinal != anchor.ordinal) return@runCatching null
                repo.savePosition(workId, stored)
                stored
            }.getOrNull()
        } ?: return
        runCatching { repo.getReadingState(workId) }.getOrNull()?.let { row ->
            readingStates = readingStates + (workId to row)
        }
        val latest = reader ?: return
        if (latest.work.id != workId || latest.manifest.revisionId != revisionId) return
        if (readerEpoch != 0L && latest.epoch != readerEpoch) return
        val offset = saved.utf16Offset.coerceAtLeast(0L)
        val shouldFollow = follow && listenState.follow && !listenFollowSuspended
        val nextSelectionGeneration = nextListenFollowSelectionGeneration(
            currentFocusOrdinal = latest.focusOrdinal ?: latest.selectedOrdinal,
            targetOrdinal = saved.ordinal,
            currentOffset = latest.passivePosition?.utf16Offset ?: latest.selectedOffset,
            targetOffset = offset,
            currentSelectionGeneration = latest.selectionGeneration,
        )
        reader = if (shouldFollow) {
            latest.copy(
                selectedOrdinal = saved.ordinal,
                selectedOffset = offset,
                focusOrdinal = saved.ordinal,
                passivePosition = ReaderPositionTarget(saved.ordinal, offset),
                passiveSinceSelection = true,
                restored = null,
                restoredAnchor = null,
                hasExplicitSelection = false,
                selectionGeneration = nextSelectionGeneration,
            )
        } else {
            latest
        }
        noteReaderActivity()
    }

    fun listenLanguageTag(): String = currentListenLanguageTag()

    private fun currentListenLanguageTag(): String =
        language.code.lowercase(java.util.Locale.ROOT)

    private fun buildListenDocument(): ListenDocument? {
        val current = reader ?: return null
        val window = current.window
        val loadedBlocks = if (window == null) current.blocks.associateBy { it.ordinal } else null
        val loader: (suspend (Long) -> com.litapp.data.Block?)? = if (window != null) {
            { ordinal -> loadReaderBlock(window, ordinal) }
        } else null
        return productionListenDocument(
            workId = current.work.id,
            revisionId = current.manifest.revisionId,
            blockCount = current.manifest.blockCount,
            partial = current.manifest.partial,
            pagesDone = current.manifest.pagesDone,
            pagesTotal = current.manifest.pagesTotal,
            loadedBlocks = loadedBlocks,
            chapters = current.manifest.chapters,
            languageTag = currentListenLanguageTag(),
            readerEpoch = current.epoch,
            loadBlock = loader,
        )
    }

    /** Shared explicit-vs-passive listener anchor for Reader toolbar callers. */
    fun currentListenAnchor(readerState: ReaderState? = reader): ListenAnchor {
        val current = readerState ?: return ListenAnchor(0L, 0L)
        return preferredReaderListenAnchor(
            hasExplicitSelection = current.hasExplicitSelection,
            passiveSinceSelection = current.passiveSinceSelection,
            selectedOrdinal = current.selectedOrdinal,
            selectedOffset = current.selectedOffset,
            passiveOrdinal = current.passivePosition?.ordinal,
            passiveOffset = current.passivePosition?.utf16Offset,
            focusOrdinal = current.focusOrdinal,
            restoredOrdinal = current.restored?.ordinal,
            restoredOffset = current.restored?.offset,
        )
    }

    private fun currentReaderListenAnchor(): ListenAnchor = currentListenAnchor()

    fun requestListenAtCurrentPassage() {
        val anchor = currentReaderListenAnchor()
        requestListenAt(anchor.ordinal, anchor.utf16Offset.toInt())
    }

    fun requestListenAtParagraph(ordinal: Long, offset: Int = 0) {
        requestListenAt(ordinal, offset)
    }

    private fun requestListenAt(ordinal: Long, offset: Int) {
        val controller = listenController ?: run {
            listenPreviewMessage = "Narration isn't available right now."
            return
        }
        if (reader == null) return
        listenPreviewRequestToken += 1
        listenPreviewMessage = null
        if (listenConsent.approvedEngines.isEmpty()) {
            listenConsentPrompt = true
            return
        }
        startListenAt(ordinal, offset)
    }

    fun answerListenConsent(choice: ListenConsentChoice) {
        listenConsentPrompt = false
        val controller = listenController
        if (choice == ListenConsentChoice.Cancel || controller == null) return
        val saved = controller.applyConsentChoice(choice)
        listenConsent = controller.consent.value
        if (!saved) {
            listenPreviewMessage = controller.consentSaveError.value
                ?: controller.state.value.message
                ?: "Consent couldn't be saved. Check storage and try again."
            return
        }
        // Consent and playback are separate actions: the user must deliberately start narration next.
        listenPreviewMessage = null
    }

    fun dismissListenConsentPrompt() {
        listenConsentPrompt = false
    }

    private fun startListenAt(ordinal: Long, offset: Int) {
        val current = reader ?: return
        val controller = listenController ?: return
        val document = buildListenDocument() ?: return
        listenFollowSuspended = false
        controller.start(document, ListenAnchor(ordinal, offset.coerceAtLeast(0).toLong()))
    }

    fun stopListening() {
        listenPreviewRequestToken += 1
        listenController?.stop()
        listenFollowSuspended = false
        listenPreviewMessage = null
    }

    fun pauseListening() = listenController?.pause()
    fun resumeListening() = listenController?.resume()
    fun retryListening() = listenController?.retry()
    fun nextListenSentence() = listenController?.nextSentence()
    fun previousListenSentence() = listenController?.previousSentence()
    fun nextListenParagraph() = listenController?.nextParagraph()
    fun previousListenParagraph() = listenController?.previousParagraph()

    fun setListenRate(rate: Float) {
        listenController?.setRate(rate)
        listenPreferences = listenController?.preferences?.value ?: listenPreferences
    }

    fun setListenPitch(pitch: Float) {
        listenController?.setPitch(pitch)
        listenPreferences = listenController?.preferences?.value ?: listenPreferences
    }

    fun setListenFollow(follow: Boolean) {
        val controller = listenController
        val saved = controller?.setFollow(follow) ?: true
        listenPreferences = controller?.preferences?.value ?: listenPreferences
        if (controller == null) {
            if (follow) listenFollowSuspended = false
            return
        }
        if (saved && follow && controller.preferences.value.follow == follow) {
            listenFollowSuspended = false
        }
    }

    fun setListenHeadphonesOnly(enabled: Boolean) {
        listenController?.setHeadphonesOnly(enabled)
        listenPreferences = listenController?.preferences?.value ?: listenPreferences
    }

    fun setListenTimer(option: ListenTimerOption) {
        listenController?.setTimer(option)
    }

    fun discoverListenEngines(force: Boolean = false) {
        listenController?.discoverEngines(force, localeTag = listenLanguageTag())
    }

    fun approveListenEngine(enginePackage: String) {
        val controller = listenController ?: return
        val saved = controller.approveEngine(enginePackage)
        listenConsent = controller.consent.value
        listenPreviewMessage = if (saved) null else (controller.consentSaveError.value ?: controller.state.value.message)
    }

    fun revokeListenEngine(enginePackage: String) {
        val controller = listenController ?: return
        val saved = controller.revokeEngine(enginePackage)
        listenConsent = controller.consent.value
        listenPreviewMessage = if (saved) null else (controller.consentSaveError.value ?: controller.state.value.message)
    }

    fun setListenLocalOnly(localOnly: Boolean) {
        val controller = listenController ?: return
        val saved = controller.setLocalOnly(localOnly)
        listenConsent = controller.consent.value
        listenPreviewMessage = if (saved) null else (controller.consentSaveError.value ?: controller.state.value.message)
    }

    fun retryPendingListenConsentSave() {
        val controller = listenController ?: return
        val saved = controller.retryPendingConsentSave()
        listenConsent = controller.consent.value
        listenPreviewMessage = if (saved) null else (controller.consentSaveError.value ?: controller.state.value.message)
    }

    fun setListenEngineOnline(enginePackage: String, approved: Boolean) {
        val controller = listenController ?: return
        val saved = controller.setEngineOnlineApproval(enginePackage, approved)
        listenConsent = controller.consent.value
        listenPreviewMessage = if (saved) null else (controller.consentSaveError.value ?: controller.state.value.message)
    }

    fun updateListenRouteEntries(localeTag: String, entries: List<ListenPreferenceEntry>) {
        val controller = listenController ?: return
        controller.updateRouteEntries(localeTag, entries)
        listenPreferences = controller.preferences.value
        val message = controller.state.value.message
        if (message != null && message.contains("couldn't be saved")) {
            listenPreviewMessage = message
        } else if (message == null) {
            listenPreviewMessage = null
        }
    }

    fun applyListenVoice(localeTag: String, route: SpeechRoute): ListenVoiceApplyOutcome {
        val controller = listenController ?: return ListenVoiceApplyOutcome.Invalid
        val outcome = controller.applyNarrativeVoice(localeTag, route)
        listenPreferences = controller.preferences.value
        listenState = controller.state.value
        if (outcome == ListenVoiceApplyOutcome.Applied || outcome == ListenVoiceApplyOutcome.Unchanged) {
            listenPreviewRequestToken += 1
            listenPreviewMessage = null
        } else if (outcome == ListenVoiceApplyOutcome.SaveFailed) {
            listenPreviewMessage = controller.state.value.message
                ?: "Voice selection couldn't be saved. Check storage and try again."
        }
        return outcome
    }

    fun refreshListenEnvironment() {
        val controller = listenController
        listenNotificationsAllowed = controller?.notificationsAllowed()
        listenAudioOutput = controller?.currentAudioOutput()
    }

    fun openListeningSettings(from: Route = tab) {
        listeningSettingsFrom = if (from == Route.ListeningSettings) Route.Reader else from
        listenVoicePickerOpen = false
        tab = Route.ListeningSettings
    }

    fun openListenVoicePicker() {
        listenVoicePickerOpen = true
    }

    fun closeListenVoicePicker() {
        listenVoicePickerOpen = false
        cancelListenPreview()
    }

    fun resetListenRoutePreferences(localeTag: String) {
        val controller = listenController ?: return
        controller.resetRoutePreferences(localeTag)
        listenPreferences = controller.preferences.value
        val message = controller.state.value.message
        if (message != null && message.contains("couldn't be reset")) {
            listenPreviewMessage = message
        } else if (message == null) {
            listenPreviewMessage = null
        }
    }

    fun previewListenVoice(route: SpeechRoute) {
        val controller = listenController ?: run {
            listenPreviewMessage = "Narration isn't available right now."
            return
        }
        val token = ++listenPreviewRequestToken
        listenPreviewMessage = "Previewing ${route.engineLabel}."
        controller.previewVoice(route) { ok, message ->
            if (token == listenPreviewRequestToken) {
                listenPreviewMessage = if (ok) "Preview finished." else message ?: "The voice preview failed."
            }
        }
    }

    fun cancelListenPreview() {
        listenPreviewRequestToken += 1
        listenController?.cancelPreview()
        listenPreviewMessage = null
    }

    fun suspendListenFollow() {
        if (!listenFollowSessionIsLive(listenState.workId, listenState.status)) return
        listenFollowSuspended = true
    }

    fun resumeListenFollow() {
        listenFollowSuspended = false
        val current = reader ?: return
        val range = listenActiveRange ?: listenState.segmentOrdinal?.let { ordinal ->
            ListenActiveRange(ordinal, listenState.segmentOffset, listenState.segmentOffset)
        } ?: return
        reader = current.copy(
            selectedOrdinal = range.ordinal,
            selectedOffset = range.startOffset.toLong(),
            focusOrdinal = range.ordinal,
            passivePosition = ReaderPositionTarget(range.ordinal, range.startOffset.toLong()),
            passiveSinceSelection = true,
            restored = null,
            restoredAnchor = null,
            hasExplicitSelection = false,
            // Explicit return to narration is a programmatic jump; reject older pending samples once.
            selectionGeneration = current.selectionGeneration + 1,
        )
    }

    private fun stopListeningForContentChange() {
        listenController?.stop()
        listenFollowSuspended = false
    }

    fun loadNextPartialPageForListening() {
        if (listenState.status != ListenPlaybackStatus.Gap) return
        val current = reader ?: return
        if (!isPartialPageRevision(current.manifest.partial, current.manifest.pagesDone, current.manifest.pagesTotal)) return
        readerScope.launch { retryPartialReaderFetch() }
    }

    var liveSeriesTitle by mutableStateOf("")
        private set
    var liveSeriesId by mutableStateOf<Int?>(null)
        private set
    var liveSeriesWorks by mutableStateOf<List<LiveSubmission>>(emptyList())
        private set
    var liveSeriesMeta by mutableStateOf<LiveSeriesMeta?>(null)
        private set
    var liveSeriesLoading by mutableStateOf(false)
        private set
    var liveSeriesError by mutableStateOf<String?>(null)
        private set
    var liveSeriesChallengeUrl by mutableStateOf<String?>(null)
        private set
    var seriesInfoCache by mutableStateOf<Map<Int, LiveSeriesInfo>>(emptyMap())
        private set
    var seriesInfoStates by mutableStateOf<Map<Int, SeriesInfoLoadState>>(emptyMap())
        private set
    private val seriesInfoGenerations = mutableMapOf<Int, Long>()

    fun seriesInfoFor(seriesId: Int): LiveSeriesInfo? = seriesInfoCache[seriesId]

    fun seriesInfoStateFor(seriesId: Int): SeriesInfoLoadState? = seriesInfoStates[seriesId]

    suspend fun loadSeriesInfo(
        seriesId: Int,
        title: String,
        seed: LiveSeriesInfo? = null,
        force: Boolean = false,
    ) {
        if (seriesId <= 0) return
        val existingState = seriesInfoStates[seriesId]
        if (!force && existingState != null &&
            (existingState.loading || existingState.loaded || existingState.offline ||
                existingState.error != null || existingState.challengeUrl != null)
        ) return
        val cached = seriesInfoCache[seriesId]
        val client = apiClient
        if (client == null) {
            if (cached == null) {
                seriesInfoStates = seriesInfoStates + (
                    seriesId to SeriesInfoLoadState(
                        offline = true,
                        error = "Series details unavailable offline.",
                    )
                )
            }
            return
        }
        val requestGeneration = (seriesInfoGenerations[seriesId] ?: 0L) + 1L
        seriesInfoGenerations[seriesId] = requestGeneration
        val fallbackState = existingState?.takeIf { !it.loading } ?: SeriesInfoLoadState()
        seriesInfoStates = seriesInfoStates + (seriesId to SeriesInfoLoadState(loading = true))
        try {
            val res = withContext(Dispatchers.IO) { client.fetchSeriesWorks(seriesId) }
            if (seriesInfoGenerations[seriesId] != requestGeneration) return
            val base = seed?.takeIf { it.id == seriesId }
                ?: cached
                ?: liveSubmissions.values.firstNotNullOfOrNull { sub ->
                    sub.series?.takeIf { it.id == seriesId }
                }
            when (res) {
                is LiveResult.Ok -> {
                    cacheLiveSubmissions(res.value)
                    val worksItems = res.value.map { sub ->
                        LiveSeriesItem(id = sub.id, title = sub.title, slug = sub.slug)
                    }
                    val items = (worksItems + base?.items.orEmpty())
                        .filter { it.id > 0 && it.slug.isNotBlank() }
                        .distinctBy { it.id }
                    val merged = LiveSeriesInfo(
                        id = seriesId,
                        title = title.ifBlank { base?.title.orEmpty() },
                        url = base?.url.orEmpty(),
                        order = base?.order.orEmpty(),
                        items = items,
                    )
                    seriesInfoCache = seriesInfoCache + (seriesId to merged)
                    seriesInfoStates = seriesInfoStates + (seriesId to SeriesInfoLoadState(loaded = true))
                }
                is LiveResult.ChallengeRequired -> {
                    seriesInfoStates = seriesInfoStates + (
                        seriesId to SeriesInfoLoadState(error = res.message, challengeUrl = res.verifyUrl)
                    )
                }
                is LiveResult.Offline -> {
                    seriesInfoStates = seriesInfoStates + (
                        seriesId to SeriesInfoLoadState(
                            offline = true,
                            error = if (cached == null) "Series details unavailable offline." else null,
                        )
                    )
                }
                is LiveResult.Unauthorized -> {
                    seriesInfoStates = seriesInfoStates + (
                        seriesId to SeriesInfoLoadState(error = res.message)
                    )
                }
                is LiveResult.RateLimited -> {
                    seriesInfoStates = seriesInfoStates + (
                        seriesId to SeriesInfoLoadState(error = res.message)
                    )
                }
                is LiveResult.NotFound -> {
                    seriesInfoStates = seriesInfoStates + (
                        seriesId to SeriesInfoLoadState(error = res.message)
                    )
                }
                is LiveResult.Unavailable -> {
                    seriesInfoStates = seriesInfoStates + (
                        seriesId to SeriesInfoLoadState(error = res.message)
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (seriesInfoGenerations[seriesId] == requestGeneration &&
                seriesInfoStates[seriesId]?.loading == true
            ) {
                seriesInfoStates = seriesInfoStates + (seriesId to fallbackState)
            }
        }
    }

    fun currentLiveSeriesInfo(): LiveSeriesInfo? {
        val id = liveSeriesId ?: return null
        val cached = seriesInfoCache[id]
        val known = liveSubmissions.values.firstNotNullOfOrNull { sub ->
            sub.series?.takeIf { it.id == id }
        }
        val selectedSeries = selected?.let { liveSubmissions[it.id]?.series }
            ?.takeIf { it.id == id }
        val order = listOfNotNull(
            selectedSeries?.order?.takeIf { it.isNotEmpty() },
            cached?.order?.takeIf { it.isNotEmpty() },
            known?.order?.takeIf { it.isNotEmpty() },
            liveSeriesFallbackOrder.takeIf { it.isNotEmpty() },
        ).firstOrNull().orEmpty()
        val items = (
            liveSeriesWorks.map { LiveSeriesItem(it.id, it.title, it.slug) } +
                cached?.items.orEmpty() +
                known?.items.orEmpty() +
                selectedSeries?.items.orEmpty()
            ).filter { it.id > 0 && it.slug.isNotBlank() }.distinctBy { it.id }
        return LiveSeriesInfo(
            id = id,
            title = liveSeriesTitle.ifBlank { liveSeriesMeta?.title.orEmpty() }
                .ifBlank { cached?.title.orEmpty() }
                .ifBlank { known?.title.orEmpty() },
            url = cached?.url.orEmpty().ifBlank { known?.url.orEmpty() },
            order = order,
            items = items,
        )
    }

    suspend fun openSeriesItem(item: LiveSeriesItem) {
        val request = beginReaderOpen(loading = false)
        try {
            liveReaderError = null
            liveReaderChallengeUrl = null
            lastAttemptedLiveSubmission = null
            lastSharedStorySlug = null
            lastSeriesRetryItem = item
            val workId = seriesWorkId(item)
            liveSubmissions[workId]?.let { cachedSubmission ->
                openStoryFromSubmission(cachedSubmission)
                return
            }
            val localManifest = runCatching {
                withContext(Dispatchers.IO) { repo.openReader(workId) }
            }.getOrNull()
            if (!isReaderOpenCurrent(request)) return
            val localWork = runCatching {
                withContext(Dispatchers.IO) { repo.openWork(workId) }
            }.getOrNull()
            if (!isReaderOpenCurrent(request)) return
            if (localManifest != null && localManifest.blockCount > 0L && localWork != null) {
                liveReaderError = null
                liveReaderChallengeUrl = null
                lastSeriesRetryItem = null
                openStoryFromWork(localWork)
                return
            }
            if (apiClient == null || item.slug.isBlank()) {
                liveReaderChallengeUrl = null
                liveReaderError = "This part isn't saved offline. Connect and try again."
                return
            }
            startOpenTiming("series_part")
            setReaderOpenLoading(request, true)
            liveReaderError = null
            liveReaderChallengeUrl = null
            val result = openLiveProgressive(
                submission = null,
                slug = item.slug,
                cacheBeforeFetch = false,
                request = request,
            )
            if (!isReaderOpenCurrent(request) || result.cancelled) return
            if (!result.opened) {
                liveReaderChallengeUrl = result.challengeUrl
                liveReaderError = result.message ?: "Could not open this story."
            } else {
                liveReaderError = null
                liveReaderChallengeUrl = null
                lastSeriesRetryItem = null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            finishReaderOpen(request)
        }
    }

    var liveAuthorProfile by mutableStateOf<LiveAuthorProfile?>(null)
        private set
    var liveAuthorWorks by mutableStateOf<List<LiveSubmission>>(emptyList())
        private set
    var liveAuthorPage by mutableStateOf(1)
        private set
    var liveAuthorTotalPages by mutableStateOf(1)
        private set
    var liveAuthorLoading by mutableStateOf(false)
        private set
    var liveAuthorError by mutableStateOf<String?>(null)
        private set
    var liveAuthorChallengeUrl by mutableStateOf<String?>(null)
        private set
    private var authorFrom by mutableStateOf(Route.Details)
    private var liveSeriesReturnTo by mutableStateOf(Route.Details)
    private var liveSeriesFallbackOrder: List<Int> = emptyList()
    private var liveSeriesGeneration = 0
    private var liveAuthorGeneration = 0L
    private var similarGeneration = 0L
    var quickSheetAuthor by mutableStateOf<LiveAuthorProfile?>(null)
        private set

    // Phase 2 Discovery Expansion: Tags Hub (DE-04)
    var tagsHubPeriod by mutableStateOf(LivePeriod.All)
        private set
    var tagsHubTags by mutableStateOf<List<LiveTag>>(emptyList())
        private set
    var tagsHubAvailablePeriods by mutableStateOf<Set<LivePeriod>>(LivePeriod.entries.toSet())
        private set
    var tagsHubQuery by mutableStateOf("")
        private set
    var tagsHubSort by mutableStateOf(TagSort.MostUsed)
        private set
    var tagsHubMultiSelect by mutableStateOf(false)
        private set
    var tagsHubSelectedTags by mutableStateOf<Set<String>>(emptySet())
        private set
    var tagsHubLoading by mutableStateOf(false)
        private set
    var tagsHubError by mutableStateOf<String?>(null)
        private set
    var tagsHubChallengeUrl by mutableStateOf<String?>(null)
        private set
    private var tagsHubGeneration = 0L

    // Phase 2 Discovery Expansion: Authors Hub (DE-05 / DE-06)
    var authorsHubTab by mutableStateOf(AuthorsHubTab.Top)
        private set
    var authorsHubPeriod by mutableStateOf(LivePeriod.Month)
        private set
    var authorsHubQuery by mutableStateOf("")
        private set
    var authorsHubGender by mutableStateOf<String?>(null)
        private set
    var authorsHubItems by mutableStateOf<List<LiveAuthorDirectoryItem>>(emptyList())
        private set
    var authorsHubPage by mutableStateOf(1)
        private set
    var authorsHubTotalPages by mutableStateOf(1)
        private set
    var authorsHubLoading by mutableStateOf(false)
        private set
    var authorsHubError by mutableStateOf<String?>(null)
        private set
    var authorsHubQueryError by mutableStateOf<String?>(null)
        private set
    var authorsHubChallengeUrl by mutableStateOf<String?>(null)
        private set
    private var authorsHubGeneration = 0L
    private var authorsHubLoadedGender: String? = null

    // Phase 2 Discovery Expansion: Contests Hub (DE-07)
    var contestsItems by mutableStateOf<List<LiveSubmission>>(emptyList())
        private set
    var contestsCategoryId by mutableStateOf<Int?>(null)
        private set
    var contestsSort by mutableStateOf(LiveSearchSort.DateDesc)
        private set
    var contestsPage by mutableStateOf(1)
        private set
    var contestsTotalPages by mutableStateOf(1)
        private set
    var contestsLoading by mutableStateOf(false)
        private set
    var contestsError by mutableStateOf<String?>(null)
        private set
    var contestsChallengeUrl by mutableStateOf<String?>(null)
        private set
    private var contestsGeneration = 0L

    // Phase 4 P4-02: Global New Stories Hub
    private var newStoriesPagination by mutableStateOf(NewStoriesPaginationPolicy.initialState())
    val newStoriesItems: List<LiveSubmission> get() = newStoriesPagination.items
    val newStoriesPage: Int get() = newStoriesPagination.page
    val newStoriesTotalPages: Int get() = newStoriesPagination.totalPages
    val newStoriesTotal: Int get() = newStoriesPagination.total
    val newStoriesLoading: Boolean get() = newStoriesPagination.loading
    val newStoriesError: String? get() = newStoriesPagination.error
    val newStoriesChallengeUrl: String? get() = newStoriesPagination.challengeUrl
    val newStoriesScrollToTopRequest: Long get() = newStoriesPagination.scrollToTopRequest

    // Phase 4 P4-04: Read-only Story Comments
    var commentsStorySlug by mutableStateOf("")
        private set
    var commentsStoryTitle by mutableStateOf("")
        private set
    var commentsItems by mutableStateOf<List<LiveComment>>(emptyList())
        private set
    var commentsPage by mutableStateOf(1)
        private set
    var commentsLastPage by mutableStateOf(1)
        private set
    var commentsTotal by mutableStateOf(0)
        private set
    var commentsSort by mutableStateOf(CommentSort.OldestFirst)
        private set
    var commentsLoading by mutableStateOf(false)
        private set
    var commentsError by mutableStateOf<String?>(null)
        private set
    var commentsChallengeUrl by mutableStateOf<String?>(null)
        private set
    private var storyCommentsFrom by mutableStateOf(Route.Details)
    private var commentsGeneration = 0L
    private var commentsPendingRequest: Pair<Int, Boolean> = 1 to false

    // Phase 4 P4-08: Help & editorial browser-backed hubs
    private var helpFrom by mutableStateOf(Route.Library)

    fun openHelpEditorial(from: Route = tab) {
        helpFrom = from
        tab = Route.HelpEditorial
    }

    fun openAppearance(from: Route = tab) {
        appearanceFrom = if (from == Route.Appearance) appearanceFrom else from
        tabState = Route.Appearance
    }

    fun openSettings(from: Route = tab) {
        settingsFrom = if (from == Route.Settings) settingsFrom else from
        tab = Route.Settings
    }

    fun openPrivacy(from: Route = tab) {
        privacyFrom = if (from == Route.Privacy) privacyFrom else from
        tab = Route.Privacy
    }

    fun openOffline(from: Route = tab) {
        offlineFrom = if (from == Route.Offline) offlineFrom else from
        tab = Route.Offline
    }

    fun openReaderSettings(from: Route = Route.Reader) {
        readerSettingsFrom = if (from == Route.ReaderSettings) readerSettingsFrom else from
        tab = Route.ReaderSettings
    }

    fun settingsOriginRoute(): Route = settingsFrom
    fun privacyOriginRoute(): Route = privacyFrom
    fun readerSettingsOriginRoute(): Route = readerSettingsFrom
    fun appearanceOriginRoute(): Route = appearanceFrom
    fun filtersOriginRoute(): Route = filtersFrom
    fun authorOriginRoute(): Route = authorFrom
    fun liveSeriesOriginRoute(): Route = liveSeriesReturnTo

    suspend fun loadQuickSheetAuthor(authorId: Int, authorName: String) {
        if (authorId <= 0) return
        val cached = liveAuthorProfile
        if (cached != null && cached.userId == authorId) {
            quickSheetAuthor = cached
            return
        }
        quickSheetAuthor = LiveAuthorProfile(authorId, authorName, "", 0, 0)
        val client = apiClient ?: return
        when (val res = withContext(Dispatchers.IO) { client.fetchAuthorProfile(authorId) }) {
            is LiveResult.Ok -> quickSheetAuthor = res.value
            else -> Unit
        }
    }

    /** NX-11: switch the in-place Browse home tab; loads only when that surface has no data yet. */
    suspend fun chooseBrowseHomeMode(mode: BrowseHomeMode) {
        if (browseHomeMode != mode) {
            browseHomeMode = mode
            collapseBrowseHomeStoryInfo()
        }
        when (mode) {
            BrowseHomeMode.New -> Unit
            BrowseHomeMode.TopStories -> {
                if (BrowseHomePolicy.shouldLoadTopStories(
                        activeLiveCategory?.id,
                        liveFeedItems.isNotEmpty(),
                        liveFeedLoading,
                        liveFeedError,
                        liveFeedChallengeUrl,
                    )
                ) {
                    openBrowseTopStories()
                }
            }
            BrowseHomeMode.Categories -> {
                if (BrowseHomePolicy.shouldLoadCategories(
                        liveCategories.isNotEmpty(),
                        liveCategoriesLoading,
                        liveCategoriesError,
                        liveBrowseChallengeUrl,
                    )
                ) {
                    loadLiveBrowse()
                }
            }
            BrowseHomeMode.Tags -> {
                if (BrowseHomePolicy.shouldLoadTags(
                        tagsHubTags.isNotEmpty(),
                        tagsHubLoading,
                        tagsHubError,
                        tagsHubChallengeUrl,
                    )
                ) {
                    loadTagsHub(tagsHubPeriod)
                }
            }
        }
    }

    /** Top-level Back: leave the selected home tab for New before exiting Browse. */
    fun returnBrowseHomeToNew(): Boolean {
        if (browseHomeMode == BrowseHomeMode.New) return false
        browseHomeMode = BrowseHomeMode.New
        collapseBrowseHomeStoryInfo()
        return true
    }

    /** Initial/language-change load for the Reading Desk home: New feed and categories/tags in parallel. */
    suspend fun loadBrowseHome() {
        if (apiClient == null) return
        coroutineScope {
            val newStoriesLoad = async { loadNewStoriesPage(newStoriesPage.coerceAtLeast(1)) }
            val browseLoad = async { loadLiveBrowse() }
            newStoriesLoad.await()
            browseLoad.await()
        }
    }

    private fun allCategoriesPlaceholder(): LiveCategory =
        LiveCategory(id = 0, name = "All categories", pageUrl = "", submissionCount = 0, type = "story")

    /** NX-11 Top Stories home tab loads in place without leaving the Browse root. */
    suspend fun openBrowseTopStories() {
        openLiveCategoryFeed(
            allCategoriesPlaceholder(),
            order = LiveFeedOrder.MostRead,
            period = LivePeriod.Month,
            navigate = false,
        )
    }

    /** Retry the home Top Stories feed preserving its order/period while staying on Browse. */
    suspend fun reloadLiveFeedInPlace() {
        val category = activeLiveCategory ?: return
        liveFeedRawPopularItems = emptyList()
        liveFeedItems = emptyList()
        liveFeedPage = 1
        liveFeedTotalPages = 1
        liveFeedError = null
        liveFeedChallengeUrl = null
        fetchLiveCategoryPage(category, liveFeedOrder, liveFeedPeriod, page = 1, append = false)
    }

    /** All hubs Story Spinner: use the existing random-in-category endpoint with a loaded category. */
    suspend fun spinRandomStoryFromBrowse() {
        val category = liveCategories.filter { it.id > 0 }.randomOrNull()
        if (category == null) {
            val request = beginReaderOpen(loading = false)
            liveReaderChallengeUrl = null
            liveReaderError = "Open Categories and pick a category to spin a story."
            finishReaderOpen(request)
            return
        }
        spinRandomStory(category)
    }

    suspend fun loadNewStoriesPage(page: Int) {
        val client = apiClient ?: return
        val (pending, request) = NewStoriesPaginationPolicy.beginRequest(newStoriesPagination, page)
        newStoriesPagination = pending
        val res = try {
            withContext(Dispatchers.IO) { client.fetchNewStories(request.page) }
        } catch (cancelled: CancellationException) {
            newStoriesPagination = NewStoriesPaginationPolicy.cancelRequest(newStoriesPagination, request)
            throw cancelled
        } catch (_: Exception) {
            if (NewStoriesPaginationPolicy.isCurrent(newStoriesPagination, request)) {
                newStoriesPagination = NewStoriesPaginationPolicy.completeRequest(
                    newStoriesPagination,
                    request,
                    NewStoriesLoadOutcome.Failure("Could not read new stories."),
                )
            }
            return
        }
        if (!NewStoriesPaginationPolicy.isCurrent(newStoriesPagination, request)) return
        val outcome = when (res) {
            is LiveResult.Ok -> {
                cacheLiveSubmissions(res.value.items)
                NewStoriesLoadOutcome.Success(
                    items = res.value.items,
                    page = res.value.page,
                    totalPages = res.value.totalPages,
                    total = res.value.total,
                )
            }
            is LiveResult.ChallengeRequired -> NewStoriesLoadOutcome.Failure(res.message, res.verifyUrl)
            is LiveResult.Offline -> NewStoriesLoadOutcome.Failure(res.message)
            is LiveResult.Unauthorized -> NewStoriesLoadOutcome.Failure(res.message)
            is LiveResult.RateLimited -> NewStoriesLoadOutcome.Failure(res.message)
            is LiveResult.NotFound -> NewStoriesLoadOutcome.Failure(res.message)
            is LiveResult.Unavailable -> NewStoriesLoadOutcome.Failure(res.message)
        }
        newStoriesPagination = NewStoriesPaginationPolicy.completeRequest(
            newStoriesPagination,
            request,
            outcome,
        )
    }

    internal suspend fun retryNewStories() {
        loadNewStoriesPage(NewStoriesPaginationPolicy.retryTargetPage(newStoriesPagination))
    }

    internal fun newStoriesVerificationSession(): NewStoriesVerificationSession =
        NewStoriesPaginationPolicy.beginVerification(newStoriesPagination)

    internal suspend fun recoverNewStoriesAfterVerification(session: NewStoriesVerificationSession) {
        val target = NewStoriesPaginationPolicy.verificationTargetPage(newStoriesPagination, session) ?: return
        loadNewStoriesPage(target)
    }

    suspend fun openStoryComments(slug: String, storyTitle: String, from: Route = tab) {
        val cleanSlug = slug.trim().trim('/')
        if (cleanSlug.isEmpty()) return
        commentsStorySlug = cleanSlug
        commentsStoryTitle = storyTitle.trim()
        storyCommentsFrom = from
        commentsSort = CommentSort.OldestFirst
        commentsItems = emptyList()
        commentsPage = 1
        commentsLastPage = 1
        commentsTotal = 0
        commentsError = null
        commentsChallengeUrl = null
        commentsPendingRequest = 1 to false
        tab = Route.StoryComments
        loadStoryCommentsPage(1, append = false)
    }

    suspend fun loadStoryCommentsPage(page: Int, append: Boolean) {
        val client = apiClient ?: return
        val slug = commentsStorySlug
        if (slug.isBlank()) return
        val safePage = page.coerceAtLeast(1)
        val gen = ++commentsGeneration
        commentsPendingRequest = safePage to append
        commentsLoading = true
        commentsError = null
        commentsChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) { client.fetchStoryComments(slug, safePage) }
            if (gen != commentsGeneration) return
            when (res) {
                is LiveResult.Ok -> {
                    commentsItems = if (append) {
                        (commentsItems + res.value.items).distinctBy { it.id }
                    } else {
                        res.value.items
                    }
                    commentsPage = res.value.page
                    commentsLastPage = res.value.lastPage
                    commentsTotal = res.value.total
                }
                is LiveResult.ChallengeRequired -> {
                    commentsChallengeUrl = res.verifyUrl
                    commentsError = res.message
                }
                is LiveResult.Offline -> commentsError = res.message
                is LiveResult.Unauthorized -> commentsError = res.message
                is LiveResult.RateLimited -> commentsError = res.message
                is LiveResult.NotFound -> commentsError = res.message
                is LiveResult.Unavailable -> commentsError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == commentsGeneration) commentsLoading = false
        }
    }

    suspend fun loadMoreStoryComments() {
        if (commentsLoading || commentsPage >= commentsLastPage || commentsStorySlug.isBlank()) return
        loadStoryCommentsPage(commentsPage + 1, append = true)
    }

    suspend fun retryStoryComments() {
        if (commentsLoading || commentsStorySlug.isBlank()) return
        val (page, append) = when {
            commentsItems.isEmpty() -> 1 to false
            commentsPage < commentsLastPage -> {
                val pending = commentsPendingRequest
                if (pending.second && pending.first == commentsPage + 1) pending
                else (commentsPage + 1) to true
            }
            else -> 1 to false
        }
        loadStoryCommentsPage(page, append)
    }

    fun setCommentSort(sort: CommentSort) {
        commentsSort = sort
    }

    suspend fun loadTagsHub(period: LivePeriod): Boolean {
        val client = apiClient ?: return false
        val gen = ++tagsHubGeneration
        tagsHubPeriod = period
        tagsHubLoading = true
        tagsHubError = null
        tagsHubChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) {
                client.fetchPopularTagsWithMeta(limit = 500, period = period, languageId = languageId)
            }
            if (gen != tagsHubGeneration) return false
            return when (res) {
                is LiveResult.Ok -> {
                    tagsHubTags = res.value.tags
                    tagsHubAvailablePeriods = res.value.availablePeriods
                    true
                }
                is LiveResult.ChallengeRequired -> {
                    tagsHubChallengeUrl = res.verifyUrl
                    tagsHubError = res.message
                    false
                }
                is LiveResult.Offline -> {
                    tagsHubError = res.message
                    false
                }
                is LiveResult.Unauthorized -> {
                    tagsHubError = res.message
                    false
                }
                is LiveResult.RateLimited -> {
                    tagsHubError = res.message
                    false
                }
                is LiveResult.NotFound -> {
                    tagsHubTags = emptyList()
                    true
                }
                is LiveResult.Unavailable -> {
                    tagsHubError = res.message
                    false
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == tagsHubGeneration) tagsHubLoading = false
        }
    }

    suspend fun setTagsHubPeriod(period: LivePeriod) {
        if (period == tagsHubPeriod && tagsHubTags.isNotEmpty()) return
        val previousPeriod = tagsHubPeriod
        val previousTags = tagsHubTags
        fun revertIfRetained() {
            if (tagsHubTags == previousTags && previousTags.isNotEmpty() && tagsHubPeriod == period) {
                tagsHubPeriod = previousPeriod
            }
        }
        try {
            val loaded = loadTagsHub(period)
            if (!loaded) revertIfRetained()
        } catch (cancelled: CancellationException) {
            revertIfRetained()
            throw cancelled
        }
    }

    fun editTagsHubQuery(value: String) {
        tagsHubQuery = value
    }

    fun chooseTagsHubSort(sort: TagSort) {
        tagsHubSort = sort
    }

    fun toggleTagsHubMultiSelect() {
        tagsHubMultiSelect = !tagsHubMultiSelect
        if (!tagsHubMultiSelect) tagsHubSelectedTags = emptySet()
    }

    fun clearSelectedTags() {
        tagsHubSelectedTags = emptySet()
    }

    fun toggleTagSelection(tag: String) {
        tagsHubSelectedTags = if (tag in tagsHubSelectedTags) {
            tagsHubSelectedTags - tag
        } else {
            tagsHubSelectedTags + tag
        }
    }

    suspend fun openAuthorsHub() {
        tab = Route.AuthorsHub
        if (authorsHubItems.isEmpty() && !authorsHubLoading && authorsHubTab != AuthorsHubTab.Search) {
            reloadAuthorsHub()
        }
    }

    suspend fun setAuthorsHubTab(newTab: AuthorsHubTab) {
        if (authorsHubTab == newTab && authorsHubItems.isNotEmpty()) return
        authorsHubGeneration++
        authorsHubLoading = false
        authorsHubTab = newTab
        authorsHubItems = emptyList()
        authorsHubPage = 1
        authorsHubTotalPages = 1
        authorsHubError = null
        authorsHubQueryError = null
        authorsHubChallengeUrl = null
        if (newTab != AuthorsHubTab.Search || authorsHubQuery.isNotBlank()) {
            reloadAuthorsHub()
        }
    }

    suspend fun setAuthorsHubPeriod(period: LivePeriod) {
        if (authorsHubTab != AuthorsHubTab.Top) {
            authorsHubPeriod = period
            return
        }
        if (period == authorsHubPeriod && authorsHubItems.isNotEmpty() &&
            authorsHubError == null && authorsHubChallengeUrl == null
        ) return
        val previousPeriod = authorsHubPeriod
        val previousItems = authorsHubItems
        authorsHubPeriod = period
        fun revertIfRetained() {
            if (authorsHubItems == previousItems && previousItems.isNotEmpty() &&
                authorsHubPeriod == period
            ) {
                authorsHubPeriod = previousPeriod
            }
        }
        try {
            val loaded = fetchAuthorsHubPage(page = 1, append = false)
            if (!loaded) revertIfRetained()
        } catch (cancelled: CancellationException) {
            revertIfRetained()
            throw cancelled
        }
    }

    fun editAuthorsHubQuery(value: String) {
        authorsHubQuery = value
        authorsHubQueryError = null
    }

    suspend fun setAuthorsHubGender(genderCode: String?) {
        val loadedGender = authorsHubLoadedGender
        authorsHubGender = genderCode
        if (authorsHubTab == AuthorsHubTab.Search && authorsHubQuery.isNotBlank()) {
            val loaded = try {
                fetchAuthorsHubPage(page = 1, append = false)
            } catch (cancelled: CancellationException) {
                if (authorsHubGender == genderCode) authorsHubGender = loadedGender
                throw cancelled
            }
            if (!loaded && authorsHubGender == genderCode) {
                authorsHubGender = loadedGender
            }
        }
    }

    suspend fun submitAuthorsHubSearch() {
        if (authorsHubQuery.isBlank()) {
            authorsHubQueryError = "Enter an author name to search."
            authorsHubError = null
            authorsHubChallengeUrl = null
            return
        }
        authorsHubQueryError = null
        fetchAuthorsHubPage(page = 1, append = false)
    }

    suspend fun reloadAuthorsHub(): Boolean = fetchAuthorsHubPage(page = 1, append = false)

    suspend fun loadMoreAuthorsHub() {
        if (authorsHubLoading || authorsHubRetryReload || authorsHubPage >= authorsHubTotalPages) return
        fetchAuthorsHubPage(page = authorsHubPage + 1, append = true)
    }

    suspend fun loadMoreRandomAuthors() {
        if (authorsHubTab != AuthorsHubTab.Random || authorsHubLoading || authorsHubRetryReload) return
        fetchAuthorsHubPage(page = 1, append = true)
    }

    internal var authorsHubRetryReload by mutableStateOf(false)
        private set

    private suspend fun fetchAuthorsHubPage(page: Int, append: Boolean): Boolean {
        val client = apiClient ?: return false
        if (authorsHubTab == AuthorsHubTab.Search && authorsHubQuery.isBlank()) {
            authorsHubItems = emptyList()
            authorsHubPage = 1
            authorsHubTotalPages = 1
            authorsHubError = null
            authorsHubLoadedGender = authorsHubGender
            return true
        }
        val gen = ++authorsHubGeneration
        authorsHubLoading = true
        authorsHubError = null
        authorsHubQueryError = null
        authorsHubChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) {
                when (authorsHubTab) {
                    AuthorsHubTab.Top -> client.fetchTopAuthors(authorsHubPeriod, page)
                    AuthorsHubTab.New -> client.fetchNewAuthors(page = page, limit = 25)
                    AuthorsHubTab.Random -> when (val res = client.fetchRandomAuthors()) {
                        is LiveResult.Ok -> {
                            val items = normalizeRandomAuthors(res.value)
                            LiveResult.Ok(
                                LivePagedAuthors(
                                    items = items,
                                    page = 1,
                                    totalPages = 1,
                                    total = items.size,
                                ),
                            )
                        }
                        is LiveResult.ChallengeRequired -> res
                        is LiveResult.Offline -> res
                        is LiveResult.Unauthorized -> res
                        is LiveResult.RateLimited -> res
                        is LiveResult.NotFound -> res
                        is LiveResult.Unavailable -> res
                    }
                    AuthorsHubTab.Search -> client.searchAuthors(
                        query = authorsHubQuery,
                        genders = authorsHubGender?.let(::setOf).orEmpty(),
                        page = page,
                        languageId = languageId,
                    )
                }
            }
            if (gen != authorsHubGeneration) return false
            return when (res) {
                is LiveResult.Ok -> {
                    authorsHubItems = if (append) {
                        (authorsHubItems + res.value.items).distinctBy {
                            it.userId.takeIf { id -> id > 0 } ?: it.username.lowercase().hashCode()
                        }
                    } else res.value.items
                    authorsHubPage = res.value.page
                    authorsHubTotalPages = res.value.totalPages
                    authorsHubLoadedGender = authorsHubGender
                    authorsHubRetryReload = false
                    true
                }
                is LiveResult.ChallengeRequired -> {
                    authorsHubChallengeUrl = res.verifyUrl
                    authorsHubError = res.message
                    authorsHubRetryReload = !append
                    false
                }
                is LiveResult.Offline -> {
                    authorsHubError = res.message
                    authorsHubRetryReload = !append
                    false
                }
                is LiveResult.Unauthorized -> {
                    authorsHubError = res.message
                    authorsHubRetryReload = !append
                    false
                }
                is LiveResult.RateLimited -> {
                    authorsHubError = res.message
                    authorsHubRetryReload = !append
                    false
                }
                is LiveResult.NotFound -> {
                    if (append) {
                        authorsHubTotalPages = authorsHubPage.coerceAtLeast(1)
                    } else {
                        authorsHubItems = emptyList()
                        authorsHubPage = 1
                        authorsHubTotalPages = 1
                    }
                    authorsHubLoadedGender = authorsHubGender
                    authorsHubRetryReload = false
                    true
                }
                is LiveResult.Unavailable -> {
                    authorsHubError = res.message
                    authorsHubRetryReload = !append
                    false
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == authorsHubGeneration) authorsHubLoading = false
        }
    }

    suspend fun openContests() {
        tab = Route.Contests
        if (contestsItems.isEmpty() && !contestsLoading) {
            loadContests(reset = true)
        }
    }

    suspend fun setContestsSort(sort: LiveSearchSort) {
        contestsSort = sort
        loadContests(reset = true)
    }

    suspend fun setContestsCategory(categoryId: Int?) {
        contestsCategoryId = categoryId
        loadContests(reset = true)
    }

    suspend fun loadMoreContests() {
        if (contestsLoading || contestsPage >= contestsTotalPages) return
        loadContests(reset = false)
    }

    suspend fun loadContests(reset: Boolean) {
        val client = apiClient ?: return
        val gen = ++contestsGeneration
        val nextPage = if (reset) 1 else contestsPage + 1
        if (reset) {
            contestsItems = emptyList()
            contestsPage = 1
            contestsTotalPages = 1
        }
        contestsLoading = true
        contestsError = null
        contestsChallengeUrl = null
        val catIds = contestsCategoryId?.let(::listOf).orEmpty()
        try {
            val res = withContext(Dispatchers.IO) {
                client.searchStories(
                    query = "",
                    categoryIds = catIds,
                    sort = contestsSort,
                    winner = true,
                    page = nextPage,
                    languageId = languageId,
                )
            }
            if (gen != contestsGeneration) return
            when (res) {
                is LiveResult.Ok -> {
                    cacheLiveSubmissions(res.value.items)
                    contestsItems = if (reset) res.value.items else (contestsItems + res.value.items).distinctBy { it.workId }
                    contestsPage = res.value.page
                    contestsTotalPages = res.value.totalPages
                }
                is LiveResult.ChallengeRequired -> {
                    contestsChallengeUrl = res.verifyUrl
                    contestsError = res.message
                }
                is LiveResult.Offline -> contestsError = res.message
                is LiveResult.Unauthorized -> contestsError = res.message
                is LiveResult.RateLimited -> contestsError = res.message
                is LiveResult.NotFound -> {
                    if (reset) {
                        contestsItems = emptyList()
                    } else {
                        contestsTotalPages = contestsPage.coerceAtLeast(1)
                    }
                }
                is LiveResult.Unavailable -> contestsError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == contestsGeneration) contestsLoading = false
        }
    }

    // Member Account, Activity, and read-only Lists (RR-08, RR-11, P6-01)
    private val memberScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val memberCoordinator = MemberSessionCoordinator()
    /** Process-scoped memory/quarantine owner shared across Activity recreation. */
    private val memberSessionState = MemberSessionStateRegistry.forProcess()
    /** H-02 v2 fresh-session exchange and member read adapter are installed in production. */
    private val identityVerifierInstalled = APPROVED_IDENTITY_VERIFIER_INSTALLED
    /** H-02 v2 cold restore rechecks a saved JWT through the approved member read. */
    private val identityRestartProofApproved = APPROVED_RESTART_PROOF_INSTALLED
    private var memberRestoreAttempted = false
    var memberVaultClearPending by mutableStateOf(vaultOwner?.hasPendingClear() == true)
        private set
    private var memberPendingSignOutKind: MemberSignOutKind? = null
    private var lastMemberSignOutKind: MemberSignOutKind? = null
    private var memberAuthOutcomeVersion = 0L
    private var memberChallengeFromSignIn = false
    private var memberChallengeGeneration: Long = -1L
    val memberLoginPolicy: MemberLoginPolicy
        get() = memberLoginGate(
            identityContractAvailability(),
            identityVerifierInstalled,
            identityRestartProofApproved,
        )
    private val nativeAuthTransport: NativeAuthTransport? = apiClient?.let { client ->
        object : NativeAuthTransport {
            override suspend fun exchangeFresh(
                username: String,
                password: String,
                generation: Long,
                attempt: FreshAuthAttemptToken,
            ): FreshAuthTransportResult = withContext(Dispatchers.IO) {
                client.exchangeFresh(username, password, attempt)
            }

            override suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance =
                withContext(Dispatchers.IO) { client.verifyMemberRead(jwt) }
        }
    }
    private val nativeAuthOrchestrator = NativeAuthOrchestrator(
        transport = nativeAuthTransport,
        vaultOwner = vaultOwner,
        gate = { memberLoginPolicy },
        expectedAuthOrigin = apiClient?.authOrigin() ?: com.litapp.core.DEFAULT_AUTH_ORIGIN,
    )
    private var memberQuarantined = false
    var memberSession by mutableStateOf<MemberSession?>(null)
        private set
    var memberSessionStatus by mutableStateOf(MemberSessionStatus.SignedOut)
        private set
    val memberSessionGeneration: Long get() = memberCoordinator.generation
    var memberCredentialPresence by mutableStateOf(MemberCredentialPresence.Checking)
        private set
    var memberCredentialFailureReason by mutableStateOf<VaultFailureReason?>(null)
        private set
    var memberRemovalBusy by mutableStateOf(false)
        private set
    var memberSignOutBusy by mutableStateOf(false)
        private set
    var memberAccountNotice by mutableStateOf<String?>(null)
        private set
    var memberPersistenceWarning by mutableStateOf<String?>(null)
        private set
    /**
     * AUTH68: one non-sensitive reason why the saved login on this device is not usable right now.
     * Overwritten at each evidence point and null on success, so it can never become a history.
     * Rendered only where no other notice explains the same cause.
     */
    var memberSavedLoginNotice by mutableStateOf<String?>(null)
        private set
    /** True only after the current session's credential was durably saved with explicit opt-in. */
    var memberSessionSavedForCurrentAccount by mutableStateOf(false)
        private set
    var memberPendingRoute by mutableStateOf<PendingMemberRoute?>(null)
        private set
    var memberResumedRoute by mutableStateOf<PendingMemberRoute?>(null)
        private set
    var memberAuthBusy by mutableStateOf(false)
        private set
    var memberAuthError by mutableStateOf<String?>(null)
        private set
    var memberChallengeUrl by mutableStateOf<String?>(null)
        private set
    var memberActivity by mutableStateOf<List<LiveActivityRow>>(emptyList())
        private set
    /** AC-02: Home preview is independent of the Activity Current/Archive feed. */
    var memberHomeActivity by mutableStateOf<List<LiveActivityRow>>(emptyList())
        private set
    var memberHomeActivityLoading by mutableStateOf(false)
        private set
    var memberHomeActivityError by mutableStateOf<String?>(null)
        private set
    var memberHomeActivityChallengeUrl by mutableStateOf<String?>(null)
        private set
    var memberHomeActivityLoaded by mutableStateOf(false)
        private set
    var memberActivityArchived by mutableStateOf(false)
        private set
    var memberActivityLoading by mutableStateOf(false)
        private set
    var memberActivityError by mutableStateOf<String?>(null)
        private set
    var memberActivityHasMore by mutableStateOf(false)
        private set
    var memberActivityFeedState by mutableStateOf(ActivityFeedState())
        private set
    var memberActivityNewIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var memberActivityLoaded by mutableStateOf(false)
        private set
    fun memberListsAreLoaded(): Boolean = memberCoordinator.listsAreLoaded(memberCoordinator.generation)
    private var seenMarkers by mutableStateOf<SeenMarkerSnapshot?>(null)
    private val memberActivityRowsById = linkedMapOf<String, LiveActivityRow>()
    private val memberHomeActivityRowsById = linkedMapOf<String, LiveActivityRow>()
    private val memberHomeActivityOps = LatestOperation()
    internal var memberPendingCollectionKind by mutableStateOf<MemberCollectionKind?>(null)
        private set
    var memberCollectionShortcutMessage by mutableStateOf<String?>(null)
        private set
    var memberLists by mutableStateOf<List<LiveUserList>>(emptyList())
        private set
    var memberListsLoading by mutableStateOf(false)
        private set
    var memberListsError by mutableStateOf<String?>(null)
        private set
    var memberSelectedList by mutableStateOf<LiveUserList?>(null)
        private set
    var memberListItems by mutableStateOf<List<LiveSubmission>>(emptyList())
        private set
    var memberListUnsupportedCount by mutableStateOf(0)
        private set
    var memberListInvalidCount by mutableStateOf(0)
        private set
    var memberListQuery by mutableStateOf("")
        private set
    /** In-memory draft for recreation within the active session; cleared on logout or close. */
    var memberListQueryDraft by mutableStateOf("")
        private set
    var memberListPage by mutableStateOf(1)
        private set
    var memberListLastPage by mutableStateOf(1)
        private set
    var memberListItemsLoading by mutableStateOf(false)
        private set
    var memberListItemsError by mutableStateOf<String?>(null)
        private set
    var memberListItemsLoaded by mutableStateOf(false)
        private set
    var memberListItemsInterrupted by mutableStateOf(false)
        private set
    var memberListItemsRestricted by mutableStateOf(false)
        private set
    val memberListItemsState: MemberCollectionLoadState
        get() = memberCollectionLoadState(
            hasSelectedList = memberSelectedList != null,
            loading = memberListItemsLoading,
            loaded = memberListItemsLoaded,
            itemCount = memberListItems.size,
            error = memberListItemsError,
            challengeUrl = memberListItemsChallengeUrl,
            interrupted = memberListItemsInterrupted,
            restricted = memberListItemsRestricted,
        )

    fun editMemberListQueryDraft(query: String) {
        memberListQueryDraft = query
    }
    var memberSection by mutableStateOf(AccountSection.Home)
        private set
    var memberListSort by mutableStateOf(MemberListSort.DateAdded)
        private set
    var memberListScrollIndex by mutableStateOf(0)
        private set
    var memberListScrollOffset by mutableStateOf(0)
        private set
    internal var memberActivityScrollAnchors by mutableStateOf(MemberActivityScrollAnchors())
        private set
    internal var memberCollectionsScrollAnchor by mutableStateOf(MemberScrollAnchor())
        private set
    var memberListsInterrupted by mutableStateOf(false)
        private set
    var memberListsRestricted by mutableStateOf(false)
        private set
    var memberActivityChallengeUrl by mutableStateOf<String?>(null)
        private set
    var memberListsChallengeUrl by mutableStateOf<String?>(null)
        private set
    var memberListItemsChallengeUrl by mutableStateOf<String?>(null)
        private set
    private val memberActivityOps = LatestOperation()
    private val memberListsOps = LatestOperation()
    private val memberListItemsOps = LatestOperation()
    private val memberAuthOps = LatestOperation()
    private var memberActivityRequestContext: MemberActivityRequestContext? = null
    private var memberListRequestContext: MemberListRequestContext? = null
    private var memberActivityRetryLoadMore = false
    private var memberListRequestedPage = 1

    private data class StartupSnapshot(
        val works: List<Work>,
        val saved: List<Work>,
        val history: List<Work>,
        val offline: List<Work>,
        val lists: List<LocalList>,
        val downloadJobs: List<DownloadJob>,
        val downloadStorage: DownloadStorageUsage?,
    )

    private var startupLoadAttempted = false

    /** First composition runs startup once; a retained AppState must not rerun startup recovery on rotation. */
    suspend fun loadOnce() {
        if (startupLoadAttempted) return
        startupLoadAttempted = true
        try {
            load()
        } catch (cancelled: CancellationException) {
            if (!ready) startupLoadAttempted = false
            throw cancelled
        }
    }

    suspend fun load() {
        failure = null
        try {
            val startup = withContext(Dispatchers.IO) {
                val loadedWorks = repo.listWorks("all")
                val loadedSaved = repo.listWorks("saved")
                val loadedHistory = repo.listWorks("history")
                val loadedOffline = repo.listWorks("offline")
                val loadedLists = repo.lists()
                repo.recoverInterruptedDownloadJobs()
                val loadedJobs = repo.listDownloadJobs()
                val loadedStorage = runCatching { repo.downloadStorage() }.getOrNull()
                StartupSnapshot(loadedWorks, loadedSaved, loadedHistory, loadedOffline, loadedLists, loadedJobs, loadedStorage)
            }
            works = startup.works
            saved = startup.saved
            history = startup.history
            offline = startup.offline
            lists = startup.lists
            listsRevision += 1
            localListMemberWorkIds = withContext(Dispatchers.IO) {
                runCatching {
                    startup.lists.flatMap { list -> repo.listItems(list.id).map { it.id } }.toSet()
                }.getOrDefault(localListMemberWorkIds)
            }
            downloadJobs = startup.downloadJobs
            downloadStorage = startup.downloadStorage
            savedSearches = withContext(Dispatchers.IO) {
                runCatching { repo.listSavedSearches() }.getOrDefault(emptyList())
            }
            val storedPinned = withContext(Dispatchers.IO) {
                runCatching { repo.getSearchPref(PINNED_SEARCH_PREF_KEY)?.toLongOrNull() }.getOrNull()
            }
            pinnedSavedSearchId = storedPinned?.takeIf { id -> savedSearches.any { it.id == id } }
            if (storedPinned != null && pinnedSavedSearchId == null) {
                withContext(Dispatchers.IO) {
                    runCatching { repo.clearSearchPref(PINNED_SEARCH_PREF_KEY) }
                }
            }
            val storedFilters = withContext(Dispatchers.IO) {
                runCatching {
                    repo.getSearchPref(APPLIED_SEARCH_FILTERS_PREF_KEY)
                        ?.let { SearchPresetCodec.decode(it)?.spec?.filters }
                }.getOrNull()
            }
            persistedAppliedFilters = storedFilters
            searchSpec = searchSpec.copy(
                filters = resolveSuggestionFilters(searchSpec.filters, storedFilters),
            )
            val storedEnginePref = withContext(Dispatchers.IO) {
                runCatching { repo.getSearchPref(SEARCH_ENGINE_PREF_KEY) }.getOrNull()
            }
            restoreLitxdbState(storedEnginePref)
            readingInsightsEnabled = withContext(Dispatchers.IO) {
                runCatching { repo.getSearchPref(READING_INSIGHTS_PREF_KEY) == "1" }.getOrDefault(false)
            }
            explainableDiscoveryEnabled = withContext(Dispatchers.IO) {
                runCatching { repo.getSearchPref(DISCOVERY_ENABLED_PREF_KEY) == "1" }.getOrDefault(false)
            }
            discoveryHiddenIds = withContext(Dispatchers.IO) {
                runCatching { repo.getSearchPref(DISCOVERY_HIDDEN_PREF_KEY) }
                    .getOrNull()
                    ?.split('|')
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    ?: emptySet()
            }
            val storedSessions = withContext(Dispatchers.IO) {
                runCatching { repo.listReadingSessions() }.getOrDefault(emptyList())
            }
            readingInsightsState = ReadingInsightsState(
                enabled = readingInsightsEnabled,
                sessions = storedSessions.map { session ->
                    InsightReadingSession(
                        workId = session.workId,
                        startedWallMs = session.startedAt,
                        endedWallMs = session.endedAt,
                        activeMs = session.activeMs,
                        estimatedWords = session.wordsEstimate,
                    )
                },
            )
            reloadReadingStates()
            reloadReadingQueue()
            if (vaultOwner?.hasPendingClear() == true) {
                val pendingOutcome = if (vaultOwner.hasPersistedPendingCleanup()) {
                    VaultClearOutcome.Durable
                } else {
                    VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)
                }
                memberPersistenceWarning = logoutWarningForClear(pendingOutcome)
            }
            restoreMemberSessionOnce()
            if (searchHasSubmitted) requestSearch(requestedSearchCursor)
            ready = true
            if (apiClient != null) {
                launchUiLoad { loadBrowseHome() }
                launchUiLoad { resumeEligibleDownloads() }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure = error.message ?: error::class.java.simpleName
            if (memberCredentialPresence == MemberCredentialPresence.Checking) {
                if (vaultOwner == null || memberLoginPolicy.mode == NativeAuthMode.SessionOnly) {
                    memberCredentialPresence = MemberCredentialPresence.Absent
                    memberCredentialFailureReason = null
                } else {
                    memberCredentialPresence = MemberCredentialPresence.ReadFailed
                    memberCredentialFailureReason = VaultFailureReason.Unknown
                    memberSessionStatus = MemberSessionStatus.Unavailable
                    memberAuthError = credentialReadFailureMessage(VaultFailureReason.Unknown)
                }
            }
        }
    }

    suspend fun refreshDownloads() {
        offline = repo.listWorks("offline")
        refreshDownloadJobs()
        refreshDownloadStorage()
    }

    suspend fun refreshLists() {
        val refreshed = repo.lists()
        lists = refreshed
        listsRevision += 1
        localListMemberWorkIds = withContext(Dispatchers.IO) {
            runCatching {
                refreshed.flatMap { list -> repo.listItems(list.id).map { it.id } }.toSet()
            }.getOrDefault(localListMemberWorkIds)
        }
    }

    /** Returns false when the name is blank, because the core rejects it. */
    suspend fun createList(name: String): Boolean {
        if (name.isBlank()) return false
        repo.createList(name)
        refreshLists()
        return true
    }

    suspend fun renameList(id: Long, name: String): Boolean {
        if (name.isBlank()) return false
        repo.renameList(id, name)
        refreshLists()
        selectedList = lists.firstOrNull { it.id == id } ?: selectedList
        return true
    }

    suspend fun deleteList(id: Long) {
        repo.deleteList(id)
        if (selectedList?.id == id) {
            selectedList = null
            listItems = emptyList()
        }
        refreshLists()
    }

    suspend fun moveList(id: Long, position: Long) {
        repo.moveList(id, position)
        refreshLists()
    }

    suspend fun addToList(listId: Long, workId: String): Boolean {
        val added = repo.addToList(listId, workId)
        refreshLists()
        if (selectedList?.id == listId) listItems = repo.listItems(listId)
        return added
    }

    suspend fun removeFromList(listId: Long, workId: String) {
        repo.removeFromList(listId, workId)
        refreshLists()
        if (selectedList?.id == listId) listItems = repo.listItems(listId)
    }

    suspend fun openList(list: LocalList) {
        val items = withContext(Dispatchers.IO) { repo.listItems(list.id) }
        selectedList = list
        listItems = items
    }

    /** Revision-keyed read used by SaveDestination; null if lists changed while reading. */
    suspend fun listIdsContaining(workId: String, expectedRevision: Long): Set<Long>? {
        if (expectedRevision != listsRevision) return null
        val snapshot = lists
        val ids = withContext(Dispatchers.IO) {
            snapshot.filter { list -> repo.listItems(list.id).any { it.id == workId } }
                .map { it.id }
                .toSet()
        }
        return if (listsRevision == expectedRevision) ids else null
    }

    suspend fun addToListExplicit(listId: Long, workId: String): SaveDestinationMutationResult {
        val written = try {
            repo.addToList(listId, workId)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (!written) return SaveDestinationMutationResult.failed()
        return refreshListsAfterMutation()
    }

    suspend fun removeFromListExplicit(listId: Long, workId: String): SaveDestinationMutationResult {
        val written = try {
            repo.removeFromList(listId, workId)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (!written) return SaveDestinationMutationResult.failed()
        return refreshListsAfterMutation()
    }

    private suspend fun refreshListsAfterMutation(): SaveDestinationMutationResult = try {
        refreshLists()
        SaveDestinationMutationResult.Committed
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        SaveDestinationMutationResult.refreshFailed()
    }

    suspend fun refreshSavedWorks(): Boolean = runCatching { saved = repo.listWorks("saved") }.isSuccess

    var offlineSearchLoading by mutableStateOf(false)
        private set
    var offlineSearchError by mutableStateOf<String?>(null)
        private set
    private var offlineSearchGeneration = 0

    /** Cross-work search over stored text only, for the offline screen. */
    suspend fun searchEverywhere(query: String) {
        val generation = ++offlineSearchGeneration
        globalQuery = query
        offlineSearchError = null
        if (query.isBlank()) {
            globalHits = emptyList()
            offlineSearchLoading = false
            return
        }
        offlineSearchLoading = true
        try {
            val hits = withContext(Dispatchers.IO) { repo.searchAll(query) }
            if (generation != offlineSearchGeneration || globalQuery != query) return
            globalHits = hits
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (generation == offlineSearchGeneration) {
                globalHits = emptyList()
                offlineSearchError = "Couldn't search stored text. Try again."
            }
        } finally {
            if (generation == offlineSearchGeneration) offlineSearchLoading = false
        }
    }

    suspend fun openGlobalHit(hit: GlobalHit) {
        val work = works.firstOrNull { it.id == hit.workId } ?: return
        openReader(work, hit.ordinal, 0L)
    }

    fun chooseTheme(mode: ThemeMode) {
        themeMode = mode
        themeStore.mode = mode
    }

    fun chooseLayoutDensity(density: LayoutDensity) {
        layoutDensity = density
        themeStore.density = density
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        if (wifiOnlyDownloadsState == enabled) return
        wifiOnlyDownloadsState = enabled
        themeStore.wifiOnlyDownloads = enabled
        if (!enabled) resumeEligibleDownloads()
    }

    fun updateReadingHubCounts(enabled: Boolean) {
        if (showReadingHubCounts == enabled) return
        showReadingHubCounts = enabled
        themeStore.showReadingHubCounts = enabled
    }

    fun updateReadingHubSuggestions(enabled: Boolean) {
        if (showReadingHubSuggestions == enabled) return
        showReadingHubSuggestions = enabled
        themeStore.showReadingHubSuggestions = enabled
    }

    fun readingStatusesByWorkId(): Map<String, ReadingStatus> =
        readingStates.mapValues { readingStatusFromRow(it.value) }

    private fun knownWorkFor(workId: String): Work? =
        works.firstOrNull { it.id == workId }
            ?: offline.firstOrNull { it.id == workId }
            ?: history.firstOrNull { it.id == workId }
            ?: liveSubmissions[workId]?.toWork()
            ?: readingQueue.firstOrNull { it.workId == workId }?.let { queued ->
                Work(
                    id = queued.workId,
                    coverKey = queued.workId,
                    title = queued.title,
                    author = queued.author,
                    category = queued.category,
                    contentType = queued.contentType,
                    wordCount = 0L,
                    blockCount = 0L,
                    chapterCount = 1L,
                    revisionId = 0L,
                )
            }

    private fun cachedSeriesNextUnread(workId: String): Pair<LiveSeriesItem, Int>? {
        val submission = liveSubmissions[workId]
        return cachedSeriesNextUnread(
            workId = workId,
            submissionSeriesId = submission?.series?.id,
            submissionId = submission?.id,
            seriesInfoCache = seriesInfoCache,
            statusForWorkId = { id -> readingStatusFor(id) },
            savedIds = downloadedIds,
        )
    }

    val continueReadingEntries: List<ContinueReadingEntry>
        get() {
            val orderedIds = continueReadingIds(
                queueIds = readingQueue.map { it.workId },
                historyIds = history.map { it.id },
                statusForWorkId = { id -> readingStatusFor(id) },
                isDeferred = { id -> knownWorkFor(id)?.isDeferredMedia() == true },
            )
            val entries = mutableListOf<ContinueReadingEntry>()
            for (workId in orderedIds) {
                val queueItem = readingQueue.firstOrNull { it.workId == workId }
                val work = knownWorkFor(workId)
                val nextPair = cachedSeriesNextUnread(workId)
                entries += ContinueReadingEntry(
                    workId = workId,
                    title = work?.title ?: queueItem?.title ?: workId,
                    author = work?.author ?: queueItem?.author.orEmpty(),
                    status = ReadingStatus.InProgress,
                    estimate = readingEstimateFor(workId, work?.wordCount ?: 0L),
                    partialIncomplete = isPartialWork(workId),
                    queueItem = queueItem,
                    work = work,
                    nextUnread = nextPair?.first,
                    nextUnreadPartNumber = nextPair?.second,
                )
            }
            return entries
        }

    val readingHubSuggestions: List<ReadingSuggestion>
        get() {
            if (!showReadingHubSuggestions || history.isEmpty()) return emptyList()
            val localCandidates = (works + offline).distinctBy { it.id }
            return buildLocalSuggestions(
                history = history,
                candidates = localCandidates,
                readingStates = readingStatusesByWorkId(),
                filters = resolveSuggestionFilters(searchSpec.filters, persistedAppliedFilters),
                savedSearches = savedSearches,
                limit = 3,
            )
        }

    suspend fun openContinueEntry(entry: ContinueReadingEntry) {
        val request = beginReaderOpen(loading = false)
        try {
            queueNotice = null
            liveReaderError = null
            liveReaderChallengeUrl = null
            val queueItem = entry.queueItem
            if (queueItem != null) {
                openReadingQueueItem(queueItem)
                return
            }
            val work = entry.work
            val localManifest = work?.let { target ->
                runCatching {
                    withContext(Dispatchers.IO) { repo.openReader(target.id) }
                }.getOrNull()
            }
            if (!isReaderOpenCurrent(request)) return
            val localWork = work?.let { target ->
                runCatching {
                    withContext(Dispatchers.IO) { repo.openWork(target.id) }
                }.getOrNull()
            }
            if (!isReaderOpenCurrent(request)) return
            val hasLocalBlocks = localManifest != null && localManifest.blockCount > 0L && localWork != null
            val hasSite = work != null && hasSiteIdentity(work)
            when (continueOpenDecision(hasLocalBlocks, hasSite, apiClient != null)) {
                ContinueOpenDecision.LocalCopy -> {
                    liveReaderError = null
                    liveReaderChallengeUrl = null
                    openReader(localWork ?: work ?: return, openRequest = request)
                    return
                }
                ContinueOpenDecision.LiveFetch -> {
                    val liveWork = work ?: return
                    val slug = liveSubmissions[liveWork.id]?.slug?.takeIf { it.isNotBlank() }
                        ?: liveWork.id.removePrefix("lit:").takeIf { it.isNotBlank() }
                    if (slug.isNullOrBlank()) {
                        queueNotice = "This story isn't saved offline. Connect and try again."
                        return
                    }
                    val cachedSubmission = liveSubmissions[liveWork.id]
                    lastSeriesRetryItem = null
                    lastSharedStorySlug = null
                    lastAttemptedLiveSubmission = cachedSubmission
                    startOpenTiming("continue_open")
                    setReaderOpenLoading(request, true)
                    val result = openLiveProgressive(
                        submission = cachedSubmission,
                        slug = slug,
                        cacheBeforeFetch = false,
                        request = request,
                    )
                    if (!isReaderOpenCurrent(request) || result.cancelled) return
                    if (result.opened) {
                        liveReaderError = null
                        liveReaderChallengeUrl = null
                    } else {
                        liveReaderChallengeUrl = result.challengeUrl
                        liveReaderError = result.message ?: "Could not open this story."
                        queueNotice = if (result.offline) {
                            "This story isn't saved offline. Connect and try again."
                        } else {
                            result.message ?: "Could not open this story."
                        }
                    }
                    return
                }
                ContinueOpenDecision.Unavailable -> {
                    queueNotice = "This story isn't saved offline. Connect and try again."
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            finishReaderOpen(request)
        }
    }

    fun onNetworkChanged() {
        listenController?.onNetworkChanged(networkStatus() != DownloadConnection.Offline)
        if (apiClient == null) return
        if (downloadNetworkBlockReason(networkStatus(), wifiOnlyDownloads) != null) return
        resumeEligibleDownloads()
    }

    fun resumeEligibleDownloads() {
        if (apiClient == null) return
        if (downloadNetworkBlockReason(networkStatus(), wifiOnlyDownloads) != null) return
        downloadScope.launch {
            val jobs = withContext(Dispatchers.IO) {
                runCatching { repo.listDownloadJobs() }.getOrDefault(emptyList())
            }
            downloadJobs = jobs
            for (job in jobs) {
                if (job.state != "waiting" && job.state != "queued") continue
                if (!job.allowDownload) continue
                if (job.contentType.equals("audio", ignoreCase = true) ||
                    job.contentType.equals("poetry", ignoreCase = true)
                ) continue
                if (activeDownloadLoops[job.workId] == job.generation) continue
                val resumed = withContext(Dispatchers.IO) {
                    runCatching { repo.resumeDownloadJob(job.workId) }.getOrNull()
                } ?: continue
                refreshDownloadJobs()
                launchDownloadJob(resumed)
            }
        }
    }

    suspend fun chooseLanguage(lang: LitLanguage) {
        if (lang == language) return
        litxdbSelectIntent.clear()
        invalidateReaderOpen()
        spinnerGeneration++
        spinnerBusy = false
        spinnerRetryCategory = null
        stopListeningForContentChange()
        language = lang
        themeStore.language = lang
        refreshLitxdbAvailability()
        if (searchEngine == SearchEngine.LitXdb && !litxdbEnabledForSearch) {
            disableLitxdbProviderState()
            searchEngineNotice = (litxdbAvailability as? LitxdbProviderAvailability.Disabled)?.message
        }
        apiClient?.discoveryCache?.clear()
        val hadTags = tagsHubTags.isNotEmpty() || tab == Route.TagsHub
        val hadContests = contestsItems.isNotEmpty() || tab == Route.Contests
        clearLiveSeriesAndAuthor()
        // AUD-16/20: fence every in-flight catalogue response before clearing state.
        liveBrowseGeneration++
        liveFeedGeneration++
        tagsHubGeneration++
        authorsHubGeneration++
        contestsGeneration++
        activeLiveCategory = null
        liveCategories = emptyList()
        popularTags = emptyList()
        liveCategoriesLoading = false
        popularTagsLoading = false
        liveCategoriesError = null
        liveBrowseChallengeUrl = null
        liveFeedRawPopularItems = emptyList()
        liveFeedItems = emptyList()
        liveFeedPage = 1
        liveFeedTotalPages = 1
        liveFeedLoading = false
        liveFeedError = null
        liveFeedChallengeUrl = null
        seriesInfoGenerations.clear()
        seriesInfoCache = emptyMap()
        seriesInfoStates = emptyMap()
        similarGeneration++
        similarStories = emptyList()
        similarLoading = false
        similarError = null
        similarChallengeUrl = null
        liveReaderLoading = false
        liveReaderError = null
        liveReaderChallengeUrl = null
        lastAttemptedLiveSubmission = null
        lastSeriesRetryItem = null
        lastSharedStorySlug = null
        pendingReaderOpen = null
        readerFetchGeneration += 1
        tagsHubTags = emptyList()
        tagsHubSelectedTags = emptySet()
        tagsHubLoading = false
        tagsHubError = null
        tagsHubChallengeUrl = null
        tagsHubAvailablePeriods = LivePeriod.entries.toSet()
        authorsHubItems = emptyList()
        authorsHubPage = 1
        authorsHubTotalPages = 1
        authorsHubLoading = false
        authorsHubError = null
        authorsHubQueryError = null
        authorsHubLoadedGender = null
        authorsHubChallengeUrl = null
        newStoriesPagination = NewStoriesPaginationPolicy.resetForLanguageChange(newStoriesPagination)
        contestsItems = emptyList()
        contestsPage = 1
        contestsTotalPages = 1
        contestsLoading = false
        contestsError = null
        contestsChallengeUrl = null
        searchGeneration = cancelSearchRequests()
        requestedSearchCursor = null
        searchPending = false
        searchCancelled = false
        searchFailure = null
        searchChallengeUrl = null
        searchUnsupportedConstraint = null
        searchPage = SearchPage(searchSpec, emptyList(), 0, 0, null, null)
        searchHiddenCount = 0
        searchResultCounts = SearchResultCounts(serverTotal = 0, shownOnPage = 0)
        searchDraftError = null
        searchHasSubmitted = false
        searchListPosition = SearchListPosition()
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        storyDisclosure = storyDisclosure.collapse()
        if (apiClient != null) {
            launchUiLoad { loadBrowseHome() }
            if (browseHomeMode == BrowseHomeMode.TopStories) launchUiLoad { openBrowseTopStories() }
            if (hadTags || browseHomeMode == BrowseHomeMode.Tags) launchUiLoad { loadTagsHub(tagsHubPeriod) }
            if (hadContests) launchUiLoad { loadContests(reset = true) }
        }
    }

    fun applyReaderSettings(settings: ReaderSettings) {
        val clean = ReaderSettings.sanitized(settings)
        readerSettings = clean
        readerSettingsStore.save(clean)
    }

    /** TY-01: Day and Night keep independent typography and colour profiles. */
    fun chooseReaderProfile(mode: com.litapp.core.ReaderProfileMode) {
        if (readerSettings.profileMode == mode) return
        val stored = readerSettingsStore.loadProfile(mode)
        val next = stored ?: readerSettings.copy(
            profileMode = mode,
            palette = when {
                mode == com.litapp.core.ReaderProfileMode.Night && readerSettings.palette == ReaderPaletteName.AppTheme ->
                    ReaderPaletteName.Night
                mode == com.litapp.core.ReaderProfileMode.Day && readerSettings.palette == ReaderPaletteName.Night ->
                    ReaderPaletteName.AppTheme
                else -> readerSettings.palette
            },
        )
        applyReaderSettings(next)
    }

    fun resetReaderProfile() {
        val defaults = ReaderSettings(
            profileMode = readerSettings.profileMode,
            palette = if (readerSettings.profileMode == com.litapp.core.ReaderProfileMode.Night) {
                ReaderPaletteName.Night
            } else ReaderPaletteName.AppTheme,
        )
        applyReaderSettings(defaults)
    }

    fun openDetails(work: Work) {
        invalidateReaderOpen()
        if (tab == Route.Details && selected != null) {
            detailsStack.add(selected!! to detailsFrom)
        } else {
            detailsStack.clear()
        }
        detailsFrom = tab
        selected = work
        similarGeneration++
        similarLoading = false
        similarStories = emptyList()
        similarError = null
        similarChallengeUrl = null
        detailsDownloadMessage = null
        detailsDownloadError = null
        detailsDownloadChallengeUrl = null
        detailsDownloadBusy = false
        detailsAvailabilityChecking = false
        detailsAvailabilityBlockedReason = null
        detailsRetryAction = DetailsRecoveryAction.Download
        detailsRecoveryWorkId = null
        detailsAvailabilityRequestId += 1
        selectedIsDownloaded = runCatching { repo.hasDownloadedCopy(work.id) }.getOrDefault(false)
        tab = Route.Details
    }

    fun openLiveDetails(submission: LiveSubmission) {
        cacheLiveSubmissions(listOf(submission))
        val work = works.firstOrNull { it.id == submission.workId } ?: submission.toWork()
        openDetails(work)
    }

    suspend fun loadDetailsSimilarIfNeeded() {
        val work = selected ?: return
        if (!hasSiteIdentity(work) || apiClient == null) return
        val slug = liveSubmissions[work.id]?.slug ?: work.id.removePrefix("lit:")
        if (slug.isBlank()) return
        val generation = ++similarGeneration
        similarLoading = true
        similarError = null
        similarChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) { apiClient.fetchSimilarStories(slug) }
            if (generation != similarGeneration) return
            when (res) {
                is LiveResult.Ok -> {
                    cacheLiveSubmissions(res.value)
                    similarStories = res.value
                }
                is LiveResult.ChallengeRequired -> {
                    similarChallengeUrl = res.verifyUrl
                    similarError = res.message
                }
                is LiveResult.Offline -> similarError = res.message
                is LiveResult.Unauthorized -> similarError = res.message
                is LiveResult.RateLimited -> similarError = res.message
                is LiveResult.NotFound -> similarStories = emptyList()
                is LiveResult.Unavailable -> similarError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (generation == similarGeneration) similarLoading = false
        }
    }

    private suspend fun refreshDownloadJobs() {
        downloadJobs = withContext(Dispatchers.IO) {
            runCatching { repo.listDownloadJobs() }.getOrDefault(downloadJobs)
        }
    }

    private suspend fun refreshDownloadStorage() {
        downloadStorage = withContext(Dispatchers.IO) {
            runCatching { repo.downloadStorage() }.getOrNull() ?: downloadStorage
        }
    }

    private fun loopIsCurrent(workId: String, generation: Long): Boolean =
        activeDownloadLoops[workId] == generation

    private fun launchDownloadJob(job: DownloadJob) {
        if (activeDownloadLoops[job.workId] == job.generation) return
        downloadScope.launch { runDownloadJob(job) }
    }

    private fun validateFetchedPage(slug: String, pageNumber: Int, page: com.litapp.core.LiveStoryPage): String? {
        if (!LiteroticaApiClient.validateStoryPageCount(page.pagesCount)) {
            return "Story page count is missing or unsupported."
        }
        if (LiteroticaApiClient.normalizeStorySlug(slug).isEmpty() ||
            LiteroticaApiClient.normalizeStorySlug(page.submission.slug) != LiteroticaApiClient.normalizeStorySlug(slug)
        ) {
            return "Story metadata did not match the requested story."
        }
        if (page.paragraphs.isEmpty()) return "Story page $pageNumber is empty."
        if (page.paragraphs.any { it.isBlank() }) return "Story page $pageNumber contains an empty paragraph."
        return null
    }

    private suspend fun waitDownloadJobAndReport(workId: String, generation: Long, reason: String) {
        if (!loopIsCurrent(workId, generation)) {
            refreshDownloadJobs()
            return
        }
        withContext(Dispatchers.IO) {
            runCatching { repo.waitDownloadJob(workId, generation, reason.take(300)) }
        }
        refreshDownloadJobs()
        if (loopIsCurrent(workId, generation) && selected?.id == workId) {
            detailsDownloadMessage = null
            detailsDownloadError = null
            detailsDownloadChallengeUrl = null
        }
    }

    private suspend fun failDownloadJobAndReport(
        workId: String,
        generation: Long,
        message: String,
        challengeUrl: String? = null,
    ) {
        if (!loopIsCurrent(workId, generation)) {
            refreshDownloadJobs()
            return
        }
        val job = downloadJobFor(workId)
        val work = selected?.takeIf { it.id == workId }
            ?: works.firstOrNull { it.id == workId }
            ?: offline.firstOrNull { it.id == workId }
        val failure = classifyDownloadFailure(
            DownloadFailureInput(
                lastError = message,
                challengeUrl = challengeUrl,
                connection = networkStatus(),
                jobState = "failed",
                pagesDone = job?.pagesDone ?: 0,
                pagesTotal = job?.pagesTotal ?: 0,
                allowDownload = job?.allowDownload,
                onlineReadingAvailable = work == null || (!work.isDeferredMedia() && hasSiteIdentity(work)),
            ),
        )
        val canonicalMessage = failure.message
        withContext(Dispatchers.IO) {
            runCatching {
                if (failure.category == DownloadFailureCategory.Connectivity) {
                    repo.waitDownloadJob(workId, generation, canonicalMessage.take(300))
                } else {
                    repo.failDownloadJob(workId, generation, canonicalMessage.take(300))
                }
            }
        }
        if (failure.category == DownloadFailureCategory.Challenge && failure.challengeUrl != null) {
            downloadChallengeUrls = downloadChallengeUrls + (workId to failure.challengeUrl)
        } else {
            downloadChallengeUrls = downloadChallengeUrls - workId
        }
        refreshDownloadJobs()
        if (loopIsCurrent(workId, generation) && selected?.id == workId) {
            if (failure.category == DownloadFailureCategory.Connectivity) {
                detailsDownloadError = null
                detailsDownloadChallengeUrl = null
                detailsDownloadMessage = null
            } else {
                detailsDownloadError = canonicalMessage
                detailsDownloadChallengeUrl = if (failure.category == DownloadFailureCategory.Challenge) {
                    failure.challengeUrl
                } else {
                    null
                }
                detailsDownloadMessage = null
            }
        }
    }

    suspend fun downloadSelectedWork() {
        val work = selected ?: return
        if (apiClient == null) return
        detailsRetryAction = DetailsRecoveryAction.Download
        detailsRecoveryWorkId = work.id
        if (!hasSiteIdentity(work)) {
            detailsDownloadError = "This story cannot be saved offline."
            return
        }
        if (selectedIsDownloaded || runCatching { repo.hasDownloadedCopy(work.id) }.getOrDefault(false)) {
            selectedIsDownloaded = true
            detailsDownloadMessage = "Already saved for offline reading."
            return
        }
        detailsAvailabilityBlockedReason?.let { reason ->
            detailsDownloadError = reason
            return
        }
        val submission = liveSubmissions[work.id]
        val slug = submission?.slug ?: work.id.removePrefix("lit:")
        val permission = submission?.downloadPermission ?: DownloadPermission.Unknown
        downloadEnqueueBlockMessage(permission)?.let { message ->
            detailsRetryAction = DetailsRecoveryAction.Download
            detailsDownloadError = message
            return
        }
        detailsDownloadError = null
        detailsDownloadMessage = null
        detailsDownloadChallengeUrl = null
        downloadChallengeUrls = downloadChallengeUrls - work.id
        val allowedSubmission = submission ?: run {
            detailsDownloadError = "Check availability before downloading."
            return
        }
        val job = withContext(Dispatchers.IO) {
            runCatching {
                repo.enqueueDownloadJob(
                    workId = work.id,
                    slug = slug,
                    title = allowedSubmission.title.ifBlank { work.title },
                    author = allowedSubmission.authorName.ifBlank { work.author },
                    category = allowedSubmission.categoryName.ifBlank { work.category },
                    contentType = allowedSubmission.contentType.ifBlank { work.contentType },
                    allowDownload = true,
                )
            }
        }.getOrElse { error ->
            detailsDownloadError = error.message ?: "Could not start download."
            refreshDownloadJobs()
            return
        }
        detailsDownloadBusy = true
        refreshDownloadJobs()
        launchDownloadJob(job)
    }

    /** Reads download availability through the supported first-page detail call; never enqueues or saves. */
    suspend fun checkDownloadAvailability() {
        val work = selected ?: return
        val client = apiClient ?: return
        if (detailsAvailabilityChecking || detailsDownloadBusy) return
        detailsRetryAction = DetailsRecoveryAction.CheckAvailability
        detailsRecoveryWorkId = work.id
        if (!hasSiteIdentity(work)) {
            detailsDownloadError = "This story cannot be saved offline."
            return
        }
        if (networkStatus() == DownloadConnection.Offline) {
            detailsDownloadError = "Offline. Connect to check download availability."
            return
        }
        val submission = liveSubmissions[work.id]
        val slug = submission?.slug ?: work.id.removePrefix("lit:")
        val requestId = ++detailsAvailabilityRequestId
        detailsAvailabilityChecking = true
        detailsAvailabilityBlockedReason = null
        detailsDownloadError = null
        detailsDownloadMessage = null
        detailsDownloadChallengeUrl = null
        try {
            val detail = fetchStoryPage(client, slug, 1)
            if (requestId != detailsAvailabilityRequestId || selected?.id != work.id) return
            when (detail) {
                is LiveResult.Ok -> {
                    val refreshed = detail.value.submission
                    cacheLiveSubmissions(listOf(refreshed))
                    val outcome = availabilityOutcomeForPage(refreshed.downloadPermission, detail.value.pagesCount)
                    detailsAvailabilityBlockedReason = outcome.message.takeIf { !outcome.canDownload }
                    detailsDownloadMessage = outcome.message
                }
                is LiveResult.ChallengeRequired -> {
                    detailsDownloadChallengeUrl = detail.verifyUrl
                    detailsDownloadError = detail.message
                }
                is LiveResult.Offline -> {
                    detailsDownloadError = "Offline. Connect to check download availability."
                }
                is LiveResult.RateLimited -> {
                    detailsDownloadError = "Too many requests. Wait a moment and check again."
                }
                is LiveResult.Unauthorized -> {
                    detailsDownloadError = "Sign in required to check this story."
                }
                else -> {
                    detailsDownloadError = "Could not check download availability. Try again."
                }
            }
        } finally {
            if (requestId == detailsAvailabilityRequestId && selected?.id == work.id) {
                detailsAvailabilityChecking = false
            }
        }
    }

    /** Preserves the original operation for Details recovery: check remains a check, never a download. */
    suspend fun retryDetailsRecovery(workId: String) {
        if (selected?.id != workId) return
        val job = downloadJobs.firstOrNull { it.workId == workId && isDownloadStateActive(it.state) }
        when (chooseDetailsRecoveryAction(
            rememberedAction = detailsRetryAction,
            rememberedWorkId = detailsRecoveryWorkId,
            currentWorkId = workId,
            hasFailedJob = job?.state == "failed",
        )) {
            DetailsRecoveryAction.CheckAvailability -> checkDownloadAvailability()
            DetailsRecoveryAction.Download -> {
                detailsRetryAction = DetailsRecoveryAction.Download
                detailsRecoveryWorkId = workId
                if (job?.state == "failed") retryDownloadJob(workId) else downloadSelectedWork()
            }
        }
    }

    private suspend fun runDownloadJob(initial: DownloadJob) {
        val client = apiClient
        if (client == null) {
            if (selected?.id == initial.workId) detailsDownloadBusy = false
            refreshDownloadJobs()
            return
        }
        val workId = initial.workId
        val generation = initial.generation
        val slug = initial.slug.trim().trim('/')
        activeDownloadLoops[workId] = generation
        if (selected?.id == workId) detailsDownloadBusy = true
        var firstSubmission: LiveSubmission? = null
        try {
            val started = withContext(Dispatchers.IO) {
                runCatching { repo.startDownloadJob(workId, generation) }.isSuccess
            }
            if (!started) {
                refreshDownloadJobs()
                return
            }
            val sequence = StoryDownloadSequence(slug)
            var totalPages = 0
            var pageNumber = 1
            while (true) {
                if (!loopIsCurrent(workId, generation)) return
                val blockReason = downloadNetworkBlockReason(networkStatus(), wifiOnlyDownloads)
                if (blockReason != null) {
                    waitDownloadJobAndReport(workId, generation, blockReason)
                    return
                }
                if (pageNumber > 1) {
                    val persisted = withContext(Dispatchers.IO) {
                        runCatching { repo.getDownloadJob(workId) }.getOrNull()
                    }
                    if (persisted == null || persisted.generation != generation || persisted.state != "running") {
                        refreshDownloadJobs()
                        return
                    }
                }
                val res = withContext(Dispatchers.IO) { client.fetchStoryPage(slug, pageNumber) }
                when (res) {
                    is LiveResult.Ok -> {
                        val page = res.value
                        val pageError = validateFetchedPage(slug, pageNumber, page)
                        if (pageError != null) {
                            failDownloadJobAndReport(workId, generation, pageError)
                            return
                        }
                        if (pageNumber == 1) {
                            totalPages = page.pagesCount
                            val meta = page.submission
                            downloadPermissionRefusalMessage(meta.downloadPermission)?.let { message ->
                                failDownloadJobAndReport(workId, generation, message)
                                return
                            }
                            firstSubmission = meta
                            cacheLiveSubmissions(listOf(meta))
                        } else if (page.pagesCount != totalPages) {
                            failDownloadJobAndReport(
                                workId,
                                generation,
                                "Story page count changed between pages.",
                            )
                            return
                        }
                        downloadPermissionRefusalMessage(page.submission.downloadPermission)?.let { message ->
                            failDownloadJobAndReport(workId, generation, message)
                            return
                        }
                        if (shouldAbortMultiPageDownload(totalPages, page.returnedPosition)) {
                            failDownloadJobAndReport(
                                workId,
                                generation,
                                PageIntegrityProblem.UnsupportedCase.message(),
                            )
                            return
                        }
                        val sequenceProblem = sequence.accept(
                            PageIdentity(
                                requestedPage = pageNumber,
                                returnedPosition = page.returnedPosition,
                                pagesCount = page.pagesCount,
                                slug = page.submission.slug,
                                paragraphs = page.paragraphs,
                            ),
                        )
                        if (sequenceProblem != null) {
                            failDownloadJobAndReport(
                                workId,
                                generation,
                                sequenceProblem.message(pageNumber),
                            )
                            return
                        }
                        val progressSaved = withContext(Dispatchers.IO) {
                            runCatching {
                                repo.setDownloadJobProgress(workId, generation, sequence.pages.size, totalPages)
                            }.isSuccess
                        }
                        refreshDownloadJobs()
                        if (!loopIsCurrent(workId, generation)) return
                        if (!progressSaved) {
                            failDownloadJobAndReport(workId, generation, "Couldn't save download progress. Try again.")
                            return
                        }
                        if (pageNumber >= totalPages) break
                        pageNumber++
                    }
                    is LiveResult.ChallengeRequired -> {
                        failDownloadJobAndReport(workId, generation, res.message, res.verifyUrl)
                        return
                    }
                    is LiveResult.Offline -> {
                        failDownloadJobAndReport(workId, generation, res.message)
                        return
                    }
                    is LiveResult.Unauthorized -> {
                        failDownloadJobAndReport(workId, generation, res.message)
                        return
                    }
                    is LiveResult.RateLimited -> {
                        failDownloadJobAndReport(workId, generation, res.message)
                        return
                    }
                    is LiveResult.NotFound -> {
                        failDownloadJobAndReport(workId, generation, res.message)
                        return
                    }
                    is LiveResult.Unavailable -> {
                        failDownloadJobAndReport(workId, generation, res.message)
                        return
                    }
                }
            }
            if (!loopIsCurrent(workId, generation)) return
            val sequenceError = sequence.finishError()
            if (sequenceError != null) {
                failDownloadJobAndReport(workId, generation, sequenceError)
                return
            }
            val verifiedPages = sequence.pages
            val publishBlock = downloadNetworkBlockReason(networkStatus(), wifiOnlyDownloads)
            if (publishBlock != null) {
                waitDownloadJobAndReport(workId, generation, publishBlock)
                return
            }
            val persisted = withContext(Dispatchers.IO) {
                runCatching { repo.getDownloadJob(workId) }.getOrNull()
            }
            if (persisted == null || persisted.generation != generation || persisted.state != "running") {
                refreshDownloadJobs()
                return
            }
            val meta = firstSubmission ?: return
            val chapters = if (totalPages == 1) {
                listOf(meta.title to verifiedPages[0].paragraphs)
            } else {
                verifiedPages.mapIndexed { index, page ->
                    (if (index == 0) "Page 1" else "Page ${index + 1}") to page.paragraphs
                }
            }
            val savedWork = withContext(Dispatchers.IO) {
                repo.upsertLiveWork(
                    workId = meta.workId,
                    coverKey = meta.workId,
                    title = meta.title,
                    author = meta.authorName.ifBlank { initial.author },
                    category = meta.categoryName.ifBlank { initial.category }.uppercase(),
                    contentType = meta.contentType,
                    sourceId = meta.slug,
                    chapters = chapters,
                    markDownloaded = true,
                    downloadGeneration = generation,
                )
            }
            if (!loopIsCurrent(workId, generation)) return
            works = withContext(Dispatchers.IO) { repo.listWorks("all") }
            offline = withContext(Dispatchers.IO) { repo.listWorks("offline") }
            saved = withContext(Dispatchers.IO) { repo.listWorks("saved") }
            history = withContext(Dispatchers.IO) { repo.listWorks("history") }
            downloadChallengeUrls = downloadChallengeUrls - workId
            if (selected?.id == savedWork.id) {
                selected = savedWork
                selectedIsDownloaded = true
                detailsDownloadMessage = "Saved for offline reading."
                detailsDownloadError = null
                detailsDownloadChallengeUrl = null
            }
            refreshDownloadJobs()
            refreshDownloadStorage()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (loopIsCurrent(workId, generation)) {
                failDownloadJobAndReport(workId, generation, error.message ?: "Download failed.")
            }
        } finally {
            if (activeDownloadLoops[workId] == generation) {
                activeDownloadLoops.remove(workId)
                if (selected?.id == workId) detailsDownloadBusy = false
            }
        }
    }

    suspend fun pauseDownloadJob(workId: String) {
        val job = downloadJobFor(workId) ?: return
        val generation = job.generation
        withContext(Dispatchers.IO) {
            runCatching { repo.pauseDownloadJob(workId, generation) }
        }
        if (activeDownloadLoops[workId] == generation) activeDownloadLoops.remove(workId)
        refreshDownloadJobs()
        if (selected?.id == workId) {
            detailsDownloadBusy = false
            detailsDownloadMessage = null
        }
    }

    suspend fun resumeDownloadJob(workId: String) {
        val job = downloadJobFor(workId)
        val work = selected?.takeIf { it.id == workId }
            ?: works.firstOrNull { it.id == workId }
            ?: offline.firstOrNull { it.id == workId }
        val deferred = work?.isDeferredMedia() ?: (
            job?.contentType.equals("audio", ignoreCase = true) ||
                job?.contentType.equals("poetry", ignoreCase = true)
            )
        if (job == null || !job.allowDownload || deferred || apiClient == null) {
            if (selected?.id == workId) detailsDownloadError = "Download is unavailable right now."
            refreshDownloadJobs()
            return
        }
        if (job.state == "failed") {
            val failure = classifyDownloadFailure(
                DownloadFailureInput(
                    lastError = job.lastError,
                    jobState = job.state,
                    pagesDone = job.pagesDone,
                    pagesTotal = job.pagesTotal,
                    allowDownload = job.allowDownload,
                ),
            )
            if (!failure.retryable && failure.category != DownloadFailureCategory.Challenge) {
                if (selected?.id == workId) {
                    detailsDownloadError = failure.message
                    detailsDownloadChallengeUrl = null
                }
                refreshDownloadJobs()
                return
            }
        }
        val resumed = withContext(Dispatchers.IO) {
            runCatching { repo.resumeDownloadJob(workId) }.getOrNull()
        }
        if (resumed == null) {
            refreshDownloadJobs()
            return
        }
        downloadChallengeUrls = downloadChallengeUrls - workId
        if (selected?.id == workId) {
            detailsDownloadError = null
            detailsDownloadChallengeUrl = null
            detailsDownloadMessage = null
            detailsAvailabilityBlockedReason = null
            detailsDownloadBusy = true
        }
        refreshDownloadJobs()
        launchDownloadJob(resumed)
    }

    suspend fun retryDownloadJob(workId: String) {
        resumeDownloadJob(workId)
    }

    suspend fun cancelDownloadJob(workId: String) {
        withContext(Dispatchers.IO) {
            runCatching { repo.cancelDownloadJob(workId) }
        }
        activeDownloadLoops.remove(workId)
        downloadChallengeUrls = downloadChallengeUrls - workId
        refreshDownloadJobs()
        if (selected?.id == workId) {
            detailsDownloadBusy = false
            detailsDownloadMessage = null
            detailsDownloadError = null
            detailsDownloadChallengeUrl = null
            detailsAvailabilityBlockedReason = null
        }
    }

    suspend fun removeSelectedDownload() {
        val work = selected ?: return
        detailsDownloadBusy = true
        detailsDownloadError = null
        detailsDownloadMessage = null
        activeDownloadLoops.remove(work.id)
        try {
            withContext(Dispatchers.IO) { repo.removeDownload(work.id) }
            works = withContext(Dispatchers.IO) { repo.listWorks("all") }
            offline = withContext(Dispatchers.IO) { repo.listWorks("offline") }
            saved = withContext(Dispatchers.IO) { repo.listWorks("saved") }
            history = withContext(Dispatchers.IO) { repo.listWorks("history") }
            reloadReadingStates()
            downloadChallengeUrls = downloadChallengeUrls - work.id
            detailsDownloadChallengeUrl = null
            detailsAvailabilityBlockedReason = null
            selected = works.firstOrNull { it.id == work.id } ?: work.copy(blockCount = 0L, wordCount = 0L)
            selectedIsDownloaded = false
            detailsDownloadMessage = "Removed offline copy. Reading position and bookmarks kept."
            refreshDownloadJobs()
            refreshDownloadStorage()
        } finally {
            detailsDownloadBusy = false
        }
    }

    suspend fun removeDownloadedCopy(workId: String) {
        val job = downloadJobFor(workId)
        if (job != null && isDownloadStateActive(job.state)) {
            withContext(Dispatchers.IO) { runCatching { repo.cancelDownloadJob(workId) } }
        }
        activeDownloadLoops.remove(workId)
        downloadChallengeUrls = downloadChallengeUrls - workId
        withContext(Dispatchers.IO) { repo.removeDownload(workId) }
        works = withContext(Dispatchers.IO) { repo.listWorks("all") }
        offline = withContext(Dispatchers.IO) { repo.listWorks("offline") }
        saved = withContext(Dispatchers.IO) { repo.listWorks("saved") }
        history = withContext(Dispatchers.IO) { repo.listWorks("history") }
        reloadReadingStates()
        refreshLists()
        selectedList?.let { list ->
            val refreshed = lists.firstOrNull { it.id == list.id }
            if (refreshed != null) {
                listItems = withContext(Dispatchers.IO) { repo.listItems(refreshed.id) }
            }
        }
        if (selected?.id == workId) {
            selected = works.firstOrNull { it.id == workId }
                ?: selected?.copy(blockCount = 0L, wordCount = 0L)
            selectedIsDownloaded = false
            detailsDownloadChallengeUrl = null
            detailsDownloadMessage = "Removed offline copy. Reading position and bookmarks kept."
        }
        refreshDownloadJobs()
        refreshDownloadStorage()
    }

    suspend fun loadLiveBrowse() {
        val client = apiClient ?: return
        val gen = ++liveBrowseGeneration
        val requestedLanguage = languageId
        liveCategoriesLoading = true
        popularTagsLoading = true
        liveCategoriesError = null
        liveBrowseChallengeUrl = null
        try {
            val catsRes = withContext(Dispatchers.IO) { client.fetchCategories(requestedLanguage) }
            if (gen != liveBrowseGeneration) return
            when (catsRes) {
                is LiveResult.Ok -> liveCategories = catsRes.value
                is LiveResult.ChallengeRequired -> {
                    liveBrowseChallengeUrl = catsRes.verifyUrl
                    liveCategoriesError = catsRes.message
                }
                is LiveResult.Offline -> liveCategoriesError = catsRes.message
                is LiveResult.Unauthorized -> liveCategoriesError = catsRes.message
                is LiveResult.RateLimited -> liveCategoriesError = catsRes.message
                is LiveResult.NotFound -> liveCategoriesError = catsRes.message
                is LiveResult.Unavailable -> liveCategoriesError = catsRes.message
            }
            liveCategoriesLoading = false

            val tagsRes = withContext(Dispatchers.IO) {
                client.fetchPopularTags(limit = 60, languageId = requestedLanguage)
            }
            if (gen != liveBrowseGeneration) return
            when (tagsRes) {
                is LiveResult.Ok -> popularTags = tagsRes.value
                is LiveResult.ChallengeRequired -> if (liveBrowseChallengeUrl == null) {
                    liveBrowseChallengeUrl = tagsRes.verifyUrl
                    liveCategoriesError = tagsRes.message
                }
                else -> Unit
            }
            popularTagsLoading = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == liveBrowseGeneration) {
                liveCategoriesLoading = false
                popularTagsLoading = false
            }
        }
    }

    suspend fun openLiveCategoryFeed(
        category: LiveCategory,
        order: LiveFeedOrder = LiveFeedOrder.TopRated,
        period: LivePeriod = liveFeedPeriod,
        navigate: Boolean = true,
    ) {
        activeLiveCategory = category
        liveFeedOrder = order
        liveFeedPeriod = period
        liveFeedRawPopularItems = emptyList()
        liveFeedItems = emptyList()
        liveFeedPage = 1
        liveFeedTotalPages = 1
        liveFeedError = null
        liveFeedChallengeUrl = null
        if (navigate) tab = Route.CategoryFeed
        fetchLiveCategoryPage(category, order, period, page = 1, append = false)
    }

    suspend fun setLiveFeedOrder(order: LiveFeedOrder) {
        val cat = activeLiveCategory ?: return
        val wasRanked = liveFeedOrder.isRanked
        liveFeedOrder = order
        if (wasRanked && order.isRanked && liveFeedRawPopularItems.isNotEmpty()) {
            liveFeedItems = sortPopularSubmissions(liveFeedRawPopularItems, order)
            return
        }
        liveFeedRawPopularItems = emptyList()
        liveFeedItems = emptyList()
        liveFeedPage = 1
        liveFeedTotalPages = 1
        liveFeedError = null
        liveFeedChallengeUrl = null
        fetchLiveCategoryPage(cat, order, liveFeedPeriod, page = 1, append = false)
    }

    suspend fun setLiveFeedPeriod(period: LivePeriod) {
        val cat = activeLiveCategory ?: return
        liveFeedPeriod = period
        if (!liveFeedOrder.isRanked) return
        liveFeedRawPopularItems = emptyList()
        liveFeedItems = emptyList()
        liveFeedPage = 1
        liveFeedTotalPages = 1
        liveFeedError = null
        liveFeedChallengeUrl = null
        fetchLiveCategoryPage(cat, liveFeedOrder, period, page = 1, append = false)
    }

    suspend fun loadMoreLiveFeed() {
        val cat = activeLiveCategory ?: return
        if (liveFeedLoading || liveFeedPage >= liveFeedTotalPages) return
        fetchLiveCategoryPage(cat, liveFeedOrder, liveFeedPeriod, page = liveFeedPage + 1, append = true)
    }

    private suspend fun fetchLiveCategoryPage(
        category: LiveCategory,
        order: LiveFeedOrder,
        period: LivePeriod,
        page: Int,
        append: Boolean,
    ) {
        val client = apiClient ?: return
        val gen = ++liveFeedGeneration
        liveFeedLoading = true
        liveFeedError = null
        liveFeedChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) {
                if (order.isRanked) {
                    client.fetchPopularStories(category.id, period, page)
                } else {
                    client.fetchCategoryFeed(category.id, order, page)
                }
            }
            if (gen != liveFeedGeneration) return
            when (res) {
                is LiveResult.Ok -> {
                    cacheLiveSubmissions(res.value.items)
                    if (order.isRanked) {
                        val combined = if (append) {
                            (liveFeedRawPopularItems + res.value.items).distinctBy { it.workId }
                        } else res.value.items
                        liveFeedRawPopularItems = combined
                        liveFeedItems = sortPopularSubmissions(combined, order)
                    } else {
                        liveFeedRawPopularItems = emptyList()
                        liveFeedItems = if (append) (liveFeedItems + res.value.items).distinctBy { it.workId } else res.value.items
                    }
                    liveFeedPage = res.value.page
                    liveFeedTotalPages = res.value.totalPages
                }
                is LiveResult.ChallengeRequired -> {
                    liveFeedChallengeUrl = res.verifyUrl
                    liveFeedError = res.message
                }
                is LiveResult.Offline -> liveFeedError = res.message
                is LiveResult.Unauthorized -> liveFeedError = res.message
                is LiveResult.RateLimited -> liveFeedError = res.message
                is LiveResult.NotFound -> liveFeedError = res.message
                is LiveResult.Unavailable -> liveFeedError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == liveFeedGeneration) liveFeedLoading = false
        }
    }

    fun openSearchFromPopularTag(tag: String) {
        val clean = tag.trim()
        if (clean.isEmpty()) return
        openSearchFromTags(setOf(clean), tab)
    }

    fun openSearchFromTags(tags: Set<String>, origin: Route) {
        val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (clean.isEmpty()) return
        if (searchEngine == SearchEngine.LitXdb) {
            if (!switchSearchEngineState(SearchEngine.Literotica)) return
        }
        searchDetailsReturn = captureDetailsHistory(origin, selected, detailsFrom, detailsStack)
        searchOrigin = origin
        searchEntryFocusRequested = false
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        searchExplicitIncomingQuery = false
        searchDraftQuery = ""
        searchAdvancedQuery = ""
        searchAdvancedTagsText = clean.joinToString(", ")
        searchAdvancedExcludedTagsText = ""
        searchDraftError = null
        availableTimeOption = null
        searchDraftAvailableTimeOption = null
        searchDraftFilters = SearchFilters(tags = clean, liveSort = "vote desc")
        litxdbDraftOptions = LitXdbSearchOptions()
        searchSpec = SearchSpec(
            query = "",
            filters = searchDraftFilters,
            engine = SearchEngine.Literotica,
            litxdb = LitXdbSearchOptions(),
        )
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
        tab = Route.Search
    }

    suspend fun openLiveSeries(
        seriesId: Int,
        seriesTitle: String,
        from: Route = Route.Details,
        fallbackOrder: List<Int> = emptyList(),
    ) {
        val client = apiClient ?: return
        val effectiveFallback = fallbackOrder.ifEmpty {
            if (liveSeriesId == seriesId) liveSeriesFallbackOrder else emptyList()
        }
        val generation = ++liveSeriesGeneration
        liveSeriesReturnTo = from
        liveSeriesFallbackOrder = effectiveFallback
        liveSeriesId = seriesId
        liveSeriesTitle = seriesTitle
        liveSeriesWorks = emptyList()
        liveSeriesMeta = null
        liveSeriesLoading = true
        liveSeriesError = null
        liveSeriesChallengeUrl = null
        tab = Route.Series
        try {
            val worksRes = withContext(Dispatchers.IO) { client.fetchSeriesWorks(seriesId) }
            if (generation != liveSeriesGeneration) return
            when (worksRes) {
                is LiveResult.Ok -> {
                    cacheLiveSubmissions(worksRes.value)
                    val selectedSeries = selected?.let { liveSubmissions[it.id]?.series }
                        ?.takeIf { it.id == seriesId }
                    val base = seriesInfoCache[seriesId]
                        ?: selectedSeries
                        ?: liveSubmissions.values.firstNotNullOfOrNull { sub ->
                            sub.series?.takeIf { it.id == seriesId }
                        }
                    val order = selectedSeries?.order.orEmpty()
                        .ifEmpty { effectiveFallback }
                        .ifEmpty { base?.order.orEmpty() }
                    val worksItems = worksRes.value.map { sub ->
                        LiveSeriesItem(id = sub.id, title = sub.title, slug = sub.slug)
                    }
                    val mergedItems = (worksItems + base?.items.orEmpty())
                        .filter { it.id > 0 && it.slug.isNotBlank() }
                        .distinctBy { it.id }
                    seriesInfoCache = seriesInfoCache + (
                        seriesId to LiveSeriesInfo(
                            id = seriesId,
                            title = seriesTitle.ifBlank { base?.title.orEmpty() },
                            url = base?.url.orEmpty(),
                            order = order,
                            items = mergedItems,
                        )
                    )
                    seriesInfoStates = seriesInfoStates + (seriesId to SeriesInfoLoadState(loaded = true))
                    liveSeriesWorks = if (order.isNotEmpty()) {
                        worksRes.value.sortedBy { sub -> order.indexOf(sub.id).let { if (it >= 0) it else Int.MAX_VALUE } }
                    } else worksRes.value
                }
                is LiveResult.ChallengeRequired -> {
                    liveSeriesChallengeUrl = worksRes.verifyUrl
                    liveSeriesError = worksRes.message
                }
                is LiveResult.Offline -> liveSeriesError = worksRes.message
                is LiveResult.Unauthorized -> liveSeriesError = worksRes.message
                is LiveResult.RateLimited -> liveSeriesError = worksRes.message
                is LiveResult.NotFound -> liveSeriesError = worksRes.message
                is LiveResult.Unavailable -> liveSeriesError = worksRes.message
            }
            liveSeriesLoading = false
            val metaRes = try {
                withContext(Dispatchers.IO) { client.fetchSeriesMeta(seriesId) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            when (metaRes) {
                is LiveResult.Ok -> if (generation == liveSeriesGeneration && liveSeriesId == seriesId) {
                    liveSeriesMeta = metaRes.value
                }
                else -> Unit
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (generation == liveSeriesGeneration) liveSeriesLoading = false
        }
    }

    suspend fun openLiveAuthor(authorId: Int, authorName: String, from: Route = Route.Details) {
        val client = apiClient ?: return
        val generation = ++liveAuthorGeneration
        authorFrom = from
        liveAuthorProfile = LiveAuthorProfile(authorId, authorName, "", 0, 0)
        liveAuthorWorks = emptyList()
        liveAuthorPage = 1
        liveAuthorTotalPages = 1
        liveAuthorLoading = true
        liveAuthorError = null
        liveAuthorChallengeUrl = null
        tab = Route.Author
        try {
            if (authorId > 0) {
                val profileRes = withContext(Dispatchers.IO) { client.fetchAuthorProfile(authorId) }
                if (generation != liveAuthorGeneration) return
                when (profileRes) {
                    is LiveResult.Ok -> liveAuthorProfile = profileRes.value
                    is LiveResult.ChallengeRequired -> {
                        liveAuthorChallengeUrl = profileRes.verifyUrl
                        liveAuthorError = profileRes.message
                    }
                    else -> Unit
                }
            }
            val queryAuthor = liveAuthorProfile?.username?.takeIf { it.isNotBlank() } ?: authorName
            if (queryAuthor.isNotBlank()) {
                val worksRes = withContext(Dispatchers.IO) {
                    client.searchStories("", author = queryAuthor, page = 1, languageId = languageId)
                }
                if (generation != liveAuthorGeneration) return
                when (worksRes) {
                    is LiveResult.Ok -> {
                        cacheLiveSubmissions(worksRes.value.items)
                        liveAuthorWorks = worksRes.value.items
                        liveAuthorPage = worksRes.value.page
                        liveAuthorTotalPages = worksRes.value.totalPages
                        liveAuthorError = null
                        liveAuthorChallengeUrl = null
                    }
                    is LiveResult.ChallengeRequired -> {
                        liveAuthorChallengeUrl = worksRes.verifyUrl
                        liveAuthorError = worksRes.message
                    }
                    is LiveResult.Offline -> liveAuthorError = worksRes.message
                    is LiveResult.Unauthorized -> liveAuthorError = worksRes.message
                    is LiveResult.RateLimited -> liveAuthorError = worksRes.message
                    is LiveResult.NotFound -> liveAuthorError = worksRes.message
                    is LiveResult.Unavailable -> liveAuthorError = worksRes.message
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (generation == liveAuthorGeneration) liveAuthorLoading = false
        }
    }

    suspend fun loadMoreLiveAuthorWorks() {
        val client = apiClient ?: return
        val authorName = liveAuthorProfile?.username?.takeIf { it.isNotBlank() } ?: return
        if (liveAuthorLoading || liveAuthorPage >= liveAuthorTotalPages) return
        val generation = ++liveAuthorGeneration
        liveAuthorLoading = true
        liveAuthorError = null
        liveAuthorChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) {
                client.searchStories("", author = authorName, page = liveAuthorPage + 1, languageId = languageId)
            }
            if (generation != liveAuthorGeneration) return
            when (res) {
                is LiveResult.Ok -> {
                    cacheLiveSubmissions(res.value.items)
                    liveAuthorWorks = (liveAuthorWorks + res.value.items).distinctBy { it.workId }
                    liveAuthorPage = res.value.page
                    liveAuthorTotalPages = res.value.totalPages
                    liveAuthorError = null
                    liveAuthorChallengeUrl = null
                }
                is LiveResult.ChallengeRequired -> {
                    liveAuthorChallengeUrl = res.verifyUrl
                    liveAuthorError = res.message
                }
                is LiveResult.Offline -> liveAuthorError = res.message
                is LiveResult.Unauthorized -> liveAuthorError = res.message
                is LiveResult.RateLimited -> liveAuthorError = res.message
                is LiveResult.NotFound -> liveAuthorError = res.message
                is LiveResult.Unavailable -> liveAuthorError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (generation == liveAuthorGeneration) liveAuthorLoading = false
        }
    }

    fun clearLiveSeriesAndAuthor() {
        liveSeriesGeneration++
        liveAuthorGeneration++
        liveSeriesId = null
        liveSeriesReturnTo = Route.Details
        liveSeriesFallbackOrder = emptyList()
        liveSeriesWorks = emptyList()
        liveSeriesMeta = null
        liveSeriesLoading = false
        liveSeriesError = null
        liveSeriesChallengeUrl = null
        liveAuthorProfile = null
        liveAuthorWorks = emptyList()
        liveAuthorLoading = false
        liveAuthorError = null
        liveAuthorChallengeUrl = null
    }

    suspend fun openLiveSubmission(submission: LiveSubmission, cacheBeforeFetch: Boolean = true) {
        val request = beginReaderOpen(loading = true)
        try {
            lastSeriesRetryItem = null
            lastSharedStorySlug = null
            lastAttemptedLiveSubmission = submission
            startOpenTiming("progressive_page1")
            liveReaderError = null
            liveReaderChallengeUrl = null
            if (cacheBeforeFetch) cacheLiveSubmissions(listOf(submission))
            val result = openLiveProgressive(submission, submission.slug, cacheBeforeFetch, request)
            if (!isReaderOpenCurrent(request) || result.cancelled) return
            if (result.opened) {
                liveReaderChallengeUrl = null
                liveReaderError = null
                return
            }
            if (apiClient == null) {
                pendingReaderOpen = null
                openLiveDetails(submission)
                return
            }
            liveReaderChallengeUrl = result.challengeUrl
            liveReaderError = result.message ?: "Could not open this story."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            finishReaderOpen(request)
        }
    }

    private suspend fun fetchStoryPage(
        client: LiteroticaApiClient,
        slug: String,
        page: Int,
    ): LiveResult<LiveStoryPage> = withContext(Dispatchers.IO) { client.fetchStoryPage(slug, page) }

    /**
     * Opens a live work progressively: a valid local copy (downloaded, complete
     * cache or resumed partial session) opens without network; otherwise page
     * one is fetched once and stored as a bounded partial revision.
     */
    private suspend fun openLiveProgressive(
        submission: LiveSubmission?,
        slug: String,
        cacheBeforeFetch: Boolean,
        request: ReaderOpenRequest,
    ): ProgressiveOpenResult {
        if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
        val cleanSlug = LiteroticaApiClient.normalizeStorySlug(slug)
        if (cleanSlug.isEmpty()) {
            return ProgressiveOpenResult(false, message = "Story link is missing a story slug.")
        }
        val workId = "lit:$cleanSlug"
        if (cacheBeforeFetch && submission != null) cacheLiveSubmissions(listOf(submission))
        val localManifest = runCatching {
            withContext(Dispatchers.IO) { repo.openReader(workId) }
        }.getOrNull()
        if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
        val localWork = runCatching {
            withContext(Dispatchers.IO) { repo.openWork(workId) }
        }.getOrNull()
        if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
        if (localManifest != null && localManifest.blockCount > 0L && localWork != null) {
            val partialResume = isPartialPageRevision(
                localManifest.partial,
                localManifest.pagesDone,
                localManifest.pagesTotal,
            )
            pendingReaderOpen = (pendingReaderOpen ?: PendingReaderOpen(
                System.nanoTime(),
                "local_cache",
                0,
                0,
            )).copy(
                strategy = if (partialResume) "progressive_resume" else "local_cache",
                pagesTotal = localManifest.pagesTotal.coerceAtLeast(0),
                pagesFetched = 0,
            )
            openReader(localWork, preserveTiming = true, openRequest = request)
            return if (reader?.work?.id == workId) {
                ProgressiveOpenResult(true)
            } else {
                ProgressiveOpenResult(false, message = "This story could not be opened.")
            }
        }
        val client = apiClient
            ?: return ProgressiveOpenResult(false, message = "Live reading needs a connection.")
        val res = fetchStoryPage(client, cleanSlug, 1)
        if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
        val page = when (res) {
            is LiveResult.Ok -> {
                val fetched = res.value
                val problem = validateFetchedPage(cleanSlug, 1, fetched)
                if (problem != null) {
                    return ProgressiveOpenResult(false, message = problem)
                }
                pendingReaderOpen = (pendingReaderOpen ?: PendingReaderOpen(
                    System.nanoTime(),
                    "progressive_page1",
                    0,
                    0,
                )).copy(
                    strategy = "progressive_page1",
                    pagesTotal = fetched.pagesCount,
                    pagesFetched = 1,
                )
                fetched
            }
            is LiveResult.ChallengeRequired -> return ProgressiveOpenResult(
                false,
                challengeUrl = res.verifyUrl,
                message = res.message,
            )
            is LiveResult.Offline -> return ProgressiveOpenResult(
                false,
                offline = true,
                message = res.message,
            )
            is LiveResult.Unauthorized -> return ProgressiveOpenResult(false, message = res.message)
            is LiveResult.RateLimited -> return ProgressiveOpenResult(false, message = res.message)
            is LiveResult.NotFound -> return ProgressiveOpenResult(false, message = res.message)
            is LiveResult.Unavailable -> return ProgressiveOpenResult(false, message = res.message)
        }
        val meta = page.submission
        cacheLiveSubmissions(listOf(meta))
        val opened = runCatching {
            withContext(Dispatchers.IO) {
                repo.beginPartialLiveWork(
                    workId = meta.workId,
                    coverKey = meta.workId,
                    title = meta.title,
                    author = meta.authorName.ifBlank { submission?.authorName ?: "" },
                    category = meta.categoryName.ifBlank { submission?.categoryName ?: "" }.uppercase(),
                    contentType = meta.contentType,
                    sourceId = meta.slug,
                    pagesTotal = page.pagesCount,
                    firstPage = page.paragraphs,
                )
            }
        }.getOrElse { error ->
            if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
            return ProgressiveOpenResult(
                false,
                message = error.message ?: "Could not prepare this story for reading.",
            )
        }
        if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
        val updatedWorks = withContext(Dispatchers.IO) { repo.listWorks("all") }
        if (!isReaderOpenCurrent(request)) return ProgressiveOpenResult(false, cancelled = true)
        works = updatedWorks
        openReader(opened.work, preserveTiming = true, openRequest = request)
        return if (reader?.work?.id == opened.work.id) {
            ProgressiveOpenResult(true)
        } else {
            ProgressiveOpenResult(false, message = "This story could not be opened.")
        }
    }

    private fun startOpenTiming(strategy: String, pagesTotal: Int = 0, pagesFetched: Int = 0) {
        pendingReaderOpen = PendingReaderOpen(
            startNanos = System.nanoTime(),
            strategy = strategy,
            pagesTotal = pagesTotal,
            pagesFetched = pagesFetched,
        )
    }

    private fun markReaderLoadedForTiming(manifest: ReaderManifest) {
        val pending = pendingReaderOpen ?: return
        pendingReaderOpen = pending.copy(
            pagesTotal = if (manifest.pagesTotal > 0) manifest.pagesTotal else pending.pagesTotal,
            loadedNanos = System.nanoTime(),
        )
    }

    /** Called by ReaderScreen when the first required block actually lays out. */
    fun reportReaderFirstParagraphLaidOut(epoch: Long) {
        val current = reader ?: return
        if (current.epoch != epoch) return
        val pending = pendingReaderOpen ?: return
        val now = System.nanoTime()
        val firstMs = ((now - pending.startNanos) / 1_000_000L).coerceAtLeast(0L)
        val loadedMs = pending.loadedNanos?.let {
            ((it - pending.startNanos) / 1_000_000L).coerceAtLeast(0L)
        }
        lastReaderOpenMetrics = ReaderOpenMetrics(
            strategy = pending.strategy,
            pagesTotal = pending.pagesTotal,
            pagesFetched = pending.pagesFetched,
            requestToFirstParagraphMs = firstMs,
            requestToLoadedMs = loadedMs,
        )
        pendingReaderOpen = null
    }

    private fun cancelReaderPageFetch() {
        readerFetchGeneration += 1
        readerFetchJob?.cancel()
        readerFetchJob = null
        readerFetchState = null
    }

    private fun activeReaderFetchState(
        generation: Long,
        workId: String,
        revisionId: Long,
        epoch: Long,
    ): ReaderFetchStatus? {
        val currentReader = reader ?: return null
        if (currentReader.epoch != epoch ||
            currentReader.work.id != workId ||
            currentReader.manifest.revisionId != revisionId
        ) return null
        val state = readerFetchState ?: return null
        if (isStaleReaderPageResponse(
                generation = generation,
                currentGeneration = readerFetchGeneration,
                workId = workId,
                currentWorkId = state.workId,
                revisionId = revisionId,
                currentRevisionId = state.revisionId,
            )
        ) return null
        if (isStaleReaderPageResponse(
                generation = generation,
                currentGeneration = readerFetchGeneration,
                workId = workId,
                currentWorkId = currentReader.work.id,
                revisionId = revisionId,
                currentRevisionId = currentReader.manifest.revisionId,
            )
        ) return null
        return state
    }

    fun dismissLiveReaderError() {
        liveReaderError = null
        liveReaderChallengeUrl = null
    }

    private fun beginReaderOpen(loading: Boolean): ReaderOpenRequest {
        val request = readerOpenOwnership.begin(loading)
        liveReaderLoading = readerOpenOwnership.loading
        sharedStoryOpening = false
        sharedStoryOpenSlug = null
        return request
    }

    private fun isReaderOpenCurrent(request: ReaderOpenRequest): Boolean =
        readerOpenOwnership.isCurrent(request)

    private fun setReaderOpenLoading(request: ReaderOpenRequest, loading: Boolean) {
        if (readerOpenOwnership.setLoading(request, loading)) {
            liveReaderLoading = loading
        }
    }

    private fun finishReaderOpen(request: ReaderOpenRequest): Boolean {
        val cleared = readerOpenOwnership.finish(request)
        if (cleared) liveReaderLoading = false
        return cleared
    }

    private fun invalidateReaderOpen() {
        readerOpenOwnership.invalidate()
        liveReaderLoading = false
        sharedStoryOpening = false
        sharedStoryOpenSlug = null
        pendingReaderOpen = null
    }

    private fun clearMemberContentOnly() {
        // NX-12: never restore a different or expired account's open panel.
        storyDisclosure = StoryDisclosureState("")
        storyInfoVisibleListKey = null
        memberActivity = emptyList()
        memberActivityArchived = false
        memberActivityLoading = false
        memberActivityError = null
        memberActivityHasMore = false
        memberActivityFeedState = ActivityFeedState()
        memberActivityNewIds = emptySet()
        memberActivityLoaded = false
        memberActivityChallengeUrl = null
        memberActivityOps.cancel()
        memberActivityRequestContext = null
        memberActivityRetryLoadMore = false
        memberHomeActivity = emptyList()
        memberHomeActivityLoading = false
        memberHomeActivityError = null
        memberHomeActivityChallengeUrl = null
        memberHomeActivityLoaded = false
        memberHomeActivityOps.cancel()
        memberHomeActivityRowsById.clear()
        seenMarkers = null
        memberActivityRowsById.clear()
        memberPendingCollectionKind = null
        memberCollectionShortcutMessage = null
        memberLists = emptyList()
        memberListsLoading = false
        memberListsError = null
        memberListsChallengeUrl = null
        memberListsOps.cancel()
        memberSelectedList = null
        memberListItems = emptyList()
        memberListUnsupportedCount = 0
        memberListInvalidCount = 0
        memberListQuery = ""
        memberListQueryDraft = ""
        memberListPage = 1
        memberListLastPage = 1
        memberListRequestedPage = 1
        memberListItemsLoading = false
        memberListItemsError = null
        memberListItemsLoaded = false
        memberListItemsInterrupted = false
        memberListItemsRestricted = false
        memberListItemsChallengeUrl = null
        memberListItemsOps.cancel()
        memberListRequestContext = null
        memberCoordinator.invalidateLists()
        memberSection = AccountSection.Home
        memberListSort = MemberListSort.DateAdded
        memberListScrollIndex = 0
        memberListScrollOffset = 0
        memberActivityScrollAnchors = memberActivityScrollAnchors.reset()
        memberCollectionsScrollAnchor = MemberScrollAnchor()
        memberListsInterrupted = false
        memberListsRestricted = false
    }

    private fun clearMemberPrivateState(status: MemberSessionStatus = MemberSessionStatus.SignedOut) {
        memberCoordinator.nextGeneration()
        apiClient?.clearCloudflareClearance()
        memberSession = null
        memberSessionStatus = status
        memberQuarantined = false
        memberSessionSavedForCurrentAccount = false
        memberPersistenceWarning = null
        memberAccountNotice = null
        memberSavedLoginNotice = null
        memberPendingRoute = null
        memberResumedRoute = null
        memberAuthOps.cancel()
        memberAuthBusy = false
        memberAuthError = null
        memberChallengeUrl = null
        memberChallengeFromSignIn = false
        memberChallengeGeneration = -1L
        memberSessionState.onLogout()
        clearMemberSeenMarkers()
        memberCoordinator.markCleared(status)
        clearMemberContentOnly()
    }

    fun clearMemberAccountNotice() {
        memberAccountNotice = null
    }

    fun clearMemberChallenge() {
        memberChallengeUrl = null
        memberAuthError = null
        memberChallengeFromSignIn = false
        memberChallengeGeneration = -1L
    }

    private suspend fun invalidateMemberVault(): VaultClearOutcome? = vaultOwner?.invalidate()

    /**
     * AUD-06: Persistent-mode cancel/sign-in start advances the vault ordering generation before
     * any suspension, so an older in-flight save token cannot commit. SessionOnly never touches
     * the vault owner.
     */
    private fun beginMemberVaultFence(policy: MemberLoginPolicy): VaultInvalidationToken? {
        if (!shouldFenceMemberVault(policy.mode, policy.canSaveToken)) return null
        val owner = vaultOwner ?: return null
        val invalidation = owner.beginInvalidation()
        memberVaultClearPending = true
        return invalidation
    }

    private fun completeMemberVaultFence(
        invalidation: VaultInvalidationToken?,
        priorPresence: MemberCredentialPresence,
        generation: Long,
        signInFence: Boolean = false,
    ) {
        if (invalidation == null) return
        val owner = vaultOwner ?: return
        val outcomeVersion = memberAuthOutcomeVersion
        memberScope.launch {
            val outcome = owner.completeInvalidation(invalidation)
            memberVaultClearPending = owner.hasPendingClear()
            if (outcome != null && memberCoordinator.generation == generation &&
                memberAuthOutcomeVersion == outcomeVersion
            ) {
                if (outcome.isDurableSuccess()) {
                    memberCredentialPresence = credentialPresenceAfterClearAttempt(outcome, priorPresence)
                    memberCredentialFailureReason = null
                }
                if (signInFence) {
                    if (!outcome.isDurableSuccess()) {
                        memberPersistenceWarning = "Previous saved login couldn't be cleared. Retry cleanup."
                    }
                } else if (memberSession == null) {
                    memberPersistenceWarning = logoutWarningForClear(outcome)
                }
            }
        }
    }

    suspend fun retryMemberVaultClear() {
        if (memberRemovalBusy || memberSignOutBusy) return
        memberRemovalBusy = true
        val retryGeneration = memberCoordinator.generation
        try {
            withContext(NonCancellable) {
                val priorPresence = memberCredentialPresence
                val priorReason = memberCredentialFailureReason
                val outcome = vaultOwner?.retryPendingClear()
                memberVaultClearPending = vaultOwner?.hasPendingClear() == true
                if (isAccountSwitchStale(retryGeneration, memberCoordinator.generation)) {
                    return@withContext
                }
                if (memberSession != null) {
                    if (outcome != null) {
                        if (outcome.isDurableSuccess()) {
                            memberCredentialPresence = MemberCredentialPresence.Absent
                            memberCredentialFailureReason = null
                            if (memberSessionSavedForCurrentAccount) memberPersistenceWarning = null
                        } else {
                            memberCredentialPresence = credentialPresenceAfterClearAttempt(outcome, priorPresence)
                            memberCredentialFailureReason = priorReason
                            memberPersistenceWarning = "Couldn't clear saved login data. Retry before closing the app."
                        }
                    }
                    return@withContext
                }
                val pending = memberVaultClearPending
                if (outcome == null) return@withContext
                val activeKind = lastMemberSignOutKind ?: MemberSignOutKind.LocalRemoval
                if (outcome.isDurableSuccess()) {
                    memberCredentialPresence = MemberCredentialPresence.Absent
                    memberCredentialFailureReason = null
                    memberPersistenceWarning = null
                    memberAccountNotice = localSignOutResultMessage(activeKind, outcome)
                    memberAuthError = null
                } else {
                    memberCredentialPresence = credentialPresenceAfterClearAttempt(outcome, priorPresence)
                    memberCredentialFailureReason = priorReason
                    val notice = localSignOutResultMessage(activeKind, outcome)
                    memberPersistenceWarning = notice
                    memberAccountNotice = notice
                }
            }
        } finally {
            memberRemovalBusy = false
            memberPendingSignOutKind = null
        }
    }

    private fun resolvedPresenceFallback(prior: MemberCredentialPresence): MemberCredentialPresence =
        if (prior == MemberCredentialPresence.Checking) MemberCredentialPresence.ReadFailed else prior

    private suspend fun restoreMemberSessionOnce(force: Boolean = false) {
        if (memberRestoreAttempted && !force) return
        memberRestoreAttempted = true
        when (val restoredMemory = memberSessionState.restoreForRotation()) {
            is MemberSessionRestore.Verified -> {
                // SessionOnly or opted-out/failed Persistent memory survives ordinary rotation only.
                // It is never serialized to disk and no vault operation is performed.
                memberCredentialPresence = restoredMemory.presence
                memberCredentialFailureReason = null
                memberSessionSavedForCurrentAccount = false
                memberPersistenceWarning = if (restoredMemory.persistence == MemberMemoryPersistence.SaveFailed) {
                    persistenceWarningForWrite(true)
                } else {
                    null
                }
                if (memberCoordinator.acceptVerified(restoredMemory.session, memberCoordinator.generation)) {
                    clearMemberContentOnly()
                    memberSession = restoredMemory.session
                    memberQuarantined = false
                    memberSessionStatus = MemberSessionStatus.Verified
                    memberAuthError = null
                    memberChallengeUrl = null
                    memberChallengeFromSignIn = false
                    memberChallengeGeneration = -1L
                    memberSavedLoginNotice = null
                    syncPendingRoutesFromCoordinator()
                }
                return
            }
            is MemberSessionRestore.Quarantined -> {
                // A rejected or quarantined process session must not return as Verified after
                // recreation, and private content must remain locked.
                memberCredentialPresence = restoredMemory.presence
                memberCredentialFailureReason = null
                memberSessionSavedForCurrentAccount = false
                val generation = memberCoordinator.beginRestore(restoredMemory.session)
                    ?: memberCoordinator.nextGeneration()
                clearMemberContentOnly()
                memberCoordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unavailable)
                memberSession = restoredMemory.session
                memberQuarantined = memberCoordinator.quarantined
                memberSessionStatus = memberCoordinator.status
                memberAuthError = sectionDeniedMessage()
                memberChallengeUrl = null
                memberChallengeFromSignIn = false
                memberChallengeGeneration = -1L
                syncPendingRoutesFromCoordinator()
                return
            }
            MemberSessionRestore.Absent -> Unit
        }
        if (memberLoginPolicy.mode == NativeAuthMode.SessionOnly) {
            // B is memory-only: after process death or expiry there is no vault read to try.
            memberCredentialPresence = MemberCredentialPresence.Absent
            memberCredentialFailureReason = null
            memberSession = null
            memberSessionStatus = MemberSessionStatus.SignedOut
            memberQuarantined = false
            memberAuthError = null
            return
        }
        val owner = vaultOwner ?: run {
            memberCredentialPresence = MemberCredentialPresence.Absent
            memberCredentialFailureReason = null
            return
        }
        val restoreGeneration = memberCoordinator.generation
        val priorPresence = memberCredentialPresence
        val priorStatus = memberSessionStatus
        val fallbackPresence = resolvedPresenceFallback(priorPresence)
        val readToken = owner.beginAttempt()
        memberCredentialPresence = MemberCredentialPresence.Checking
        memberCredentialFailureReason = null
        memberSessionStatus = MemberSessionStatus.Restoring
        val readResult = try {
            owner.read(readToken)
        } catch (cancelled: CancellationException) {
            if (memberCoordinator.generation == restoreGeneration) {
                // Rotation can cancel the startup read; allow the retained state's next load to retry it.
                memberRestoreAttempted = false
            }
            if (memberCoordinator.generation == restoreGeneration &&
                memberCredentialPresence == MemberCredentialPresence.Checking
            ) {
                memberCredentialPresence = fallbackPresence
                if (fallbackPresence == MemberCredentialPresence.ReadFailed) {
                    memberCredentialFailureReason = VaultFailureReason.Unknown
                }
                if (memberSession == null && memberSessionStatus == MemberSessionStatus.Restoring) {
                    memberSessionStatus = priorStatus.takeIf { it != MemberSessionStatus.Restoring }
                        ?: MemberSessionStatus.Unavailable
                }
            }
            throw cancelled
        }
        // A sign-in, removal or invalidation that started while the read was in flight wins.
        if (memberCoordinator.generation != restoreGeneration || !owner.isCurrent(readToken)) {
            if (memberCoordinator.generation == restoreGeneration &&
                memberCredentialPresence == MemberCredentialPresence.Checking
            ) {
                memberCredentialPresence = fallbackPresence
                if (fallbackPresence == MemberCredentialPresence.ReadFailed) {
                    memberCredentialFailureReason = VaultFailureReason.Unknown
                }
                if (memberSession == null && memberSessionStatus == MemberSessionStatus.Restoring) {
                    memberSessionStatus = priorStatus.takeIf { it != MemberSessionStatus.Restoring }
                        ?: MemberSessionStatus.Unavailable
                }
            }
            return
        }
        val presence = credentialPresenceForReadResult(readResult)
        if (presence == null) {
            // A stale read must never leave the Account surface stuck in Checking.
            memberCredentialPresence = fallbackPresence
            if (fallbackPresence == MemberCredentialPresence.ReadFailed) {
                memberCredentialFailureReason = VaultFailureReason.Unknown
            }
            if (memberSession == null && memberSessionStatus == MemberSessionStatus.Restoring) {
                memberSessionStatus = priorStatus.takeIf { it != MemberSessionStatus.Restoring }
                    ?: MemberSessionStatus.Unavailable
            }
            return
        }
        val outcome = when (readResult) {
            MemberVaultReadResult.Stale -> return
            is MemberVaultReadResult.Fresh -> readResult.outcome
        }
        when (outcome) {
            VaultReadOutcome.Absent -> {
                memberCredentialPresence = presence
                memberCredentialFailureReason = null
                memberSession = null
                memberSessionStatus = MemberSessionStatus.SignedOut
                memberAuthError = null
            }
            is VaultReadOutcome.Restored -> {
                memberCredentialPresence = presence
                memberCredentialFailureReason = null
                val restored = outcome.session
                if (!isValidRestoredSession(restored)) {
                    memberCredentialPresence = MemberCredentialPresence.ReadFailed
                    memberCredentialFailureReason = VaultFailureReason.CorruptRecord
                    memberSession = null
                    memberSessionStatus = MemberSessionStatus.SignedOut
                    memberAuthError = credentialReadFailureMessage(VaultFailureReason.CorruptRecord)
                } else if (!memberLoginPolicy.canRestoreToVerified) {
                    // SessionOnly and Unavailable builds must not restore a saved JWT into
                    // a verifiable session; keep it quarantined for explicit removal.
                    memberCredentialPresence = presence
                    memberCredentialFailureReason = null
                    memberSession = null
                    memberSessionStatus = MemberSessionStatus.IdentityLocked
                    memberAuthError = "Saved login cannot be restored without approved restart support. " +
                        "Sign in again or remove the saved login."
                } else {
                    val generation = memberCoordinator.beginRestore(restored) ?: memberCoordinator.nextGeneration()
                    clearMemberContentOnly()
                    memberSession = restored
                    memberQuarantined = false
                    memberAuthError = null
                    memberChallengeUrl = null
                    memberChallengeFromSignIn = false
                    memberSessionStatus = MemberSessionStatus.Verifying
                    memberScope.launch {
                        verifyMemberSession(generation, MemberVerificationOrigin.ColdRestore)
                    }
                }
            }
            is VaultReadOutcome.TransientFailure -> {
                memberCredentialPresence = presence
                memberCredentialFailureReason = outcome.reason
                memberSession = null
                memberSessionStatus = MemberSessionStatus.Unavailable
                memberAuthError = credentialReadFailureMessage(outcome.reason)
            }
            is VaultReadOutcome.Unrecoverable -> {
                memberCredentialPresence = presence
                memberCredentialFailureReason = outcome.reason
                memberSession = null
                memberSessionStatus = MemberSessionStatus.SignedOut
                memberAuthError = credentialReadFailureMessage(outcome.reason)
            }
        }
        // AUTH68: one reason per launch, overwritten in place; null on a healthy or absent record.
        memberSavedLoginNotice = savedLoginExplanation(
            savedLoginDiagnosisForRead(outcome, memberVaultClearPending),
            sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly,
        )
    }

    private suspend fun verifyMemberSession(
        generation: Long,
        origin: MemberVerificationOrigin,
    ) {
        if (!memberCoordinator.beginVerification(generation)) return
        val session = memberSession ?: run {
            memberCoordinator.finishVerification(generation)
            memberSessionStatus = MemberSessionStatus.SignedOut
            return
        }
        val priorPresence = memberCredentialPresence
        val priorReason = memberCredentialFailureReason
        val candidateCheck = checkActivationCandidate(session, System.currentTimeMillis() / 1000L)
        if (candidateCheck != ActivationCandidateCheck.Eligible) {
            memberSessionState.onExpired(session)
            memberCoordinator.finishVerification(generation)
            memberCoordinator.nextGeneration()
            memberCoordinator.markCleared(MemberSessionStatus.ExpiredOrRevoked)
            clearMemberContentOnly()
            memberSession = null
            memberSessionStatus = MemberSessionStatus.ExpiredOrRevoked
            memberQuarantined = false
            memberChallengeUrl = null
            memberChallengeFromSignIn = false
            memberChallengeGeneration = -1L
            syncPendingRoutesFromCoordinator()
            memberAuthError = candidateCheckMessage(candidateCheck)
            memberSavedLoginNotice = savedLoginExplanation(
                savedLoginDiagnosisForVerification(candidateCheck),
                sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly,
            )
            clearInvalidSavedCredential(memberCoordinator.generation, priorPresence, priorReason)
            return
        }
        // H-02 v2: a held session is rechecked only through the session-dependent member read.
        // Cold restore remains fail-closed inside the orchestrator; fresh sign-in uses attemptSignIn.
        val recheck = nativeAuthOrchestrator.recheckHeldSession(
            session = session,
            generation = generation,
            origin = origin,
            isCurrent = { memberCoordinator.isCurrent(it) },
        )
        if (!memberCoordinator.isCurrent(generation)) {
            memberCoordinator.finishVerification(generation)
            return
        }
        when (recheck) {
            NativeMemberRecheckOutcome.Stale -> {
                memberCoordinator.finishVerification(generation)
                return
            }
            is NativeMemberRecheckOutcome.Verified -> {
                memberCoordinator.finishVerification(generation)
                memberCoordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok)
                memberCoordinator.invalidateLists()
                memberLists = emptyList()
                memberListsError = null
                memberListsChallengeUrl = null
                memberListsRestricted = false
                memberListsInterrupted = false
                memberSession = recheck.session
                memberQuarantined = memberCoordinator.quarantined
                memberSessionStatus = memberCoordinator.status
                memberSessionState.rememberVerified(
                    recheck.session,
                    persistence = MemberMemoryPersistence.SessionOnly,
                    presence = memberCredentialPresence,
                )
                memberAuthError = null
                memberChallengeUrl = null
                memberChallengeFromSignIn = false
                memberChallengeGeneration = -1L
                memberSavedLoginNotice = null
                syncPendingRoutesFromCoordinator()
            }
            is NativeMemberRecheckOutcome.Challenge -> {
                memberSessionState.onSectionRejected(session)
                memberCoordinator.finishVerification(generation)
                memberCoordinator.applyCheckOutcome(generation, MemberCheckOutcome.Challenge(recheck.verifyUrl))
                memberSessionStatus = memberCoordinator.status
                memberQuarantined = memberCoordinator.quarantined
                memberChallengeUrl = recheck.verifyUrl
                memberChallengeFromSignIn = false
                memberChallengeGeneration = -1L
                syncPendingRoutesFromCoordinator()
                memberAuthError = recheck.message
                memberSavedLoginNotice = savedLoginDiagnosisForCheck(
                    MemberCheckOutcome.Challenge(recheck.verifyUrl),
                )?.let {
                    savedLoginExplanation(it, sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly)
                }
            }
            is NativeMemberRecheckOutcome.Rejected -> {
                memberSessionState.onExpired(session)
                memberCoordinator.finishVerification(generation)
                memberCoordinator.nextGeneration()
                memberCoordinator.markCleared(MemberSessionStatus.ExpiredOrRevoked)
                clearMemberContentOnly()
                memberSession = null
                memberSessionStatus = MemberSessionStatus.ExpiredOrRevoked
                memberQuarantined = false
                memberChallengeUrl = null
                memberChallengeFromSignIn = false
                memberChallengeGeneration = -1L
                syncPendingRoutesFromCoordinator()
                memberAuthError = recheck.decision.explanation
                // AUTH68: keep the cause after the record is cleared, where no banner survives.
                val expiryCheck = checkActivationCandidate(session, System.currentTimeMillis() / 1000L)
                memberSavedLoginNotice = savedLoginExplanation(
                    if (expiryCheck == ActivationCandidateCheck.Eligible) {
                        SavedLoginDiagnosis.ServerRejected
                    } else {
                        savedLoginDiagnosisForVerification(expiryCheck)
                    },
                    sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly,
                )
                clearInvalidSavedCredential(memberCoordinator.generation, priorPresence, priorReason)
            }
            is NativeMemberRecheckOutcome.Unconfirmed -> {
                memberSessionState.clear()
                memberSavedLoginNotice = savedLoginDiagnosisForCheck(
                    memberCheckOutcomeForRecheck(recheck.decision),
                )?.let {
                    savedLoginExplanation(it, sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly)
                }
                if (memberLoginPolicy.mode == NativeAuthMode.SessionOnly) {
                    // SessionOnly has no saved credential to lock; an unverifiable memory session
                    // returns to explicit sign-in instead of a locked dead-end surface.
                    memberCoordinator.finishVerification(generation)
                    memberCoordinator.nextGeneration()
                    memberCoordinator.markCleared(MemberSessionStatus.SignedOut)
                    clearMemberContentOnly()
                    memberSession = null
                    memberSessionStatus = MemberSessionStatus.SignedOut
                    memberQuarantined = false
                    memberChallengeUrl = null
                    memberChallengeFromSignIn = false
                    memberChallengeGeneration = -1L
                    syncPendingRoutesFromCoordinator()
                    memberAuthError = recheck.decision.explanation ?: "Could not verify this session. Sign in again."
                    return
                }
                memberCoordinator.finishVerification(generation)
                memberCoordinator.applyCheckOutcome(generation, memberCheckOutcomeForRecheck(recheck.decision))
                memberSessionStatus = memberCoordinator.status
                memberQuarantined = memberCoordinator.quarantined
                memberChallengeUrl = null
                memberChallengeFromSignIn = false
                memberChallengeGeneration = -1L
                syncPendingRoutesFromCoordinator()
                memberAuthError = recheck.decision.explanation
            }
            is NativeMemberRecheckOutcome.Failure -> applyRecheckFailure(generation, session, recheck.message)
            is NativeMemberRecheckOutcome.Blocked -> applyRecheckFailure(generation, session, recheck.message)
        }
    }

    private fun applyRecheckFailure(generation: Long, session: MemberSession, message: String) {
        memberCoordinator.finishVerification(generation)
        memberSavedLoginNotice = savedLoginDiagnosisForCheck(
            MemberCheckOutcome.Unavailable,
        )?.let {
            savedLoginExplanation(it, sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly)
        }
        if (memberLoginPolicy.mode == NativeAuthMode.SessionOnly) {
            memberSessionState.onExpired(session)
            memberCoordinator.nextGeneration()
            memberCoordinator.markCleared(MemberSessionStatus.SignedOut)
            clearMemberContentOnly()
            memberSession = null
            memberSessionStatus = MemberSessionStatus.SignedOut
            memberQuarantined = false
            memberChallengeUrl = null
            memberChallengeFromSignIn = false
            memberChallengeGeneration = -1L
            syncPendingRoutesFromCoordinator()
            memberAuthError = message.ifBlank { "Could not verify this session. Sign in again." }
            return
        }
        memberCoordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unavailable)
        memberSessionStatus = memberCoordinator.status
        memberQuarantined = memberCoordinator.quarantined
        memberChallengeUrl = null
        memberChallengeFromSignIn = false
        memberChallengeGeneration = -1L
        syncPendingRoutesFromCoordinator()
        memberAuthError = message.ifBlank { "Could not verify this session. Try again." }
    }

    /** A confirmed-invalid saved login must not retry on every launch. */
    private suspend fun clearInvalidSavedCredential(
        clearGeneration: Long,
        priorPresence: MemberCredentialPresence,
        priorReason: VaultFailureReason?,
    ) {
        if (memberLoginPolicy.mode != NativeAuthMode.Persistent) return
        if (priorPresence != MemberCredentialPresence.Present &&
            priorPresence != MemberCredentialPresence.ReadFailed
        ) return
        val owner = vaultOwner ?: return
        val outcome = withContext(NonCancellable) {
            clearRejectedSavedCredential(memberLoginPolicy.mode, owner)
        }
        if (isAccountSwitchStale(clearGeneration, memberCoordinator.generation) || memberSession != null) return
        if (outcome == null && owner.isAvailable) return
        val effectiveOutcome = outcome ?: VaultClearOutcome.Cleared
        memberVaultClearPending = owner.hasPendingClear()
        memberCredentialPresence = credentialPresenceAfterClearAttempt(effectiveOutcome, priorPresence)
        memberCredentialFailureReason = if (memberCredentialPresence == MemberCredentialPresence.Absent) {
            null
        } else {
            priorReason
        }
        memberPersistenceWarning = savedLoginClearWarningFor(effectiveOutcome)
        memberSessionSavedForCurrentAccount = false
    }

    private fun candidateCheckMessage(check: ActivationCandidateCheck): String {
        val sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly
        return when (check) {
            ActivationCandidateCheck.MissingExpiry,
            ActivationCandidateCheck.MalformedExpiry,
            ActivationCandidateCheck.Expired,
            -> if (sessionOnly) {
                "Your sign-in session expired or has no valid expiry. Sign in again."
            } else {
                "Your saved session expired or is no longer valid. Sign in again."
            }
            ActivationCandidateCheck.InvalidToken,
            ActivationCandidateCheck.InvalidSubject,
            -> if (sessionOnly) {
                "This sign-in could not be verified. Sign in again."
            } else {
                "Saved login could not be verified. Sign in again."
            }
            ActivationCandidateCheck.Eligible -> ""
        }
    }

    private suspend fun handleMemberUnauthorized(generation: Long, session: MemberSession) {
        if (isStaleMemberResult(generation, memberCoordinator.generation)) return
        val current = memberSession ?: return
        if (current.userId != session.userId || current.jwt != session.jwt) return
        if (!memberCoordinator.markRejected(generation)) return
        // A single section 401 is not confirmed invalid login. Lock private views and quarantine
        // further data requests, but keep the saved login so a later approved recheck can recover.
        memberCoordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unavailable)
        memberSessionStatus = memberCoordinator.status
        memberQuarantined = memberCoordinator.quarantined
        memberSessionState.onSectionRejected(session)
        memberChallengeUrl = null
        memberAuthError = sectionDeniedMessage()
        syncPendingRoutesFromCoordinator()
    }

    private fun sectionDeniedMessage(): String =
        if (memberLoginPolicy.mode == NativeAuthMode.Persistent) {
            "Access denied for this section. Your saved login is kept on this device."
        } else {
            "Access denied for this section. Private views stay locked; sign in again to retry."
        }

    /** Recheck a restored session on foreground and retry transient/expired local state once. */
    fun onAppForeground() {
        val session = memberSession
        if (session == null) {
            if (vaultOwner?.isAvailable == true && memberSessionStatus == MemberSessionStatus.Unavailable) {
                memberScope.launch { restoreMemberSessionOnce(force = true) }
            }
            return
        }
        if (memberCoordinator.isVerificationInFlight()) return
        // A quarantined session stays locked until an explicit user retry; foreground return
        // must not automatically clear or re-promote it.
        if (memberQuarantined) return
        val now = System.currentTimeMillis() / 1000L
        if (needsVerificationBeforeUse(session, memberSessionStatus, now)) {
            val generation = memberCoordinator.generation
            memberScope.launch {
                verifyMemberSession(generation, MemberVerificationOrigin.ForegroundRetry)
            }
        }
    }

    suspend fun retryMemberSession() {
        // Ignore a late manual-verification callback after logout, removal or account switch.
        if (memberChallengeFromSignIn && memberChallengeGeneration != memberCoordinator.generation) {
            return
        }
        // A manual challenge during fresh sign-in returns to credential entry and never falls
        // back to vault restore or replays the cleared password.
        if (memberChallengeFromSignIn) {
            clearMemberChallenge()
            return
        }
        if (memberSession == null) {
            if (vaultOwner?.isAvailable == true) restoreMemberSessionOnce(force = true)
            return
        }
        val generation = memberCoordinator.generation
        verifyMemberSession(generation, MemberVerificationOrigin.ForegroundRetry)
    }

    /**
     * Manual verification completion is bound to the member generation that launched it.
     * Late callbacks after logout, removal or account switch are ignored.
     */
    suspend fun completeMemberChallenge(expectedGeneration: Long, returnToCredentialEntry: Boolean) {
        if (expectedGeneration != memberCoordinator.generation) return
        if (returnToCredentialEntry || memberChallengeFromSignIn) {
            clearMemberChallenge()
            return
        }
        retryMemberSession()
    }

    suspend fun ifMemberGenerationCurrent(expectedGeneration: Long, action: suspend () -> Unit) {
        if (expectedGeneration == memberCoordinator.generation) action()
    }

    fun requestMemberRoute(section: AccountSection, listId: Int? = null) {
        memberCoordinator.requestRoute(section, listId)
        syncPendingRoutesFromCoordinator()
    }

    fun discardPendingMemberRoute() {
        memberCoordinator.discardPendingRoute()
        syncPendingRoutesFromCoordinator()
    }

    private fun syncPendingRoutesFromCoordinator() {
        memberPendingRoute = memberCoordinator.pendingRoute
        memberResumedRoute = memberCoordinator.resumedRoute
    }

    fun selectMemberSection(section: AccountSection) {
        if (memberPendingCollectionKind != null) {
            memberPendingCollectionKind = null
            memberCollectionShortcutMessage = null
        }
        memberSection = section
    }

    /** AC-03: remember the latest Home shortcut intent until the session's list index resolves it. */
    internal fun openMemberCollectionShortcut(kind: MemberCollectionKind) {
        memberPendingCollectionKind = kind
        memberCollectionShortcutMessage = null
        memberSection = AccountSection.Collections
    }

    /** AC-03: resolve once by stable list ID for the same session; missing lists stay explicit. */
    suspend fun resolvePendingMemberCollectionShortcut() {
        val kind = memberPendingCollectionKind ?: return
        val boundGeneration = memberCoordinator.generation
        val rawLists = memberLists.map { list -> list.toRawMemberList() }
        val listsLoaded = memberListsAreLoaded()
        val listsFailed = memberListsError != null ||
            memberListsChallengeUrl != null ||
            memberListsRestricted ||
            memberListsInterrupted
        when (val resolution = resolveMemberCollectionShortcut(kind, rawLists, listsLoaded, listsFailed)) {
            MemberCollectionShortcutResolution.Pending -> return
            MemberCollectionShortcutResolution.Missing -> {
                if (!memberListIntentStillOwned(boundGeneration, memberCoordinator.generation)) return
                memberPendingCollectionKind = null
                memberCollectionShortcutMessage = when (kind) {
                    MemberCollectionKind.FavoriteStories ->
                        "Favorite Stories was not returned by the website lists read. Refresh the lists or open Reading Lists on the website."
                    MemberCollectionKind.ReadLater ->
                        "Read Later was not returned by the website lists read. Refresh the lists or open Reading Lists on the website."
                    else -> "That collection was not returned by the website lists read."
                }
            }
            is MemberCollectionShortcutResolution.Found -> {
                val list = memberLists.firstOrNull { it.id == resolution.list.id } ?: return
                if (!memberListIntentStillOwned(boundGeneration, memberCoordinator.generation)) return
                memberPendingCollectionKind = null
                memberCollectionShortcutMessage = null
                openMemberList(list)
            }
        }
    }

    fun selectMemberListSort(sort: MemberListSort) {
        memberListSort = sort
    }

    fun saveMemberListScroll(index: Int, offset: Int) {
        memberListScrollIndex = index.coerceAtLeast(0)
        memberListScrollOffset = offset.coerceAtLeast(0)
    }

    fun saveMemberActivityScroll(archived: Boolean, index: Int, offset: Int) {
        memberActivityScrollAnchors = memberActivityScrollAnchors.saved(archived, index, offset)
    }

    fun saveMemberCollectionsScroll(index: Int, offset: Int) {
        memberCollectionsScrollAnchor = MemberScrollAnchor(index, offset).normalized
    }

    fun clearResumedMemberRoute() {
        memberCoordinator.clearResumedRoute()
        syncPendingRoutesFromCoordinator()
    }

    fun memberCanRequestData(): Boolean =
        canUseMemberCredentials(memberSessionStatus, memberQuarantined) &&
            memberSession != null && apiClient != null

    /**
     * AC-07: check local expiry before every private dispatch, coalescing revalidation through
     * the coordinator. Expired or unverified sessions never send a private request.
     */
    private suspend fun freshMemberSessionForRequest(): MemberSession? {
        var session = memberSession ?: return null
        val now = System.currentTimeMillis() / 1000L
        if (checkActivationCandidate(session, now) != ActivationCandidateCheck.Eligible) {
            val generation = memberCoordinator.generation
            verifyMemberSession(generation, MemberVerificationOrigin.ForegroundRetry)
            session = memberSession ?: return null
        }
        if (!memberCanRequestData()) return null
        if (checkActivationCandidate(session, System.currentTimeMillis() / 1000L) != ActivationCandidateCheck.Eligible) {
            return null
        }
        return session
    }

    suspend fun signInMember(
        username: String,
        password: String,
        persistOptIn: Boolean = false,
    ) {
        if (memberAuthBusy) return
        val loginPolicy = memberLoginPolicy
        if (!memberSignInAllowed(
                identityContractAvailability(),
                identityVerifierInstalled,
                identityRestartProofApproved,
            ) || loginPolicy.mode == NativeAuthMode.Unavailable
        ) {
            memberAuthError = loginPolicy.explanation
            return
        }
        memberAuthOutcomeVersion++
        val priorPresence = memberCredentialPresence
        lastMemberSignOutKind = null
        val vaultFence = if (persistOptIn) beginMemberVaultFence(loginPolicy) else null
        memberSessionState.onAccountSwitch()
        val authOp = memberAuthOps.begin()
        val generation = memberCoordinator.beginSignIn()
        clearMemberContentOnly()
        memberAuthBusy = true
        memberAuthError = null
        memberChallengeUrl = null
        memberChallengeFromSignIn = false
        memberChallengeGeneration = -1L
        memberAccountNotice = null
        memberSavedLoginNotice = null
        memberSession = null
        memberSessionStatus = MemberSessionStatus.SignedOut
        memberQuarantined = false
        memberSessionSavedForCurrentAccount = false
        if (!memberVaultClearPending) memberPersistenceWarning = null
        memberResumedRoute = null
        completeMemberVaultFence(vaultFence, priorPresence, generation, signInFence = true)
        try {
            val outcome = nativeAuthOrchestrator.attemptSignIn(
                username = username.trim(),
                password = password,
                generation = generation,
                persistOptIn = persistOptIn,
                isCurrent = { current ->
                    memberCoordinator.isCurrent(current) && memberAuthOps.isCurrent(authOp)
                },
                promote = { candidate, promotedGeneration ->
                    if (!memberCoordinator.isCurrent(promotedGeneration) || !memberAuthOps.isCurrent(authOp)) {
                        false
                    } else {
                        // This authorizes the candidate inside the coordinator only. Do not
                        // publish Compose-visible signed-in state until persistence has returned.
                        memberCoordinator.acceptVerified(candidate, promotedGeneration)
                    }
                },
            )
            if (!memberAuthOps.isCurrent(authOp) || !memberCoordinator.isCurrent(generation)) return
            when (outcome) {
                is NativeAuthOutcome.Blocked -> memberAuthError = outcome.message
                is NativeAuthOutcome.Challenge -> {
                    memberChallengeFromSignIn = true
                    memberChallengeGeneration = generation
                    memberChallengeUrl = outcome.verifyUrl
                    memberAuthError = outcome.message
                }
                is NativeAuthOutcome.Failure -> {
                    discardPendingMemberRoute()
                    memberAuthError = outcome.message
                }
                is NativeAuthOutcome.Unconfirmed -> {
                    memberSession = null
                    memberSessionStatus = MemberSessionStatus.SignedOut
                    memberQuarantined = false
                    discardPendingMemberRoute()
                    memberAuthError = outcome.decision.explanation ?: "Could not confirm this account. Sign in again."
                }
                is NativeAuthOutcome.Rejected -> {
                    memberSession = null
                    memberSessionStatus = MemberSessionStatus.ExpiredOrRevoked
                    memberQuarantined = false
                    discardPendingMemberRoute()
                    memberAuthError = outcome.decision.explanation ?: "Could not confirm this account. Sign in again."
                }
                NativeAuthOutcome.Stale -> Unit
                is NativeAuthOutcome.Verified -> {
                    // The orchestrator calls its promotion guard before an opted-in vault write,
                    // but publishes Verified only after that write has completed (or failed with
                    // an explicit session-only fallback). Keep UI state hidden until this point.
                    if (!memberCoordinator.isCurrent(generation) || !memberAuthOps.isCurrent(authOp) ||
                        memberCoordinator.current != outcome.session
                    ) return
                    clearMemberContentOnly()
                    memberSession = outcome.session
                    memberQuarantined = memberCoordinator.quarantined
                    memberSessionStatus = memberCoordinator.status
                    handleLitxdbUserChanged(rotateScope = true)
                    syncPendingRoutesFromCoordinator()
                    memberAuthError = null
                    when (val persistence = outcome.persistence) {
                        NativeAuthPersistence.NotPersisted,
                        NativeAuthPersistence.OptedOut,
                        -> {
                            // B or A opt-out: session stays in process memory; no vault write.
                            val nextPresence = when {
                                memberCredentialPresence == MemberCredentialPresence.Checking ->
                                    if (priorPresence == MemberCredentialPresence.Checking) {
                                        MemberCredentialPresence.Absent
                                    } else {
                                        priorPresence
                                    }
                                else -> memberCredentialPresence
                            }
                            memberCredentialPresence = nextPresence
                            memberSessionState.rememberVerified(
                                outcome.session,
                                persistence = if (persistence == NativeAuthPersistence.OptedOut) {
                                    MemberMemoryPersistence.OptedOut
                                } else {
                                    MemberMemoryPersistence.SessionOnly
                                },
                                presence = nextPresence,
                            )
                            memberVaultClearPending = vaultOwner?.hasPendingClear() == true
                            if (!memberVaultClearPending) memberPersistenceWarning = null
                            memberSessionSavedForCurrentAccount = false
                        }
                        is NativeAuthPersistence.Saved -> {
                            memberSessionState.clear()
                            memberVaultClearPending = vaultOwner?.hasPendingClear() == true
                            memberPersistenceWarning = null
                            memberCredentialPresence = MemberCredentialPresence.Present
                            memberCredentialFailureReason = null
                            memberSessionSavedForCurrentAccount = true
                        }
                        is NativeAuthPersistence.Failed -> {
                            val nextPresence = when {
                                persistence.pendingClearResolved -> MemberCredentialPresence.Absent
                                memberCredentialPresence == MemberCredentialPresence.Checking ->
                                    if (priorPresence == MemberCredentialPresence.Checking) {
                                        MemberCredentialPresence.Absent
                                    } else {
                                        priorPresence
                                    }
                                else -> memberCredentialPresence
                            }
                            memberCredentialPresence = nextPresence
                            if (persistence.pendingClearResolved) memberCredentialFailureReason = null
                            memberSessionState.rememberVerified(
                                outcome.session,
                                persistence = MemberMemoryPersistence.SaveFailed,
                                presence = nextPresence,
                            )
                            memberVaultClearPending = vaultOwner?.hasPendingClear() == true
                            memberPersistenceWarning = persistenceWarningForWrite(true)
                            memberSessionSavedForCurrentAccount = false
                        }
                    }
                    // AUTH68: records whether this launch's opt-in write committed. Null on success.
                    memberSavedLoginNotice = savedLoginExplanation(
                        savedLoginDiagnosisForWrite(outcome.persistence),
                        sessionOnly = memberLoginPolicy.mode == NativeAuthMode.SessionOnly,
                    )
                }
            }
            memberAuthOutcomeVersion++
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (memberAuthOps.isCurrent(authOp)) memberAuthError = "Could not sign in. Try again."
            memberAuthOutcomeVersion++
        } finally {
            if (memberAuthOps.finish(authOp)) memberAuthBusy = false
            if (memberCredentialPresence == MemberCredentialPresence.Checking &&
                memberSession == null && !memberAuthBusy
            ) {
                memberCredentialPresence = if (priorPresence == MemberCredentialPresence.Checking) {
                    MemberCredentialPresence.Absent
                } else {
                    priorPresence
                }
            }
        }
    }

    /** Explicit sign-in cancel: drops the in-flight attempt, fences a Persistent-mode vault save, and keeps Library. */
    fun cancelMemberSignIn() {
        nativeAuthOrchestrator.cancelPendingAttempt()
        memberAuthOutcomeVersion++
        val priorPresence = memberCredentialPresence
        val vaultFence = beginMemberVaultFence(memberLoginPolicy)
        clearMemberPrivateState(MemberSessionStatus.SignedOut)
        memberAuthBusy = false
        memberAccountNotice = null
        memberPersistenceWarning = null
        completeMemberVaultFence(vaultFence, priorPresence, memberCoordinator.generation)
    }

    /** Local-only removal: never contacts the site and never touches local Library data. */
    suspend fun removeSavedMemberLogin() {
        if (memberRemovalBusy) return
        if (!canOfferRemoveSavedLogin(memberCredentialPresence)) return
        memberAuthOutcomeVersion++
        val priorPresence = memberCredentialPresence
        val priorReason = memberCredentialFailureReason
        memberRemovalBusy = true
        lastMemberSignOutKind = MemberSignOutKind.LocalRemoval
        memberPendingSignOutKind = MemberSignOutKind.LocalRemoval
        memberCredentialPresence = MemberCredentialPresence.Checking
        memberCredentialFailureReason = null
        try {
            withContext(NonCancellable) {
                clearMemberPrivateState(MemberSessionStatus.SignedOut)
                val clearGeneration = memberCoordinator.generation
                val outcome = invalidateMemberVault()
                withContext(Dispatchers.IO) { seenMarkerStore?.clear() }
                if (isAccountSwitchStale(clearGeneration, memberCoordinator.generation)) return@withContext
                seenMarkers = null
                val effectiveOutcome = if (outcome == null && vaultOwner?.isAvailable != true) {
                    VaultClearOutcome.Cleared
                } else {
                    outcome
                }
                memberVaultClearPending = vaultOwner?.hasPendingClear() == true
                memberCredentialPresence = credentialPresenceAfterClearAttempt(effectiveOutcome, priorPresence)
                memberCredentialFailureReason = if (memberCredentialPresence == MemberCredentialPresence.Absent) {
                    null
                } else {
                    priorReason
                }
                memberPersistenceWarning = null
                memberAccountNotice = localSignOutResultMessage(MemberSignOutKind.LocalRemoval, effectiveOutcome)
                memberAuthError = null
            }
        } finally {
            if (memberCredentialPresence == MemberCredentialPresence.Checking &&
                memberSession == null && !memberAuthBusy
            ) {
                memberCredentialPresence = priorPresence
                memberCredentialFailureReason = priorReason
            }
            memberRemovalBusy = false
            memberPendingSignOutKind = null
        }
    }

    /** Active sign-out: clears private state immediately, then best-effort server logout. */
    suspend fun signOutActiveMember() {
        if (memberSignOutBusy) return
        handleLitxdbUserChanged(rotateScope = true)
        memberAuthOutcomeVersion++
        val priorPresence = memberCredentialPresence
        val priorReason = memberCredentialFailureReason
        val signOutKind = signOutKindForCurrentState(
            hasSession = memberSession != null,
            status = memberSessionStatus,
        )
        lastMemberSignOutKind = signOutKind
        memberSignOutBusy = true
        memberPendingSignOutKind = signOutKind
        memberCredentialPresence = MemberCredentialPresence.Checking
        memberCredentialFailureReason = null
        val jwt = memberSession?.jwt?.takeIf { it.isNotBlank() }
        try {
            withContext(NonCancellable) {
                clearMemberPrivateState(MemberSessionStatus.SignedOut)
                val clearGeneration = memberCoordinator.generation
                val outcome = invalidateMemberVault()
                withContext(Dispatchers.IO) { seenMarkerStore?.clear() }
                if (isAccountSwitchStale(clearGeneration, memberCoordinator.generation)) return@withContext
                seenMarkers = null
                val effectiveOutcome = if (outcome == null && vaultOwner?.isAvailable != true) {
                    VaultClearOutcome.Cleared
                } else {
                    outcome
                }
                memberVaultClearPending = vaultOwner?.hasPendingClear() == true
                memberCredentialPresence = credentialPresenceAfterClearAttempt(effectiveOutcome, priorPresence)
                memberCredentialFailureReason = if (memberCredentialPresence == MemberCredentialPresence.Absent) {
                    null
                } else {
                    priorReason
                }
                memberPersistenceWarning = null
                memberAccountNotice = localSignOutResultMessage(signOutKind, effectiveOutcome)
                memberAuthError = null
                if (shouldCallRemoteLogout(signOutKind, jwt != null) && apiClient != null && jwt != null) {
                    memberScope.launch {
                        // The UI only ever reports the local sign-out result; remote status stays
                        // best-effort and is never presented as proof of revocation.
                        withContext(Dispatchers.IO) { runCatching { apiClient.logout(jwt) } }
                    }
                }
            }
        } finally {
            if (memberCredentialPresence == MemberCredentialPresence.Checking &&
                memberSession == null && !memberAuthBusy
            ) {
                memberCredentialPresence = priorPresence
                memberCredentialFailureReason = priorReason
            }
            memberSignOutBusy = false
            memberPendingSignOutKind = null
        }
    }

    val memberActivityEmptyMessage: String?
        get() = activityEmptyMessage(memberActivityFeedState)

    /**
     * AC-02: Home's Latest activity preview always reads Current and owns its own request
     * state, so Archive rows, loading or errors can never appear on Home.
     */
    suspend fun loadMemberHomeActivity() {
        if (memberHomeActivityLoading) return
        val boundGeneration = memberCoordinator.generation
        val session = freshMemberSessionForRequest() ?: return
        if (!memberListIntentStillOwned(boundGeneration, memberCoordinator.generation)) return
        val client = apiClient ?: return
        val generation = boundGeneration
        val op = memberHomeActivityOps.begin()
        memberHomeActivityLoading = true
        memberHomeActivityError = null
        memberHomeActivityChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) { client.fetchActivity(session.jwt, archived = false, lastId = null) }
            if (!shouldPublishSectionResult(generation, memberCoordinator.generation, memberHomeActivityOps.isCurrent(op))) return
            when (res) {
                is LiveResult.Ok -> {
                    if (memberQuarantined) return
                    val liveRows = res.value.rows
                    cacheLiveSubmissions(liveRows.map { it.submission })
                    memberHomeActivityRowsById.clear()
                    liveRows.forEach { memberHomeActivityRowsById[it.id] = it }
                    memberHomeActivity = liveRows
                    memberHomeActivityLoaded = true
                }
                is LiveResult.Unauthorized -> {
                    handleMemberUnauthorized(generation, session)
                    return
                }
                is LiveResult.ChallengeRequired -> {
                    memberHomeActivityChallengeUrl = res.verifyUrl
                    memberHomeActivityError = res.message
                }
                is LiveResult.Offline -> memberHomeActivityError = res.message
                is LiveResult.RateLimited -> memberHomeActivityError = res.message
                is LiveResult.NotFound -> memberHomeActivityError = res.message
                is LiveResult.Unavailable -> memberHomeActivityError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (shouldPublishSectionResult(generation, memberCoordinator.generation, memberHomeActivityOps.isCurrent(op))) {
                memberHomeActivityError = "Couldn't load activity. Try again."
            }
        } finally {
            if (shouldClearBusy(memberHomeActivityOps.finish(op), memberCoordinator.isCurrent(generation))) {
                memberHomeActivityLoading = false
            }
        }
    }

    suspend fun retryMemberHomeActivity() {
        loadMemberHomeActivity()
    }

    suspend fun loadMemberActivity(archived: Boolean = memberActivityArchived, loadMore: Boolean = false) {
        if (memberActivityLoading && archived == memberActivityArchived && !loadMore) return
        if (loadMore && !shouldOfferLoadMore(memberActivityFeedState)) return
        val session = freshMemberSessionForRequest() ?: return
        val client = apiClient ?: return
        val generation = memberCoordinator.generation
        val requestContext = MemberActivityRequestContext(
            archived = archived,
            cursor = if (loadMore) memberActivityFeedState.cursor else null,
            loadMore = loadMore,
        )
        val switchingArchive = requestContext.changedFrom(memberActivityRequestContext)
        memberActivityRequestContext = requestContext
        val op = memberActivityOps.begin()
        if (switchingArchive) {
            // Never relabel rows from one archive context as another while loading.
            memberActivity = emptyList()
            memberActivityRowsById.clear()
            memberActivityFeedState = ActivityFeedState()
            memberActivityNewIds = emptySet()
            memberActivityHasMore = false
            memberActivityLoaded = false
        }
        memberActivityArchived = archived
        memberActivityRetryLoadMore = loadMore
        memberActivityLoading = true
        memberActivityError = null
        memberActivityChallengeUrl = null
        val cursor = if (loadMore) memberActivityFeedState.cursor else null
        try {
            val res = withContext(Dispatchers.IO) { client.fetchActivity(session.jwt, archived, cursor) }
            if (!shouldPublishSectionResult(generation, memberCoordinator.generation, memberActivityOps.isCurrent(op))) return
            when (res) {
                is LiveResult.Ok -> {
                    if (memberQuarantined) return
                    val liveRows = res.value.rows
                    cacheLiveSubmissions(liveRows.map { it.submission })
                    if (!loadMore) {
                        memberActivityRowsById.clear()
                        memberActivityNewIds = emptySet()
                    }
                    liveRows.forEach { memberActivityRowsById[it.id] = it }
                    val page = ActivityFeedPage(
                        events = liveRows.map(::feedEventFrom),
                        nextCursor = res.value.nextCursor,
                        rawCount = res.value.rawCount,
                    )
                    val merged = mergeActivityPage(
                        if (loadMore) memberActivityFeedState else ActivityFeedState(),
                        page,
                    )
                    memberActivityFeedState = merged
                    memberActivity = merged.events.mapNotNull { memberActivityRowsById[it.id] }
                    memberActivityHasMore = shouldOfferLoadMore(merged)
                    memberActivityLoaded = true
                    updateMemberSeenMarkersForPage(session.userId, merged.events, page.events, loadMore, archived)
                }
                is LiveResult.Unauthorized -> {
                    handleMemberUnauthorized(generation, session)
                    return
                }
                is LiveResult.ChallengeRequired -> {
                    memberActivityChallengeUrl = res.verifyUrl
                    memberActivityError = res.message
                }
                is LiveResult.Offline -> memberActivityError = res.message
                is LiveResult.RateLimited -> memberActivityError = res.message
                is LiveResult.NotFound -> {
                    // Preserve the existing feed and cursor so Retry retries the same operation.
                    memberActivityError = res.message
                }
                is LiveResult.Unavailable -> memberActivityError = res.message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (shouldPublishSectionResult(generation, memberCoordinator.generation, memberActivityOps.isCurrent(op))) {
                memberActivityError = "Couldn't load activity. Try again."
            }
        } finally {
            if (shouldClearBusy(memberActivityOps.finish(op), memberCoordinator.isCurrent(generation))) {
                memberActivityLoading = false
            }
        }
    }

    /** Retry exactly the failed activity operation (same archive context and cursor intent). */
    suspend fun retryMemberActivity() {
        loadMemberActivity(memberActivityArchived, memberActivityRetryLoadMore)
    }

    private fun updateMemberSeenMarkersForPage(
        userId: Long,
        mergedEvents: List<com.litapp.account.FeedEvent>,
        pageEvents: List<com.litapp.account.FeedEvent>,
        loadMore: Boolean,
        archived: Boolean,
    ) {
        if (archived) {
            // Archive is historical reading, never a source of New badges or baseline changes.
            memberActivityNewIds = emptySet()
            return
        }
        var current: SeenMarkerSnapshot = seenMarkers?.takeIf { it.accountUserId == userId }
            ?: seenMarkerStore?.load(userId)
            ?: SeenMarkerSnapshot(accountUserId = userId, seenIds = emptySet(), hasBaseline = false)
        if (!current.hasBaseline) {
            if (pageEvents.isNotEmpty()) {
                current = initializeSeenBaseline(userId, pageEvents)
                seenMarkerStore?.save(current)
            }
        } else if (loadMore) {
            // Older page preload extends the baseline silently; it never creates "New" badges
            // and never marks already-visible new items seen.
            val added = sanitizeSeenIds(current.seenIds + pageEvents.map { it.id })
            if (added != current.seenIds) {
                current = current.copy(seenIds = added, hasBaseline = true)
                seenMarkerStore?.save(current)
            }
        }
        // Initial load and refresh compute badges against the prior baseline; deliberate open marks seen.
        seenMarkers = current
        memberActivityNewIds = com.litapp.account.memberActivityNewIdsForPage(
            archived = false,
            currentHasBaseline = current.hasBaseline,
            mergedEvents = mergedEvents,
            current = current,
        )
    }

    private fun clearMemberSeenMarkers() {
        seenMarkers = seenMarkers?.let(::resetForLogout)
        seenMarkerStore?.clear()
        memberActivityNewIds = emptySet()
    }

    suspend fun openMemberActivityRow(row: LiveActivityRow) {
        val markers = seenMarkers
        if (markers != null) {
            val updated = applyDeliberateOpen(markers, row.id)
            seenMarkers = updated
            seenMarkerStore?.save(updated)
            memberActivityNewIds = memberActivityNewIds - row.id
        }
        openStoryFromSubmission(row.submission)
    }

    suspend fun loadMemberLists(force: Boolean = false) {
        if (memberListsLoading && !force) return
        val session = freshMemberSessionForRequest() ?: return
        val client = apiClient ?: return
        val generation = memberCoordinator.generation
        if (!force && memberCoordinator.listsAreLoaded(generation)) return
        val op = memberListsOps.begin()
        memberListsLoading = true
        memberListsInterrupted = false
        memberListsRestricted = false
        memberListsError = null
        memberListsChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) { client.fetchUserLists(session.jwt, session.userId) }
            if (!shouldPublishSectionResult(generation, memberCoordinator.generation, memberListsOps.isCurrent(op))) return
            when (res) {
                is LiveResult.Ok -> {
                    if (memberQuarantined) {
                        memberListsRestricted = true
                        return
                    }
                    memberLists = res.value
                    memberCoordinator.markListsLoaded(generation)
                }
                is LiveResult.Unauthorized -> {
                    memberListsRestricted = true
                    handleMemberUnauthorized(generation, session)
                    return
                }
                is LiveResult.ChallengeRequired -> {
                    memberListsChallengeUrl = res.verifyUrl
                    memberListsError = res.message
                }
                is LiveResult.Offline -> memberListsError = res.message
                is LiveResult.RateLimited -> memberListsError = res.message
                is LiveResult.NotFound -> {
                    memberLists = emptyList()
                    memberListsError = res.message
                }
                is LiveResult.Unavailable -> memberListsError = res.message
            }
        } catch (cancelled: CancellationException) {
            if (memberListsOps.isCurrent(op) && memberCoordinator.isCurrent(generation)) {
                memberListsLoading = false
                memberListsInterrupted = true
            }
            throw cancelled
        } catch (_: Exception) {
            if (shouldPublishSectionResult(generation, memberCoordinator.generation, memberListsOps.isCurrent(op))) {
                memberListsError = "Couldn't load website lists. Try again."
            }
        } finally {
            if (shouldClearBusy(memberListsOps.finish(op), memberCoordinator.isCurrent(generation))) {
                memberListsLoading = false
            }
        }
    }

    suspend fun retryMemberLists() {
        loadMemberLists(force = true)
    }

    suspend fun openMemberList(list: LiveUserList, query: String = "", page: Int = 1) {
        // AC-01: bind the intent before any suspension. A later expiry, logout, account switch
        // or replacement must not restore old selection, draft, flags or results, and must not
        // cancel a newer account's request.
        val boundGeneration = memberCoordinator.generation
        val normalizedSlug = normalizeMemberListSlug(list.urlName)
        if (normalizedSlug.isEmpty() || list.id <= 0) return
        if (!classifyMemberList(list.toRawMemberList()).canOpenNativeList) return
        val safePage = page.coerceAtLeast(1)
        val requestContext = MemberListRequestContext(list.id, query, safePage)
        val previousContext = memberListRequestContext
        val changedContext = requestContext.changedFrom(previousContext)
        val queryChanged = changedContext && (previousContext == null || previousContext.listId != list.id || previousContext.query != query)
        val session = freshMemberSessionForRequest()
        if (!memberListIntentStillOwned(boundGeneration, memberCoordinator.generation)) return
        val client = apiClient
        if (session == null || client == null) {
            if (!memberListMayRenderRestrictedState(
                    boundGeneration = boundGeneration,
                    currentGeneration = memberCoordinator.generation,
                    sessionPresent = memberSession != null,
                    status = memberSessionStatus,
                )
            ) return
            memberListItemsOps.cancel()
            memberListRequestContext = requestContext
            if (changedContext) {
                memberListScrollIndex = 0
                memberListScrollOffset = 0
                memberListItems = emptyList()
                memberListUnsupportedCount = 0
                memberListInvalidCount = 0
                memberListLastPage = 1
                memberListPage = safePage
            }
            memberSelectedList = list
            memberListQuery = query
            memberListQueryDraft = nextMemberListQueryDraft(memberListQueryDraft, query, queryChanged)
            memberListRequestedPage = safePage
            memberListItemsLoading = false
            memberListItemsLoaded = false
            memberListItemsInterrupted = false
            memberListItemsRestricted = true
            memberListItemsError = null
            memberListItemsChallengeUrl = null
            return
        }
        val generation = boundGeneration
        val op = memberListItemsOps.begin()
        memberListRequestContext = requestContext
        if (changedContext) {
            memberListScrollIndex = 0
            memberListScrollOffset = 0
            memberListItems = emptyList()
            memberListUnsupportedCount = 0
            memberListInvalidCount = 0
            memberListLastPage = 1
            memberListPage = safePage
        }
        memberSelectedList = list
        memberListQuery = query
        memberListQueryDraft = nextMemberListQueryDraft(memberListQueryDraft, query, queryChanged)
        memberListRequestedPage = safePage
        memberListItemsLoading = true
        memberListItemsLoaded = false
        memberListItemsInterrupted = false
        memberListItemsRestricted = false
        memberListItemsError = null
        memberListItemsChallengeUrl = null
        try {
            val res = withContext(Dispatchers.IO) {
                client.fetchUserListItems(
                    session.jwt,
                    session.userId,
                    normalizedSlug,
                    query,
                    safePage,
                    expectedListId = list.id,
                )
            }
            if (!shouldPublishSectionResult(generation, memberCoordinator.generation, memberListItemsOps.isCurrent(op))) return
            when (res) {
                is LiveResult.Ok -> {
                    if (memberQuarantined) {
                        memberListItemsRestricted = true
                        memberListItemsError = null
                        memberListItemsChallengeUrl = null
                        return
                    }
                    cacheLiveSubmissions(res.value.items)
                    memberListItems = res.value.items
                    memberListUnsupportedCount = res.value.unsupportedEntryCount
                    memberListInvalidCount = res.value.invalidEntryCount
                    memberListPage = res.value.currentPage
                    memberListLastPage = res.value.lastPage
                    memberListItemsLoaded = true
                    val merged = mergeMemberListMetadata(list, res.value.list, memberListQuery)
                    memberSelectedList = merged
                    memberLists = memberLists.map { if (it.id == merged.id) merged else it }
                }
                is LiveResult.Unauthorized -> {
                    memberListItemsRestricted = true
                    handleMemberUnauthorized(generation, session)
                    return
                }
                is LiveResult.ChallengeRequired -> {
                    memberListItemsChallengeUrl = res.verifyUrl
                    memberListItemsError = res.message
                }
                is LiveResult.Offline -> memberListItemsError = res.message
                is LiveResult.RateLimited -> memberListItemsError = res.message
                is LiveResult.NotFound -> {
                    memberListItems = emptyList()
                    memberListUnsupportedCount = 0
                    memberListInvalidCount = 0
                    memberListPage = 1
                    memberListLastPage = 1
                    memberListItemsError = res.message
                }
                is LiveResult.Unavailable -> memberListItemsError = res.message
            }
        } catch (cancelled: CancellationException) {
            if (memberListItemsOps.isCurrent(op) && memberCoordinator.isCurrent(generation)) {
                memberListItemsLoading = false
                memberListItemsLoaded = false
                memberListItemsInterrupted = true
            }
            throw cancelled
        } catch (_: Exception) {
            if (shouldPublishSectionResult(generation, memberCoordinator.generation, memberListItemsOps.isCurrent(op))) {
                memberListItemsError = "Couldn't load these stories. Try again."
            }
        } finally {
            if (shouldClearBusy(memberListItemsOps.finish(op), memberCoordinator.isCurrent(generation))) {
                memberListItemsLoading = false
            }
        }
    }

    /** Retry the same list, query and page that failed without touching other sections. */
    suspend fun retryMemberListItems() {
        val list = memberSelectedList ?: return
        openMemberList(list, memberListQuery, memberListRequestedPage)
    }

    fun closeMemberList() {
        memberListItemsOps.cancel()
        memberListRequestContext = null
        memberSelectedList = null
        memberListItems = emptyList()
        memberListUnsupportedCount = 0
        memberListInvalidCount = 0
        memberListQuery = ""
        memberListQueryDraft = ""
        memberListRequestedPage = 1
        memberListItemsError = null
        memberListItemsLoaded = false
        memberListItemsInterrupted = false
        memberListItemsRestricted = false
        memberListItemsChallengeUrl = null
        memberListItemsLoading = false
        memberListSort = MemberListSort.DateAdded
        memberListScrollIndex = 0
        memberListScrollOffset = 0
    }

    private fun cacheLiveSubmissions(items: List<LiveSubmission>) {
        if (items.isEmpty()) return
        val updated = liveSubmissions.toMutableMap()
        items.forEach { updated[it.workId] = it }
        liveSubmissions = updated
    }

    fun selectAvailableTimeOption(option: AvailableTimeOption?) {
        availableTimeOption = option
        searchDraftAvailableTimeOption = option
        lastRemovedSearchConstraint = null
    }

    /** DS-02/IN-02: uses the same calibrated or fallback estimate as Library and Details. */
    fun availableTimeEstimateFor(work: Work): Int? {
        val status = readingStatusFor(work.id)
        if (status == ReadingStatus.Completed) return null
        val estimate = readingEstimateFor(work.id, work.wordCount) ?: return null
        return if (status == ReadingStatus.InProgress) estimate.remainingMinutes else estimate.totalMinutes
    }

    private fun ensureLitxdbController() {
        if (litxdbAgeHandoffController != null) return
        litxdbScopeKey = (litxdbTermsStore as? LitxdbTermsPreferences)?.currentScope() ?: "local"
        litxdbTermsRepository = LitXdbTermsRepository(litxdbTermsStore ?: litxdbMemoryStore, litxdbScopeKey)
        litxdbAgeHandoffController = LitxdbAgeHandoffController(
            initialMechanism = litxdbMechanism,
            networkPolicyApproved = litxdbNetworkPolicyApproved,
            providerEnabled = litxdbProviderEnabled,
            scopeKey = litxdbScopeKey,
        )
    }

    private fun refreshLitxdbAvailability() {
        ensureLitxdbController()
        val repository = litxdbTermsRepository ?: return
        val raw = runCatching { (litxdbTermsStore ?: litxdbMemoryStore).read(litxdbScopeKey) }.getOrNull()
        var status = LitXdbTermsPolicy.status(raw)
        if (!repository.isAllowed && status == LitXdbTermsStatus.CONFIRMED) {
            status = LitXdbTermsStatus.MISSING
        }
        litxdbTermsStatus = status
        litxdbAvailability = litxdbProviderAvailability(
            termsStatus = status,
            mode = litxdbAgeHandoffController?.lastMechanismMode ?: litxdbMechanism.mode,
            networkPolicyApproved = litxdbNetworkPolicyApproved,
            providerEnabled = litxdbProviderEnabled,
            languageSupported = litxdbSupportsLanguage(languageId),
        )
    }

    private fun captureLitxdbSelection(trigger: LitxdbSelectTrigger) {
        litxdbSelectIntent.capture(
            captureLitxdbSelectIntent(
                trigger = trigger,
                alreadyActive = searchEngine == SearchEngine.LitXdb,
                visibleQuery = searchDraftQuery,
                draftGeneration = litxdbSelectDraftGeneration,
                languageId = languageId,
                scopeKey = litxdbScopeKey,
            ),
        )
    }

    private fun litxdbSelectState(): LitxdbSelectState {
        val filters = SearchFilters()
        val candidate = SearchSpec(
            query = cleanedQueryTerms(searchDraftQuery),
            scope = searchSpec.scope,
            sort = SearchSort.Title,
            filters = filters,
            engine = SearchEngine.LitXdb,
            litxdb = LitXdbSearchOptions(),
        )
        return LitxdbSelectState(
            alreadyActive = searchEngine == SearchEngine.LitXdb,
            query = searchDraftQuery,
            draftGeneration = litxdbSelectDraftGeneration,
            languageId = languageId,
            scopeKey = litxdbScopeKey,
            consentConfirmed = litxdbTermsStatus == LitXdbTermsStatus.CONFIRMED,
            providerAvailable = litxdbEnabledForSearch,
            unavailableMessage = (litxdbAvailability as? LitxdbProviderAvailability.Disabled)?.message,
            litxdbFiltersVisible = false,
            validationError = validateLitxdbRequest(candidate, languageId),
        )
    }

    private fun submitLitxdbSelectionOnce(outcome: LitxdbSelectOutcome) {
        val options = if (outcome.sendLitxdbDraftOptions) {
            normalizedLitxdbOptions(litxdbDraftOptions)
        } else {
            LitXdbSearchOptions()
        }
        searchDraftQuery = outcome.query
        searchAdvancedQuery = outcome.query
        val filters = SearchFilters()
        searchDraftFilters = filters
        litxdbDraftOptions = options
        litxdbDraftError = null
        searchDraftError = null
        searchSpec = litxdbSelectionSearchSpec(searchSpec, outcome, filters, options)
        submitSearch()
        searchEngineNotice = null
    }

    private fun switchAndSearchLitxdbSelection(): Boolean {
        val outcome = litxdbSelectIntent.resolve(litxdbSelectState())
        // LX68: the switch applies LitXDB's retained snapshot over the visible fields, so the text
        // the user is looking at is captured here and written back after the switch.
        val visibleDraft = searchDraftQuery
        when (outcome.action) {
            LitxdbSelectAction.None -> return false
            LitxdbSelectAction.Blocked -> {
                searchEngineNotice = outcome.message
                return false
            }
            LitxdbSelectAction.SwitchOnly, LitxdbSelectAction.SearchOnce -> Unit
        }
        if (!switchSearchEngineState(SearchEngine.LitXdb)) {
            litxdbTermsMessage = "Couldn't switch to LitXDB. Try again."
            return false
        }
        when (outcome.action) {
            LitxdbSelectAction.SearchOnce -> submitLitxdbSelectionOnce(outcome)
            else -> {
                restoreLitxdbSelectDraft(outcome.visibleDraft ?: visibleDraft)
                if (outcome.focusInput) searchEntryFocusRequested = true
                if (outcome.message != null) {
                    litxdbDraftError = outcome.message
                    searchDraftError = outcome.message
                }
            }
        }
        return true
    }

    /** LX68: keeps the visible query after a provider switch restored LitXDB's retained snapshot. */
    private fun restoreLitxdbSelectDraft(draft: String) {
        searchDraftQuery = draft
        searchAdvancedQuery = draft
    }

    private fun restoreLitxdbState(rawPreference: String?) {
        litxdbWithdrawalFailed = false
        searchEnginePreference = decodeSearchEnginePreference(rawPreference)
        refreshLitxdbAvailability()
        val decision = resolveDefaultEngine(searchEnginePreference, litxdbEnabledForSearch)
        searchEngine = decision.engine
        if (litxdbEnabledForSearch) {
            litxdbAgeHandoffController?.restore(litxdbTermsStatus, litxdbSupportsLanguage(languageId))
        }
        litxdbSearchEngineSessions = SearchEngineSessions(
            active = decision.engine,
            perEngine = mapOf(decision.engine to SearchEngineSnapshot(engine = decision.engine)),
        )
        if (decision.engine == SearchEngine.LitXdb) {
            searchDraftFilters = SearchFilters(hideRead = searchDraftFilters.hideRead)
            searchAdvancedTagsText = ""
            searchAdvancedExcludedTagsText = ""
        }
        searchSpec = searchSpec.copy(
            engine = decision.engine,
            litxdb = if (decision.engine == SearchEngine.LitXdb) litxdbDraftOptions else LitXdbSearchOptions(),
            filters = if (decision.engine == SearchEngine.LitXdb) searchDraftFilters else searchSpec.filters,
        )
        searchEngineNotice = if (decision.fellBackToOfficial) decision.explanation else null
    }

    private fun decodeSearchEnginePreference(raw: String?): SearchEnginePreference {
        if (raw.isNullOrBlank()) return SearchEnginePreference()
        val parts = raw.split('|')
        if (parts.size != 2) return SearchEnginePreference()
        val option = runCatching { SearchEnginePreferenceOption.valueOf(parts[0]) }.getOrNull()
            ?: return SearchEnginePreference()
        val lastUsed = parts[1].takeIf { it.isNotEmpty() }
            ?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
        return SearchEnginePreference(option, lastUsed)
    }

    private fun encodeSearchEnginePreference(pref: SearchEnginePreference): String =
        "${pref.option.name}|${pref.lastUsed?.name.orEmpty()}"

    private fun persistSearchEnginePreference() {
        val payload = encodeSearchEnginePreference(searchEnginePreference)
        preferenceScope.launch {
            runCatching { repo.setSearchPref(SEARCH_ENGINE_PREF_KEY, payload) }
        }
    }

    fun clearSearchEngineNotice() {
        searchEngineNotice = null
    }

    fun requestLitxdbTermsPrompt() {
        litxdbSelectIntent.clear()
        litxdbTermsPromptVisible = true
        litxdbTermsMessage = null
    }

    fun dismissLitxdbTermsPrompt() {
        litxdbSelectIntent.clear()
        litxdbTermsPromptVisible = false
        litxdbTermsMessage = null
    }

    fun confirmLitxdbTerms(): Boolean {
        ensureLitxdbController()
        val confirmed = litxdbTermsRepository?.confirm() == true
        refreshLitxdbAvailability()
        if (!confirmed) {
            litxdbTermsMessage = LITXDB_SELECT_CONSENT_FAILED_MESSAGE
            return false
        }
        val outcome = litxdbSelectIntent.resolve(litxdbSelectState())
        // LX68: taken before the switch applies LitXDB's retained snapshot over the visible fields.
        val visibleDraft = searchDraftQuery
        if (outcome.action == LitxdbSelectAction.Blocked) {
            litxdbTermsMessage = outcome.message
            return false
        }
        if (outcome.action == LitxdbSelectAction.SwitchOnly || outcome.action == LitxdbSelectAction.SearchOnce) {
            val activated = litxdbAgeHandoffController?.activateFromExplicitSelection(
                litxdbTermsStatus,
                litxdbSupportsLanguage(languageId),
            )
            if (activated == null || !activated.active || activated.pending) {
                litxdbTermsMessage = activated?.message ?: LITXDB_SELECT_UNAVAILABLE_MESSAGE
                captureLitxdbSelection(LitxdbSelectTrigger.ExplicitSelection)
                return false
            }
            if (!switchSearchEngineState(SearchEngine.LitXdb)) {
                litxdbTermsMessage = "Couldn't switch to LitXDB. Try again."
                captureLitxdbSelection(LitxdbSelectTrigger.ExplicitSelection)
                return false
            }
            when (outcome.action) {
                LitxdbSelectAction.SearchOnce -> submitLitxdbSelectionOnce(outcome)
                // A first-time confirmation follows the same rules as every later switch.
                else -> {
                    restoreLitxdbSelectDraft(outcome.visibleDraft ?: visibleDraft)
                    if (outcome.focusInput) searchEntryFocusRequested = true
                    if (outcome.message != null) {
                        litxdbDraftError = outcome.message
                        searchDraftError = outcome.message
                    }
                }
            }
        }
        litxdbTermsPromptVisible = false
        litxdbTermsMessage = null
        litxdbWithdrawalFailed = false
        searchEngineNotice = null
        return true
    }

    fun withdrawLitxdbTerms(): Boolean {
        ensureLitxdbController()
        litxdbSelectIntent.clear()
        val outcome = litxdbTermsRepository?.withdrawOutcome() ?: LitXdbWithdrawalOutcome.UNSAVED
        litxdbAgeHandoffController?.withdraw()
        refreshLitxdbAvailability()
        disableLitxdbProviderState()
        litxdbWithdrawalFailed = outcome == LitXdbWithdrawalOutcome.UNSAVED
        if (outcome == LitXdbWithdrawalOutcome.CLEARED) searchEngineNotice = null
        litxdbTermsMessage = when (outcome) {
            LitXdbWithdrawalOutcome.CLEARED -> "18+ confirmation withdrawn."
            LitXdbWithdrawalOutcome.REPLACED ->
                "18+ confirmation withdrawn. A disabled record stays on this device because it couldn't be erased."
            LitXdbWithdrawalOutcome.UNSAVED -> "Couldn't clear your 18+ confirmation. Retry."
        }
        return outcome == LitXdbWithdrawalOutcome.CLEARED
    }

    private fun cancelSearchRequests(): Long {
        litxdbClient?.cancelActive()
        return searchRequests.cancel()
    }

    private fun invalidateLitxdbLookups() {
        litxdbClient?.cancelActive()
        litxdbLookupGeneration++
        litxdbLookupLoading = false
        litxdbCategories = emptyList()
        litxdbTagSuggestions = emptyList()
        litxdbAuthorSuggestions = emptyList()
        litxdbLookupMessage = null
    }

    private fun disableLitxdbProviderState() {
        val wasLitxdbActive = searchEngine == SearchEngine.LitXdb || searchSpec.engine == SearchEngine.LitXdb
        val handoff = litxdbAgeHandoffController
        if (handoff != null && handoff.isActive) handoff.deactivate()
        invalidateLitxdbLookups()
        val outcome = onEngineDisabled(litxdbSearchEngineSessions, searchGeneration)
        litxdbSearchEngineSessions = outcome.sessions
        litxdbDraftOptions = LitXdbSearchOptions()
        litxdbDraftError = null
        litxdbDescriptions = emptyMap()
        litxdbWorkIds = emptySet()
        if (wasLitxdbActive) {
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            applySearchEngineSnapshot(outcome.sessions.snapshot(SearchEngine.Literotica))
        } else {
            searchEngine = SearchEngine.Literotica
            searchSpec = searchSpec.copy(engine = SearchEngine.Literotica, litxdb = LitXdbSearchOptions())
        }
    }

    private fun handleLitxdbUserChanged(rotateScope: Boolean) {
        litxdbSelectIntent.clear()
        invalidateLitxdbLookups()
        litxdbAgeHandoffController?.onUserChanged()
        if (rotateScope) {
            val store = litxdbTermsStore as? LitxdbTermsPreferences
            if (store != null) {
                val previous = litxdbScopeKey
                litxdbScopeKey = store.rotateScope()
                store.clear(previous)
                litxdbTermsRepository = LitXdbTermsRepository(store, litxdbScopeKey)
                litxdbWithdrawalFailed = false
                litxdbTermsMessage = null
            }
        }
        refreshLitxdbAvailability()
        if (searchEngine == SearchEngine.LitXdb && !litxdbEnabledForSearch) {
            disableLitxdbProviderState()
            searchEngineNotice = (litxdbAvailability as? LitxdbProviderAvailability.Disabled)?.message
        }
    }

    fun setSearchEnginePreference(option: SearchEnginePreferenceOption): Boolean {
        if (option == SearchEnginePreferenceOption.LitxdbDefault && !litxdbEnabledForSearch) {
            val availability = litxdbAvailability
            searchEngineNotice = (availability as? LitxdbProviderAvailability.Disabled)?.message
                ?: "LitXDB is currently unavailable."
            if (shouldOpenLitxdbTermsPrompt((availability as? LitxdbProviderAvailability.Disabled)?.reason)) {
                litxdbTermsPromptVisible = true
            }
            return false
        }
        searchEnginePreference = searchEnginePreference.copy(option = option)
        persistSearchEnginePreference()
        val decision = resolveDefaultEngine(searchEnginePreference, litxdbEnabledForSearch)
        searchEngineNotice = decision.explanation
        return true
    }

    fun selectSearchEngine(target: SearchEngine): Boolean {
        if (target == searchEngine) {
            if (target == SearchEngine.LitXdb) {
                ensureLitxdbController()
                val controller = litxdbAgeHandoffController
                if (controller != null && controller.isActive && !controller.isPending) return true
                val outcome = controller?.activateFromExplicitSelection(
                    litxdbTermsStatus,
                    litxdbSupportsLanguage(languageId),
                )
                if (outcome == null || !outcome.active || outcome.pending) {
                    searchEngineNotice = outcome?.message ?: "LitXDB is currently unavailable."
                    return false
                }
            }
            return true
        }
        if (!canSelectEngine(target, litxdbEnabledForSearch)) {
            val availability = litxdbAvailability
            if (target == SearchEngine.LitXdb &&
                shouldOpenLitxdbTermsPrompt((availability as? LitxdbProviderAvailability.Disabled)?.reason)
            ) {
                captureLitxdbSelection(LitxdbSelectTrigger.ExplicitSelection)
            }
            searchEngineNotice = (availability as? LitxdbProviderAvailability.Disabled)?.message
                ?: "LitXDB is currently unavailable."
            if (target == SearchEngine.LitXdb &&
                shouldOpenLitxdbTermsPrompt((availability as? LitxdbProviderAvailability.Disabled)?.reason)
            ) {
                litxdbTermsPromptVisible = true
            }
            return false
        }
        if (target == SearchEngine.LitXdb) {
            captureLitxdbSelection(LitxdbSelectTrigger.ExplicitSelection)
            ensureLitxdbController()
            val outcome = litxdbAgeHandoffController?.activateFromExplicitSelection(
                litxdbTermsStatus,
                litxdbSupportsLanguage(languageId),
            )
            if (outcome == null || !outcome.active || outcome.pending) {
                litxdbSelectIntent.clear()
                searchEngineNotice = outcome?.message ?: "LitXDB is currently unavailable."
                return false
            }
            return switchAndSearchLitxdbSelection()
        }
        return switchSearchEngineState(target)
    }

    private fun switchSearchEngineState(target: SearchEngine): Boolean {
        val current = SearchEngineSnapshot(
            engine = searchEngine,
            draftQuery = searchDraftQuery,
            draftFilters = searchDraftFilters,
            draftLitxdbOptions = litxdbDraftOptions,
            draftAvailableTime = searchDraftAvailableTimeOption,
            committedSpec = if (searchHasSubmitted) searchSpec else null,
            results = searchPage.works,
            pagingOffset = searchPage.offset,
            pagingTotal = searchPage.total,
            hasPrev = searchPage.previous != null,
            hasNext = searchPage.next != null,
            scrollIndex = searchListPosition.index,
            scrollOffset = searchListPosition.offset,
            hasSubmitted = searchHasSubmitted,
            openInfoWorkId = storyDisclosure.openWorkId.takeIf {
                storyDisclosure.listKey.startsWith("Search")
            },
            hiddenCount = searchHiddenCount,
            pageSize = searchPage.next?.pageSize ?: searchPage.previous?.pageSize ?: LITXDB_PAGE_SIZE,
            unsupportedMediaOnPage = searchResultCounts.unsupportedMediaOnPage,
            excludedOnPage = searchResultCounts.excludedOnPage,
            readHiddenOnPage = searchResultCounts.readHiddenOnPage,
            descriptions = litxdbDescriptions,
            litxdbWorkIds = litxdbWorkIds,
        )
        val sessions = updateDraft(
            litxdbSearchEngineSessions,
            draftQuery = searchDraftQuery,
            draftFilters = searchDraftFilters,
            draftLitxdbOptions = litxdbDraftOptions,
            draftAvailableTime = searchDraftAvailableTimeOption,
        ).let { state ->
            state.copy(perEngine = state.perEngine + (searchEngine to current), active = searchEngine)
        }
        val switched = switchEngine(sessions, target, searchDraftQuery, litxdbEnabledForSearch)
        if (!switched.accepted) {
            litxdbSelectIntent.clear()
            searchEngineNotice = "LitXDB is currently unavailable."
            return false
        }
        litxdbSearchEngineSessions = switched.sessions
        applySearchEngineSnapshot(switched.sessions.snapshot(target))
        searchEngineNotice = if (switched.copiedTypedKeywordsOnly) {
            "Only your typed keywords were copied."
        } else null
        searchEnginePreference = recordLastUsed(searchEnginePreference, target, litxdbEnabledForSearch)
        persistSearchEnginePreference()
        return true
    }

    private fun applySearchEngineSnapshot(snapshot: SearchEngineSnapshot) {
        litxdbSelectIntent.clear()
        searchGeneration = cancelSearchRequests()
        requestedSearchCursor = null
        invalidateLitxdbLookups()
        searchEngine = snapshot.engine
        searchDraftQuery = snapshot.draftQuery
        searchAdvancedQuery = snapshot.draftQuery
        searchDraftFilters = if (snapshot.engine == SearchEngine.LitXdb) {
            SearchFilters(hideRead = snapshot.draftFilters.hideRead)
        } else {
            snapshot.draftFilters
        }
        searchAdvancedTagsText = searchDraftFilters.tags.sorted().joinToString(", ")
        searchAdvancedExcludedTagsText = searchDraftFilters.excludedTags.sorted().joinToString(", ")
        litxdbDraftOptions = snapshot.draftLitxdbOptions
        litxdbDraftError = null
        availableTimeOption = snapshot.draftAvailableTime
        searchDraftAvailableTimeOption = snapshot.draftAvailableTime
        searchHasSubmitted = snapshot.hasSubmitted
        val committed = snapshot.committedSpec
        searchSpec = if (snapshot.hasSubmitted && committed != null) {
            committed.copy(engine = snapshot.engine)
        } else {
            SearchSpec(
                query = snapshot.draftQuery,
                engine = snapshot.engine,
                litxdb = if (snapshot.engine == SearchEngine.LitXdb) snapshot.draftLitxdbOptions else LitXdbSearchOptions(),
                filters = searchDraftFilters,
            )
        }
        searchDraftSort = searchSpec.sort
        val pageSpec = searchSpec
        val pageSizeSafe = snapshot.pageSize.coerceAtLeast(1)
        searchPage = SearchPage(
            spec = pageSpec,
            works = snapshot.results,
            offset = snapshot.pagingOffset,
            total = snapshot.pagingTotal,
            previous = if (snapshot.hasPrev) {
                SearchCursor(pageSpec, (snapshot.pagingOffset - pageSizeSafe).coerceAtLeast(0), pageSizeSafe)
            } else null,
            next = if (snapshot.hasNext) {
                SearchCursor(pageSpec, snapshot.pagingOffset + pageSizeSafe, pageSizeSafe)
            } else null,
        )
        searchListPosition = SearchListPosition(snapshot.scrollIndex, snapshot.scrollOffset)
        searchResultCounts = SearchResultCounts(
            serverTotal = snapshot.pagingTotal,
            shownOnPage = snapshot.results.size,
            unsupportedMediaOnPage = snapshot.unsupportedMediaOnPage,
            excludedOnPage = snapshot.excludedOnPage,
            readHiddenOnPage = snapshot.readHiddenOnPage,
            hasPreviousPage = snapshot.hasPrev,
            hasNextPage = snapshot.hasNext,
        )
        searchHiddenCount = snapshot.hiddenCount
        litxdbDescriptions = snapshot.descriptions
        litxdbWorkIds = snapshot.litxdbWorkIds
        searchPending = false
        searchCancelled = false
        searchFailure = null
        searchChallengeUrl = null
        searchUnsupportedConstraint = null
        val key = StoryDisclosureState.listKey("Search", "results", query = searchSpec.toString())
        storyDisclosure = if (snapshot.openInfoWorkId != null) {
            StoryDisclosureState(key).toggle(snapshot.openInfoWorkId)
        } else {
            StoryDisclosureState(key)
        }
        if (snapshot.engine == SearchEngine.LitXdb) {
            refreshLitxdbAvailability()
        }
    }

    fun editLitxdbOptions(options: LitXdbSearchOptions) {
        litxdbDraftOptions = options
        litxdbDraftError = null
        searchDraftError = null
    }

    fun clearLitxdbLookupMessage() {
        litxdbLookupMessage = null
    }

    fun applyLitxdbOptions(queryOverride: String? = null) {
        if (searchEngine != SearchEngine.LitXdb) return
        litxdbSelectIntent.clear()
        val query = cleanedQueryTerms(queryOverride ?: searchAdvancedQuery)
        val candidate = SearchSpec(
            query = query,
            scope = searchSpec.scope,
            sort = SearchSort.Title,
            filters = SearchFilters(hideRead = searchDraftFilters.hideRead),
            engine = SearchEngine.LitXdb,
            litxdb = normalizedLitxdbOptions(litxdbDraftOptions),
        )
        val error = validateLitxdbRequest(candidate, languageId)
        if (error != null) {
            litxdbDraftError = error
            searchDraftError = error
            return
        }
        searchDraftError = null
        litxdbDraftError = null
        searchDraftQuery = query
        searchAdvancedQuery = query
        searchDraftFilters = candidate.filters
        litxdbDraftOptions = candidate.litxdb
        searchSpec = candidate
        availableTimeOption = searchDraftAvailableTimeOption
        searchHasSubmitted = true
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        requestSearch(resetPosition = true)
        tab = Route.Search
    }

    private fun runLitxdbLookup(
        kind: LitxdbLookupKind,
        block: (LitxdbSearchClient) -> LitxdbLookupOutcome,
    ) {
        if (!litxdbEnabledForSearch) {
            litxdbLookupMessage = (litxdbAvailability as? LitxdbProviderAvailability.Disabled)?.message
                ?: "LitXDB is currently unavailable."
            return
        }
        val generation = ++litxdbLookupGeneration
        litxdbLookupLoading = true
        litxdbLookupMessage = null
        launchUiLoad {
            val client = litxdbClient ?: LitxdbSearchClient(LitxdbOkHttpTransport()).also { litxdbClient = it }
            val outcome = try {
                withContext(Dispatchers.IO) { block(client) }
            } catch (cancelled: CancellationException) {
                // A shared cancelActive() (search submission, switch, user cancel) is not a lookup failure.
                if (generation == litxdbLookupGeneration) litxdbLookupLoading = false
                throw cancelled
            }
            if (generation != litxdbLookupGeneration) return@launchUiLoad
            litxdbLookupLoading = false
            when (outcome) {
                is LitxdbLookupOutcome.Success -> when (kind) {
                    LitxdbLookupKind.Categories -> litxdbCategories = outcome.suggestions
                    LitxdbLookupKind.Tags -> litxdbTagSuggestions = outcome.suggestions
                    LitxdbLookupKind.Authors -> litxdbAuthorSuggestions = outcome.suggestions
                }
                is LitxdbLookupOutcome.RateLimited -> litxdbLookupMessage = outcome.message
                is LitxdbLookupOutcome.Challenge -> litxdbLookupMessage = outcome.message
                is LitxdbLookupOutcome.Unavailable -> litxdbLookupMessage = outcome.message
                is LitxdbLookupOutcome.Schema -> litxdbLookupMessage = "LitXDB suggestions aren't available right now."
                is LitxdbLookupOutcome.Rejected -> litxdbLookupMessage = outcome.message
            }
        }
    }

    fun loadLitxdbCategories() = runLitxdbLookup(LitxdbLookupKind.Categories) { it.lookupCategories() }

    fun lookupLitxdbTags(prefix: String) =
        runLitxdbLookup(LitxdbLookupKind.Tags) { it.lookupTags(prefix) }

    fun lookupLitxdbAuthors(prefix: String) =
        runLitxdbLookup(LitxdbLookupKind.Authors) { it.lookupAuthors(prefix) }

    private enum class LitxdbLookupKind { Categories, Tags, Authors }

    fun searchQuery(query: String) {
        litxdbSelectIntent.clear()
        litxdbSelectDraftGeneration += 1
        searchDraftQuery = query
    }

    fun openSearch(fromBrowse: Boolean, explicitQuery: Boolean = false) {
        litxdbSelectIntent.clear()
        searchOrigin = if (fromBrowse) tab else null
        searchDetailsReturn = null
        searchEntryFocusRequested = fromBrowse
        searchExplicitIncomingQuery = explicitQuery
        searchAutoPresetPending = true
        lastRemovedSearchConstraint = null
        tab = Route.Search
    }

    fun consumeSearchEntryFocus() {
        searchEntryFocusRequested = false
    }

    fun clearSearchPresetMessage() {
        searchPresetMessage = null
    }

    fun submitSearch() {
        litxdbSelectIntent.clear()
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        val query = cleanedQueryTerms(searchDraftQuery)
        searchDraftQuery = query
        searchAdvancedQuery = query
        searchSpec = searchSpec.copy(query = query)
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
    }

    fun clearSearchQuery() {
        litxdbSelectIntent.clear()
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        searchDraftQuery = ""
        searchAdvancedQuery = ""
        searchSpec = searchSpec.copy(query = "")
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
    }

    fun removeSearchFilterChip(next: SearchFilters) {
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        searchDraftError = null
        searchDraftFilters = next
        searchAdvancedTagsText = next.tags.sorted().joinToString(", ")
        searchAdvancedExcludedTagsText = next.excludedTags.sorted().joinToString(", ")
        searchSpec = searchSpec.copy(filters = next)
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
    }

    suspend fun saveCurrentSearch(name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty() || clean.length > 80) {
            searchPresetMessage = "Enter a name (1 to 80 characters)."
            return false
        }
        if (savedSearches.any { it.name.equals(clean, ignoreCase = true) }) {
            searchPresetMessage = "A saved search with that name already exists."
            return false
        }
        val fromFilters = tab == Route.AdvancedFilters
        val query = cleanedQueryTerms(
            if (fromFilters) searchAdvancedQuery else searchDraftQuery,
        )
        val engine = searchEngine
        val filters = if (engine == SearchEngine.LitXdb) {
            SearchFilters(hideRead = if (fromFilters) searchDraftFilters.hideRead else searchSpec.filters.hideRead)
        } else if (fromFilters) searchDraftFilters else searchSpec.filters
        val sort = if (engine == SearchEngine.LitXdb) SearchSort.Title else if (fromFilters) searchDraftSort else searchSpec.sort
        if (engine == SearchEngine.LitXdb) {
            val litOptions = normalizedLitxdbOptions(
                if (fromFilters) litxdbDraftOptions else searchSpec.litxdb,
            )
            val candidate = SearchSpec(
                query = query,
                scope = searchSpec.scope,
                sort = SearchSort.Title,
                filters = filters,
                engine = SearchEngine.LitXdb,
                litxdb = litOptions,
            )
            validateLitxdbSpec(candidate)?.let { error ->
                searchPresetMessage = error
                return false
            }
            return saveSearchSpec(name, clean, candidate)
        }
        validateSearchExclusions(filters)?.let { error ->
            searchPresetMessage = error
            return false
        }
        val spec = SearchSpec(
            query = query,
            scope = searchSpec.scope,
            sort = sort,
            filters = filters,
            engine = SearchEngine.Literotica,
            litxdb = LitXdbSearchOptions(),
        )
        return saveSearchSpec(name, clean, spec)
    }

    private suspend fun saveSearchSpec(name: String, clean: String, spec: SearchSpec): Boolean {
        val query = spec.query
        val payload = when (val encoded = SearchPresetCodec.encodeOrError(query, spec, languageId)) {
            is SearchPresetEncodeResult.Encoded -> encoded.payload
            is SearchPresetEncodeResult.Rejected -> {
                searchPresetMessage = encoded.message
                return false
            }
        }
        val saved = withContext(Dispatchers.IO) {
            runCatching { repo.saveSearch(clean, payload) }.getOrNull()
        }
        if (saved == null || SearchPresetCodec.decode(saved.payload) == null) {
            searchPresetMessage = "Couldn't save search."
            return false
        }
        savedSearches = withContext(Dispatchers.IO) {
            runCatching { repo.listSavedSearches() }.getOrDefault(savedSearches)
        }
        searchPresetMessage = "Saved \"${saved.name}\"."
        return true
    }

    suspend fun renameSavedSearch(id: Long, newName: String): Boolean {
        val clean = newName.trim()
        if (clean.isEmpty() || clean.length > 80) {
            searchPresetMessage = "Enter a name (1 to 80 characters)."
            return false
        }
        if (savedSearches.any { it.id != id && it.name.equals(clean, ignoreCase = true) }) {
            searchPresetMessage = "A saved search with that name already exists."
            return false
        }
        val renamed = withContext(Dispatchers.IO) {
            runCatching { repo.renameSavedSearch(id, clean) }.getOrNull()
        }
        if (renamed == null) {
            searchPresetMessage = "Couldn't rename saved search."
            return false
        }
        savedSearches = withContext(Dispatchers.IO) {
            runCatching { repo.listSavedSearches() }.getOrDefault(savedSearches)
        }
        searchPresetMessage = "Renamed to \"${renamed.name}\"."
        return true
    }

    suspend fun deleteSavedSearch(id: Long) {
        withContext(Dispatchers.IO) { runCatching { repo.deleteSavedSearch(id) } }
        savedSearches = withContext(Dispatchers.IO) {
            runCatching { repo.listSavedSearches() }.getOrDefault(emptyList())
        }
        if (pinnedSavedSearchId == id) {
            pinnedSavedSearchId = null
            withContext(Dispatchers.IO) { runCatching { repo.clearSearchPref(PINNED_SEARCH_PREF_KEY) } }
        }
        searchPresetMessage = "Deleted saved search."
    }

    suspend fun pinSavedSearch(id: Long?) {
        if (id == null) {
            pinnedSavedSearchId = null
            withContext(Dispatchers.IO) { runCatching { repo.clearSearchPref(PINNED_SEARCH_PREF_KEY) } }
            searchPresetMessage = "Default preset cleared."
            return
        }
        if (savedSearches.none { it.id == id }) return
        val saved = withContext(Dispatchers.IO) {
            runCatching { repo.setSearchPref(PINNED_SEARCH_PREF_KEY, id.toString()) }.isSuccess
        }
        if (!saved) {
            searchPresetMessage = "Couldn't update default preset."
            return
        }
        pinnedSavedSearchId = id
        searchPresetMessage = "Pinned as default preset."
    }

    suspend fun applySavedSearch(id: Long): Boolean {
        litxdbSelectIntent.clear()
        val saved = savedSearches.firstOrNull { it.id == id } ?: return false
        val payload = SearchPresetCodec.decode(saved.payload)
        if (payload == null) {
            searchPresetMessage = "This saved search could not be read."
            return false
        }
        if (payload.languageId != languageId) {
            chooseLanguage(LitLanguage.fromId(payload.languageId))
        }
        val query = cleanedQueryTerms(payload.query)
        val spec = payload.spec.copy(query = query)
        if (spec.engine == SearchEngine.LitXdb) {
            if (!litxdbEnabledForSearch) {
                searchPresetMessage = (litxdbAvailability as? LitxdbProviderAvailability.Disabled)?.message
                    ?: "LitXDB is currently unavailable."
                return false
            }
            ensureLitxdbController()
            val controller = litxdbAgeHandoffController
            if (controller == null) {
                searchPresetMessage = "LitXDB is currently unavailable."
                return false
            }
            // Opening a preset restores a draft only. It performs no handoff or search;
            // the first deliberate search activates the restored preference.
            controller.restore(litxdbTermsStatus, litxdbSupportsLanguage(languageId))
            if (searchEngine != SearchEngine.LitXdb) {
                if (!switchSearchEngineState(SearchEngine.LitXdb)) {
                    searchPresetMessage = searchEngineNotice ?: "LitXDB is currently unavailable."
                    return false
                }
            }
        } else if (searchEngine != SearchEngine.Literotica) {
            if (!selectSearchEngine(SearchEngine.Literotica)) return false
        }
        searchDraftQuery = query
        searchAdvancedQuery = query
        searchDraftFilters = if (spec.engine == SearchEngine.LitXdb) SearchFilters(hideRead = spec.filters.hideRead) else spec.filters
        searchAdvancedTagsText = searchDraftFilters.tags.sorted().joinToString(", ")
        searchAdvancedExcludedTagsText = searchDraftFilters.excludedTags.sorted().joinToString(", ")
        searchDraftError = null
        searchDraftSort = spec.sort
        litxdbDraftOptions = if (spec.engine == SearchEngine.LitXdb) spec.litxdb else LitXdbSearchOptions()
        litxdbDraftError = null
        searchSpec = spec.copy(
            filters = searchDraftFilters,
            litxdb = if (spec.engine == SearchEngine.LitXdb) spec.litxdb else LitXdbSearchOptions(),
        )
        availableTimeOption = null
        searchDraftAvailableTimeOption = null
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        searchPresetMessage = "Applied \"${saved.name}\"."
        if (spec.engine == SearchEngine.LitXdb) {
            // Preset load never submits or transmits an age handoff by itself.
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            searchEngineNotice = null
            searchHasSubmitted = false
            searchPage = SearchPage(searchSpec, emptyList(), 0, 0, null, null)
            searchResultCounts = SearchResultCounts(serverTotal = 0, shownOnPage = 0)
            searchHiddenCount = 0
            litxdbDescriptions = emptyMap()
            litxdbWorkIds = emptySet()
            searchListPosition = SearchListPosition()
            searchPending = false
            searchFailure = null
            searchChallengeUrl = null
            searchUnsupportedConstraint = null
        } else {
            searchHasSubmitted = true
            requestSearch(resetPosition = true)
        }
        tab = Route.Search
        return true
    }

    suspend fun applyPendingDefaultPreset() {
        val pending = searchAutoPresetPending
        searchAutoPresetPending = false
        if (!shouldAutoApplyDefaultPreset(
                pending = pending,
                pinnedId = pinnedSavedSearchId,
                draftQuery = searchDraftQuery,
                explicitQuery = searchExplicitIncomingQuery,
            )
        ) return
        val id = pinnedSavedSearchId ?: return
        applySavedSearch(id)
    }

    fun openSearchFilters() {
        openSearchFilters(null)
    }

    fun openSearchFilters(origin: Route?) {
        searchAdvancedQuery = searchDraftQuery
        searchDraftFilters = searchSpec.filters
        searchDraftAvailableTimeOption = availableTimeOption
        searchAdvancedTagsText = searchDraftFilters.tags.sorted().joinToString(", ")
        searchAdvancedExcludedTagsText = searchDraftFilters.excludedTags.sorted().joinToString(", ")
        searchDraftSort = searchSpec.sort
        litxdbDraftOptions = if (searchEngine == SearchEngine.LitXdb) searchSpec.litxdb else LitXdbSearchOptions()
        litxdbDraftError = null
        searchDraftError = null
        val returnTo = origin ?: tab
        tab = Route.AdvancedFilters
        filtersFrom = returnTo
    }

    fun editSearchFilters(filters: SearchFilters) {
        searchDraftFilters = filters
        searchDraftError = null
    }

    /** NX-01: duration staged with the filter draft, applied or discarded with the rest. */
    fun editSearchDraftAvailableTime(option: AvailableTimeOption?) {
        searchDraftAvailableTimeOption = option
        searchDraftError = null
    }

    fun editSearchAdvancedQuery(query: String) {
        litxdbSelectIntent.clear()
        litxdbSelectDraftGeneration += 1
        searchAdvancedQuery = query
        searchDraftError = null
    }

    fun editSearchTags(input: String) {
        searchAdvancedTagsText = input
        searchDraftFilters = searchDraftFilters.copy(tags = normalizeSearchTags(input))
        searchDraftError = null
    }

    fun editSearchExcludedTags(input: String) {
        searchAdvancedExcludedTagsText = input
        searchDraftFilters = searchDraftFilters.copy(excludedTags = normalizeSearchTerms(input))
        searchDraftError = null
    }

    fun applySearchFilters() {
        if (searchEngine == SearchEngine.LitXdb) {
            applyLitxdbOptions()
            return
        }
        val error = validateSearchExclusions(searchDraftFilters)
        if (error != null) {
            searchDraftError = error
            return
        }
        searchDraftError = null
        val query = cleanedQueryTerms(searchAdvancedQuery)
        searchDraftQuery = query
        searchAdvancedQuery = query
        searchSpec = searchSpec.copy(
            query = query,
            filters = searchDraftFilters,
            sort = searchDraftSort,
            engine = SearchEngine.Literotica,
            litxdb = LitXdbSearchOptions(),
        )
        availableTimeOption = searchDraftAvailableTimeOption
        searchHasSubmitted = true
        searchAutoPresetPending = false
        lastRemovedSearchConstraint = null
        requestSearch(resetPosition = true)
        tab = Route.Search
    }

    fun resetSearchFilters() {
        searchDraftFilters = SearchFilters()
        searchDraftAvailableTimeOption = null
        searchAdvancedTagsText = ""
        searchAdvancedExcludedTagsText = ""
        searchDraftSort = SearchSort.Title
        searchDraftError = null
        if (searchEngine == SearchEngine.LitXdb) {
            litxdbDraftOptions = LitXdbSearchOptions()
            litxdbDraftError = null
        }
    }

    fun clearSearchFilters() {
        searchAdvancedQuery = searchDraftQuery
        resetSearchFilters()
        applySearchFilters()
    }

    private fun currentSearchDraftState(): SearchDraftState {
        val query = cleanedQueryTerms(searchSpec.query)
        return SearchDraftState(
            query = query,
            spec = searchSpec.copy(query = query),
            availableTimeOption = availableTimeOption,
        )
    }

    private fun applySearchDraftState(draft: SearchDraftState, keepUndo: Boolean) {
        if (!keepUndo) lastRemovedSearchConstraint = null
        val query = cleanedQueryTerms(draft.query)
        searchAutoPresetPending = false
        searchDraftQuery = query
        searchAdvancedQuery = query
        searchDraftFilters = draft.spec.filters
        searchAdvancedTagsText = draft.spec.filters.tags.sorted().joinToString(", ")
        searchAdvancedExcludedTagsText = draft.spec.filters.excludedTags.sorted().joinToString(", ")
        searchDraftSort = draft.spec.sort
        searchDraftAvailableTimeOption = draft.availableTimeOption
        availableTimeOption = draft.availableTimeOption
        searchDraftError = null
        searchSpec = draft.spec.copy(query = query)
        searchHasSubmitted = true
        requestSearch(resetPosition = true)
        if (tab == Route.AdvancedFilters) tab = Route.Search
    }

    fun applySearchRecoveryDraft(draft: SearchDraftState) {
        applySearchDraftState(draft, keepUndo = false)
    }

    suspend fun removeSearchConstraint(kind: SearchConstraintKind) {
        val current = currentSearchDraftState()
        val active = activeSearchConstraints(current).firstOrNull { it.first == kind } ?: return
        val next = removeConstraint(current, kind)
        if (next == current) return
        lastRemovedSearchConstraint = RemovedSearchConstraint(kind, active.second, current)
        applySearchDraftState(next, keepUndo = true)
    }

    suspend fun undoSearchConstraintRemoval() {
        val previous = lastRemovedSearchConstraint ?: return
        lastRemovedSearchConstraint = null
        applySearchDraftState(previous.previous, keepUndo = true)
    }

    fun clearAllSearchConstraints() {
        lastRemovedSearchConstraint = null
        availableTimeOption = null
        searchDraftAvailableTimeOption = null
        litxdbDraftOptions = LitXdbSearchOptions()
        litxdbDraftError = null
        applySearchDraftState(
            SearchDraftState(
                query = "",
                spec = SearchSpec(
                    engine = searchEngine,
                    litxdb = LitXdbSearchOptions(),
                ),
            ),
            keepUndo = true,
        )
    }

    fun searchPage(cursor: SearchCursor) {
        requestSearch(cursor, resetPosition = true)
    }

    private fun persistAppliedSearchFilters(filters: SearchFilters) {
        if (filters == persistedAppliedFilters) return
        val payload = when (val encoded = SearchPresetCodec.encodeOrError("", SearchSpec(filters = filters), languageId)) {
            is SearchPresetEncodeResult.Encoded -> encoded.payload
            is SearchPresetEncodeResult.Rejected -> return
        }
        val generation = ++appliedFilterWriteGeneration
        preferenceScope.launch {
            appliedFilterWriteMutex.withLock {
                if (generation != appliedFilterWriteGeneration) return@launch
                val written = runCatching {
                    repo.setSearchPref(APPLIED_SEARCH_FILTERS_PREF_KEY, payload)
                }.isSuccess
                if (written) {
                    persistedAppliedFilters = filters
                }
            }
        }
    }

    private fun requestSearch(cursor: SearchCursor? = null, resetPosition: Boolean = false) {
        val spec = searchSpec.copy(query = cleanedQueryTerms(searchSpec.query))
        if (spec != searchSpec) searchSpec = spec
        persistAppliedSearchFilters(spec.filters)
        val client = apiClient
        val capabilities = SearchSourceCapabilities(
            setOf(SearchConstraint.Words, SearchConstraint.Tags, SearchConstraint.Categories),
        )
        val unsupported = spec.unsupportedConstraint(capabilities)
        if (unsupported != null) {
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            searchHasSubmitted = true
            searchPending = false
            searchCancelled = false
            searchFailure = null
            searchChallengeUrl = null
            searchUnsupportedConstraint = unsupported
            return
        }
        if (cursor != null && cursor.spec != spec) {
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            searchPending = false
            searchCancelled = false
            searchFailure = "Search changed. Apply the current filters before paging."
            searchChallengeUrl = null
            searchUnsupportedConstraint = null
            return
        }
        if (resetPosition) {
            searchListPosition = SearchListPosition()
            if (spec != searchPage.spec) {
                searchPage = SearchPage(spec, emptyList(), 0, 0, null, null)
                searchResultCounts = SearchResultCounts(serverTotal = 0, shownOnPage = 0)
                searchHiddenCount = 0
                litxdbDescriptions = emptyMap()
                litxdbWorkIds = emptySet()
            }
        }
        if (spec.engine == SearchEngine.LitXdb) {
            requestLitxdbSearch(spec, cursor, resetPosition)
            return
        }

        requestedSearchCursor = cursor
        searchPending = true
        searchCancelled = false
        searchFailure = null
        searchChallengeUrl = null
        searchUnsupportedConstraint = null
        val liveCats = liveCategories
        val officialProvider = client?.let { activeClient ->
            LiteroticaStorySearchProvider(
                searchStories = { query, tags, categoryIds, author, sort, popular, winner, editorsChoice, page, langId ->
                    activeClient.searchStories(
                        query = query,
                        tags = tags,
                        categoryIds = categoryIds,
                        author = author,
                        sort = sort,
                        popular = popular,
                        winner = winner,
                        editorsChoice = editorsChoice,
                        page = page,
                        languageId = langId,
                    )
                },
                mapCategoryIds = { labels -> literoticaCategoryIds(labels, liveCats) },
            )
        }
        litxdbClient?.cancelActive()
        val request = searchRequests.submit(
            spec = spec,
            search = {
                if (officialProvider == null) {
                    SearchOutcome.Results(SearchPage(spec, emptyList(), 0, 0, null, null))
                } else {
                    val pageNum = cursor?.let {
                        (it.offset.coerceAtLeast(0) / it.pageSize.coerceAtLeast(1)) + 1
                    } ?: 1
                    officialProvider.search(
                        StorySearchProviderRequest(
                            spec = spec,
                            page = pageNum,
                            languageId = languageId,
                            generation = 0L,
                        ),
                    )
                }
            },
            onResult = { result ->
                val providerResult: LiveResult<com.litapp.core.LivePagedSubmissions>? = when (result) {
                    is StorySearchProviderOutcome.Results -> {
                        val page = result.page
                        LiveResult.Ok(
                            com.litapp.core.LivePagedSubmissions(
                                items = page.liveItems,
                                page = page.pageNumber.coerceAtLeast(1),
                                totalPages = page.totalPages.coerceAtLeast(1),
                                total = page.total,
                                unsupportedMediaCount = page.unsupportedMediaCount,
                                pageSize = page.pageSize.coerceAtLeast(1),
                            ),
                        )
                    }
                    is StorySearchProviderOutcome.Challenge -> LiveResult.ChallengeRequired(
                        result.verifyUrl.orEmpty(),
                        result.message,
                    )
                    is StorySearchProviderOutcome.Failure -> LiveResult.Unavailable(result.message)
                    is StorySearchProviderOutcome.Unsupported -> {
                        searchUnsupportedConstraint = result.constraint
                        null
                    }
                    else -> null
                }
                val effective = providerResult ?: result
                if (effective is SearchOutcome) {
                    when (effective) {
                        is SearchOutcome.Results -> {
                            searchHiddenCount = 0
                            searchResultCounts = SearchResultCounts(
                                serverTotal = effective.page.total,
                                shownOnPage = effective.page.works.size,
                                hasPreviousPage = effective.page.previous != null,
                                hasNextPage = effective.page.next != null,
                            )
                            searchPage = effective.page
                        }
                        is SearchOutcome.Unsupported -> searchUnsupportedConstraint = effective.constraint
                    }
                } else if (effective is LiveResult<*>) {
                    @Suppress("UNCHECKED_CAST")
                    when (val live = effective as LiveResult<com.litapp.core.LivePagedSubmissions>) {
                        is LiveResult.Ok -> {
                            cacheLiveSubmissions(live.value.items)
                            val filters = spec.filters
                            val excludedCount = live.value.items.count { isExcludedSubmission(it, filters) }
                            val readHiddenCount = live.value.items.count { sub ->
                                !isExcludedSubmission(sub, filters) &&
                                    filters.hideRead &&
                                    readingStatusFor(sub.workId) == ReadingStatus.Completed
                            }
                            val filteredItems = live.value.items.filterNot { sub ->
                                isExcludedSubmission(sub, filters) ||
                                    (filters.hideRead && readingStatusFor(sub.workId) == ReadingStatus.Completed)
                            }
                            searchHiddenCount = live.value.items.size - filteredItems.size
                            searchResultCounts = SearchResultCounts(
                                serverTotal = live.value.total,
                                shownOnPage = filteredItems.size,
                                unsupportedMediaOnPage = live.value.unsupportedMediaCount,
                                excludedOnPage = excludedCount,
                                readHiddenOnPage = readHiddenCount,
                                hasPreviousPage = live.value.page > 1,
                                hasNextPage = live.value.page < live.value.totalPages,
                            )
                            val worksList = filteredItems.map { it.toWork() }
                            val pageSize = live.value.pageSize.coerceAtLeast(1)
                            val offset = (live.value.page - 1) * pageSize
                            searchPage = com.litapp.data.SearchPage(
                                spec = spec,
                                works = worksList,
                                offset = offset,
                                total = live.value.total,
                                previous = if (live.value.page > 1) SearchCursor(spec, ((live.value.page - 2) * pageSize).coerceAtLeast(0), pageSize) else null,
                                next = if (live.value.page < live.value.totalPages) SearchCursor(spec, live.value.page * pageSize, pageSize) else null,
                            )
                        }
                        is LiveResult.ChallengeRequired -> {
                            searchChallengeUrl = live.verifyUrl
                            searchFailure = live.message
                        }
                        is LiveResult.Offline -> searchFailure = live.message
                        is LiveResult.Unauthorized -> searchFailure = live.message
                        is LiveResult.RateLimited -> searchFailure = live.message
                        is LiveResult.NotFound -> searchFailure = live.message
                        is LiveResult.Unavailable -> searchFailure = live.message
                    }
                }
                searchPending = false
            },
            onFailure = { error ->
                searchFailure = error.message ?: error::class.java.simpleName
                searchPending = false
            },
        )
        searchGeneration = request.generation
    }

    private sealed interface LitxdbRequestOutcome {
        data class Results(
            val page: SearchPage,
            val descriptions: Map<String, String>,
            val hiddenCount: Int,
            val rejectedCount: Int,
            val duplicateCount: Int,
        ) : LitxdbRequestOutcome

        data class Failure(val message: String, val retryable: Boolean) : LitxdbRequestOutcome
        data class Challenge(val message: String) : LitxdbRequestOutcome
    }

    private fun requestLitxdbSearch(spec: SearchSpec, cursor: SearchCursor?, resetPosition: Boolean) {
        val availability = litxdbAvailability
        if (availability !is LitxdbProviderAvailability.Available) {
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            searchHasSubmitted = true
            searchPending = false
            searchCancelled = false
            searchFailure = (availability as? LitxdbProviderAvailability.Disabled)?.message
                ?: "LitXDB is currently unavailable."
            searchChallengeUrl = null
            searchUnsupportedConstraint = null
            return
        }
        validateLitxdbRequest(spec, languageId)?.let { message ->
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            searchHasSubmitted = true
            searchPending = false
            searchCancelled = false
            searchFailure = message
            searchChallengeUrl = null
            searchUnsupportedConstraint = null
            return
        }
        ensureLitxdbController()
        val controller = litxdbAgeHandoffController
        val decision = controller?.prepareFirstDeliberateAction(
            litxdbTermsStatus,
            litxdbSupportsLanguage(languageId),
        )
        if (controller == null || decision == null || !decision.canProceed) {
            searchGeneration = cancelSearchRequests()
            requestedSearchCursor = null
            searchHasSubmitted = true
            searchPending = false
            searchCancelled = false
            searchFailure = decision?.outcome?.message ?: "LitXDB is currently unavailable."
            searchChallengeUrl = null
            searchUnsupportedConstraint = null
            return
        }
        requestedSearchCursor = cursor
        if (resetPosition) searchListPosition = SearchListPosition()
        searchPending = true
        searchCancelled = false
        searchFailure = null
        searchChallengeUrl = null
        searchUnsupportedConstraint = null
        val pageSize = cursor?.pageSize?.coerceIn(1, LITXDB_PAGE_SIZE) ?: LITXDB_PAGE_SIZE
        val pageIndex = cursor?.let { (it.offset.coerceAtLeast(0) / pageSize) } ?: 0
        litxdbClient?.cancelActive()
        val request = searchRequests.submit(
            spec = spec,
            search = {
                val client = litxdbClient ?: LitxdbSearchClient(LitxdbOkHttpTransport()).also {
                    litxdbClient = it
                }
                when (val outcome = client.search(spec.query, spec.litxdb, pageIndex, pageSize)) {
                    is LitxdbClientOutcome.Success -> {
                        val resolved = resolveLitxdbPage(outcome.parsed.page.items)
                        val page = outcome.parsed.page
                        val offset = page.page * pageSize
                        val searchPage = SearchPage(
                            spec = spec,
                            works = resolved.works,
                            offset = offset,
                            total = page.total,
                            previous = if (page.hasPrevious) {
                                SearchCursor(spec, (offset - pageSize).coerceAtLeast(0), pageSize)
                            } else null,
                            next = if (page.hasNext) SearchCursor(spec, offset + pageSize, pageSize) else null,
                        )
                        LitxdbRequestOutcome.Results(
                            page = searchPage,
                            descriptions = resolved.resolved.associate { it.work.id to it.description },
                            hiddenCount = resolved.rejectedCount + resolved.duplicateCount + outcome.parsed.rejectedCount,
                            rejectedCount = resolved.rejectedCount + outcome.parsed.rejectedCount,
                            duplicateCount = resolved.duplicateCount,
                        )
                    }
                    is LitxdbClientOutcome.RateLimited -> LitxdbRequestOutcome.Failure(outcome.message, retryable = true)
                    is LitxdbClientOutcome.Challenge -> LitxdbRequestOutcome.Challenge(outcome.message)
                    is LitxdbClientOutcome.Unavailable -> LitxdbRequestOutcome.Failure(outcome.message, outcome.retryable)
                    is LitxdbClientOutcome.Schema -> LitxdbRequestOutcome.Failure(
                        "LitXDB returned an unexpected response.",
                        retryable = true,
                    )
                    is LitxdbClientOutcome.Rejected -> LitxdbRequestOutcome.Failure(outcome.message, retryable = false)
                }
            },
            onResult = { outcome ->
                when (outcome) {
                    is LitxdbRequestOutcome.Results -> {
                        val page = outcome.page
                        val visibleWorks = if (spec.filters.hideRead) {
                            page.works.filterNot { readingStatusFor(it.id) == ReadingStatus.Completed }
                        } else {
                            page.works
                        }
                        val readHidden = page.works.size - visibleWorks.size
                        val visibleIds = visibleWorks.map { it.id }.toSet()
                        litxdbDescriptions = outcome.descriptions.filterKeys { it in visibleIds }
                        litxdbWorkIds = visibleIds
                        searchHiddenCount = outcome.hiddenCount + readHidden
                        searchResultCounts = SearchResultCounts(
                            serverTotal = page.total,
                            shownOnPage = visibleWorks.size,
                            readHiddenOnPage = readHidden,
                            hasPreviousPage = page.previous != null,
                            hasNextPage = page.next != null,
                        )
                        searchPage = page.copy(works = visibleWorks)
                        searchPending = false
                    }
                    is LitxdbRequestOutcome.Failure -> {
                        searchFailure = outcome.message
                        searchPending = false
                    }
                    is LitxdbRequestOutcome.Challenge -> {
                        searchFailure = outcome.message
                        searchChallengeUrl = null
                        searchPending = false
                    }
                }
            },
            onFailure = { error ->
                searchFailure = error.message ?: error::class.java.simpleName
                searchPending = false
            },
        )
        searchGeneration = request.generation
    }

    fun isPartialWork(workId: String): Boolean {
        val currentReader = reader
        if (currentReader != null && currentReader.work.id == workId) {
            return isPartialIncomplete(currentReader.manifest)
        }
        val work = works.firstOrNull { it.id == workId }
            ?: selected?.takeIf { it.id == workId }
            ?: saved.firstOrNull { it.id == workId }
            ?: history.firstOrNull { it.id == workId }
            ?: offline.firstOrNull { it.id == workId }
        return work != null && isPartialIncomplete(work)
    }

    fun loadedWordCount(workId: String): Long =
        works.firstOrNull { it.id == workId }?.wordCount
            ?: reader?.takeIf { it.work.id == workId }?.work?.wordCount
            ?: 0L

    fun readingStatusFor(workId: String): ReadingStatus =
        readingStates[workId]?.let(::readingStatusFromRow) ?: ReadingStatus.Unread

    fun readingEstimateFor(workId: String, wordCount: Long): ReadingEstimate? {
        val row = readingStates[workId]
        val status = readingStatusFor(workId)
        if (readingInsightsEnabled && !isPartialWork(workId) && status != ReadingStatus.Completed) {
            val calibrated = estimateReadingTime(
                wordCount = wordCount,
                progressFraction = if (status == ReadingStatus.InProgress) row?.let(::progressFraction) else null,
                state = readingInsightsState,
                totalComplete = true,
            )
            if (calibrated != null && calibrated.source == ReadingTimeSource.Calibrated) {
                val total = calibrated.totalMinutes
                val remaining = calibrated.remainingMinutes
                return ReadingEstimate(
                    totalMinutes = total,
                    remainingMinutes = remaining,
                )
            }
        }
        return readingEstimateForStatus(
            status = status,
            wordCount = wordCount,
            progressFraction = row?.let(::progressFraction),
            partialIncomplete = isPartialWork(workId),
        )
    }

    fun readingInsightsPaceLabel(): String = when {
        !readingInsightsEnabled -> "Off"
        calibratedWordsPerMinute(readingInsightsState) != null ->
            "${calibratedWordsPerMinute(readingInsightsState)!!.toInt()} words/min calibrated"
        else -> "220 words/min default"
    }

    fun readingInsightsSummary(): ReadingInsightsSummary {
        val byWork = (works + offline + history + saved).distinctBy { it.id }
            .associate { work -> work.id to insightsWork(work, readingStates[work.id]) }
        return buildReadingInsightsSummary(readingInsightsState, byWork)
    }

    suspend fun setExplainableDiscoveryEnabled(enabled: Boolean) {
        explainableDiscoveryEnabled = enabled
        withContext(Dispatchers.IO) {
            runCatching {
                repo.setSearchPref(DISCOVERY_ENABLED_PREF_KEY, if (enabled) "1" else "0")
            }
        }
    }

    suspend fun hideDiscoveryWork(workId: String) {
        if (workId.isBlank()) return
        discoveryHiddenIds = discoveryHiddenIds + workId
        persistDiscoveryHiddenIds()
    }

    suspend fun resetDiscoveryHiddenWorks() {
        discoveryHiddenIds = emptySet()
        persistDiscoveryHiddenIds()
    }

    private suspend fun persistDiscoveryHiddenIds() {
        withContext(Dispatchers.IO) {
            runCatching { repo.setSearchPref(DISCOVERY_HIDDEN_PREF_KEY, discoveryHiddenIds.joinToString("|")) }
        }
    }

    fun explainableDiscovery(): ExplainableDiscoveryResult {
        val candidates = (works + offline + history + saved).distinctBy { it.id }
        return buildExplainableDiscovery(
            works = candidates,
            history = history,
            readingStates = readingStates,
            filters = searchSpec.filters,
            tagsByWorkId = liveSubmissions.mapValues { it.value.tags },
            series = seriesInfoCache.values.toList(),
            preferences = DiscoveryPreferences(
                enabled = explainableDiscoveryEnabled,
                hiddenWorkIds = discoveryHiddenIds,
            ),
            resetSignals = false,
            limit = 5,
        )
    }

    suspend fun setReadingInsightsEnabled(enabled: Boolean) {
        if (!enabled) finishReaderInsightSession()
        readingInsightsEnabled = enabled
        readingInsightsState = if (enabled) {
            readingInsightsState.copy(enabled = true)
        } else {
            ReadingInsightsState(enabled = false)
        }
        withContext(Dispatchers.IO) {
            runCatching { repo.setSearchPref(READING_INSIGHTS_PREF_KEY, if (enabled) "1" else "0") }
        }
    }

    suspend fun resetReadingInsights() {
        finishReaderInsightSession()
        readingInsightsState = readingInsightsState.copy(sessions = emptyList(), openSessions = emptyMap())
        withContext(Dispatchers.IO) { runCatching { repo.clearReadingSessions() } }
    }

    private fun beginReaderInsightSession(work: Work, revisionId: Long, row: ReadingStateRow?) {
        if (!readingInsightsEnabled) return
        finishReaderInsightSession()
        val nowMono = System.nanoTime() / 1_000_000L
        val nowWall = System.currentTimeMillis()
        readerInsightClientId = "ins:$revisionId:${readerEpoch}:${nowMono}"
        readerInsightWorkId = work.id
        readerInsightRevisionId = revisionId
        readingInsightsState = beginReadingSession(
            state = readingInsightsState,
            workId = work.id,
            monotonicNowMs = nowMono,
            wallNowMs = nowWall,
            startProgressFraction = row?.let(::progressFraction),
        )
    }

    private fun finishReaderInsightSession() {
        val workId = readerInsightWorkId ?: return
        val clientId = readerInsightClientId
        val revisionId = readerInsightRevisionId
        val wordCount = reader?.takeIf { it.work.id == workId }?.work?.wordCount
            ?: knownWorkFor(workId)?.wordCount ?: 0L
        val row = readingStates[workId]
        val nowMono = System.nanoTime() / 1_000_000L
        val nowWall = System.currentTimeMillis()
        val before = readingInsightsState
        val after = endReadingSession(
            state = before,
            workId = workId,
            monotonicNowMs = nowMono,
            wallNowMs = nowWall,
            endProgressFraction = row?.let(::progressFraction),
            wordCount = wordCount,
        )
        val appended = after.sessions.drop(before.sessions.size).lastOrNull()
        readingInsightsState = after
        if (appended != null && readingInsightsEnabled && clientId.isNotBlank()) {
            runCatching {
                repo.saveReadingSession(
                    workId = workId,
                    revisionId = revisionId,
                    clientSessionId = clientId,
                    startedAt = appended.startedWallMs,
                    endedAt = appended.endedWallMs,
                    activeMs = appended.activeMs,
                    wordsEstimate = appended.estimatedWords,
                )
            }
        }
        readerInsightClientId = ""
        readerInsightWorkId = null
        readerInsightRevisionId = 0L
    }

    fun noteReaderActivity() {
        val workId = readerInsightWorkId ?: return
        readingInsightsState = recordReaderActivity(
            state = readingInsightsState,
            workId = workId,
            monotonicNowMs = System.nanoTime() / 1_000_000L,
        )
    }

    fun pauseReaderInsightsForBackground() {
        val workId = readerInsightWorkId ?: return
        readingInsightsState = pauseReadingSession(
            state = readingInsightsState,
            workId = workId,
            monotonicNowMs = System.nanoTime() / 1_000_000L,
        )
    }

    fun resumeReaderInsightsFromBackground() {
        val workId = readerInsightWorkId ?: return
        readingInsightsState = resumeReadingSession(
            state = readingInsightsState,
            workId = workId,
            monotonicNowMs = System.nanoTime() / 1_000_000L,
        )
    }

    /** RC-02: records the departure anchor before a deliberate Contents, Find or Bookmark jump. */
    suspend fun recordReaderJumpFor(workId: String, kind: String, label: String? = null) {
        val current = reader?.takeIf { it.work.id == workId } ?: return
        val candidate = bookmarkAnchor(
            explicitSelection = current.hasExplicitSelection,
            selectedOrdinal = current.selectedOrdinal,
            selectedOffset = current.selectedOffset,
            passiveOrdinal = current.passivePosition?.ordinal,
            passiveOffset = current.passivePosition?.utf16Offset ?: 0L,
            blockCount = current.manifest.blockCount,
            passiveIsNewer = current.passiveSinceSelection,
        ) ?: return
        val anchor = runCatching {
            repo.anchorForBlock(current.manifest.revisionId, candidate.ordinal, candidate.utf16Offset)
        }.getOrNull() ?: return
        withContext(Dispatchers.IO) {
            runCatching { repo.pushReadingJump(workId, anchor, kind, label) }
        }
        reloadReaderJumps(workId)
    }

    val canReturnReaderJump: Boolean
        get() {
            val current = reader ?: return false
            return readerJumps.any { it.workId == current.work.id }
        }

    private suspend fun reloadReaderJumps(workId: String, revisionId: Long? = null, blockCount: Long? = null) {
        val current = reader?.takeIf { it.work.id == workId }
        val revision = revisionId ?: current?.manifest?.revisionId ?: 0L
        val blocks = blockCount ?: current?.manifest?.blockCount ?: Long.MAX_VALUE
        val loaded = withContext(Dispatchers.IO) {
            runCatching { repo.listReadingJumps(workId) }.getOrDefault(emptyList())
        }
        val valid = loaded.filter { jump ->
            revision <= 0L || (jump.revisionId == revision && jump.anchor.ordinal < blocks)
        }
        val invalidIds = loaded.filterNot { it in valid }.map { it.id }
        if (invalidIds.isNotEmpty()) {
            withContext(Dispatchers.IO) { invalidIds.forEach { runCatching { repo.deleteReadingJump(it) } } }
        }
        readerJumps = valid
    }

    /** RC-02: returns to the newest saved departure anchor without creating a bookmark. */
    suspend fun returnReaderJump() {
        val current = reader ?: return
        val jump = readerJumps.firstOrNull { it.workId == current.work.id } ?: return
        val target = runCatching { repo.locate(current.work.id, jump.anchor) }.getOrNull()
        if (target == null || target.resolution == "not_found") {
            withContext(Dispatchers.IO) { runCatching { repo.deleteReadingJump(jump.id) } }
            reloadReaderJumps(current.work.id)
            reader = current.copy(message = "Your previous place is no longer in this copy.")
            return
        }
        withContext(Dispatchers.IO) { runCatching { repo.deleteReadingJump(jump.id) } }
        openReader(current.work, target.ordinal, target.offset)
        reader = reader?.copy(message = "Returned to where you left off.")
        reloadReaderJumps(current.work.id)
    }

    /** RC-03: offer only, evaluated at the verified end of a complete work. */
    fun readerSeriesEndOffer(): SeriesEndContinuationResult? {
        if (!readerAtVerifiedEnd) return null
        val current = reader ?: return null
        val submission = liveSubmissions[current.work.id] ?: return null
        val series = submission.series?.let { seriesInfoCache[it.id] } ?: return null
        val boundary = seriesEndBoundary(
            partial = current.manifest.partial,
            pagesDone = current.manifest.pagesDone,
            pagesTotal = current.manifest.pagesTotal,
            blockCount = current.manifest.blockCount,
            visibleOrdinal = current.manifest.blockCount - 1L,
        )
        val manualUnread = readingStates.values
            .filter { it.status == "unread" }
            .map { it.workId }
            .toSet()
        return seriesEndContinuation(
            series = series,
            currentId = submission.id,
            boundary = boundary,
            statusForWorkId = { id -> readingStatusFor(id) },
            manualUnreadWorkIds = manualUnread,
            savedIds = downloadedIds,
        )
    }

    suspend fun openSeriesEndTarget(target: SeriesEndTarget) {
        val current = reader ?: return
        val base = liveSubmissions[current.work.id] ?: return
        openStoryFromSubmission(
            base.copy(id = target.submissionId, title = target.title, slug = target.slug),
            cacheBeforeFetch = false,
        )
    }

    suspend fun loadJournal() {
        journalNotes = withContext(Dispatchers.IO) {
            runCatching { repo.listReadingNotes() }.getOrDefault(emptyList())
        }
    }

    fun updateJournalQuery(query: String) {
        journalQuery = query
    }

    fun clearJournalNotice() {
        journalNotice = null
        journalExportPreview = null
    }

    fun openJournal() {
        tab = Route.Journal
    }

    suspend fun refreshCurrentHighlights(workId: String) {
        currentHighlights = withContext(Dispatchers.IO) {
            runCatching { repo.listHighlights(workId) }.getOrDefault(emptyList())
        }
    }

    suspend fun addReaderHighlight(color: String? = null, note: String? = null) {
        val current = reader ?: return
        val candidate = bookmarkAnchor(
            explicitSelection = current.hasExplicitSelection,
            selectedOrdinal = current.selectedOrdinal,
            selectedOffset = current.selectedOffset,
            passiveOrdinal = current.passivePosition?.ordinal,
            passiveOffset = current.passivePosition?.utf16Offset ?: 0L,
            blockCount = current.manifest.blockCount,
            passiveIsNewer = current.passiveSinceSelection,
        ) ?: run {
            showBookmarkFeedback(current, "Choose a passage to highlight first.")
            return
        }
        val block = current.blocks.firstOrNull { it.ordinal == candidate.ordinal }
            ?: current.window?.let { window -> loadReaderBlock(window, candidate.ordinal) }
        val endLength = (block?.text?.length ?: (candidate.utf16Offset.toInt() + 1)).coerceAtLeast(1)
        val start = candidate.utf16Offset.toInt().coerceIn(0, endLength - 1)
        val end = endLength.coerceAtLeast(start + 1)
        val saved = runCatching {
            withContext(Dispatchers.IO) {
                repo.addHighlight(
                    workId = current.work.id,
                    revisionId = current.manifest.revisionId,
                    startOrdinal = candidate.ordinal,
                    startOffset = start.toLong(),
                    endOrdinal = candidate.ordinal,
                    endOffset = end.toLong(),
                    color = color,
                    note = note,
                )
            }
        }
        if (saved.isSuccess) {
            refreshCurrentHighlights(current.work.id)
            showBookmarkFeedback(current, "Highlight saved on this device.")
        } else {
            showBookmarkFeedback(current, "Couldn't save the highlight.")
        }
    }

    suspend fun deleteHighlight(highlight: Highlight) {
        withContext(Dispatchers.IO) { runCatching { repo.deleteHighlight(highlight.id) } }
        refreshCurrentHighlights(highlight.workId)
    }

    suspend fun updateJournalHighlightNote(highlightId: Long, note: String?) {
        withContext(Dispatchers.IO) {
            runCatching { repo.updateHighlight(highlightId, null, note ?: "") }
        }
        loadJournal()
    }

    suspend fun deleteJournalHighlight(highlightId: Long) {
        withContext(Dispatchers.IO) { runCatching { repo.deleteHighlight(highlightId) } }
        loadJournal()
    }

    fun prepareJournalExport() {
        val notes = journalNotes.filter { note ->
            val query = journalQuery.trim()
            query.isEmpty() ||
                note.note.contains(query, ignoreCase = true) ||
                note.workTitle.contains(query, ignoreCase = true) ||
                note.author.contains(query, ignoreCase = true) ||
                note.category.contains(query, ignoreCase = true)
        }
        journalExportPreview = buildString {
            appendLine("Reading journal (${notes.size} notes, user-authored only)")
            notes.forEach { note ->
                appendLine("${note.workTitle} — ${note.author} [${note.source}]")
                appendLine(note.note)
                appendLine()
            }
        }.trim()
        journalNotice = if (notes.isEmpty()) "No journal notes match this search." else "Preview ready. Only your notes and work metadata are included."
    }

    private suspend fun reloadReadingStates() {
        readingStates = withContext(Dispatchers.IO) {
            runCatching { repo.listReadingStates() }.getOrDefault(readingStates.values.toList())
        }.associateBy { it.workId }
    }

    private suspend fun refreshReadingState(workId: String) {
        val row = withContext(Dispatchers.IO) {
            runCatching { repo.getReadingState(workId) }.getOrNull()
        }
        if (row != null) readingStates = readingStates + (workId to row)
    }

    suspend fun markReadingStatus(workId: String, explicitStatus: ReadingStatus) {
        val status = when (explicitStatus) {
            ReadingStatus.Completed -> "completed"
            ReadingStatus.Unread -> "unread"
            ReadingStatus.InProgress -> return
        }
        withContext(Dispatchers.IO) {
            runCatching { repo.setReadingStatus(workId, status, "explicit") }
        }
        refreshReadingState(workId)
    }

    suspend fun markReachedEnd(workId: String) {
        if (reader?.work?.id == workId) readerAtVerifiedEnd = true
        if (readingStatusFor(workId) == ReadingStatus.Completed) return
        withContext(Dispatchers.IO) {
            runCatching { repo.setReadingStatus(workId, "completed", "auto_end") }
        }
        refreshReadingState(workId)
    }

    private suspend fun reloadReadingQueue() {
        readingQueue = withContext(Dispatchers.IO) {
            runCatching { repo.listReadingQueue() }.getOrDefault(readingQueue)
        }
    }

    fun isInReadingQueue(workId: String): Boolean = readingQueue.any { it.workId == workId }

    fun dismissQueueNotice() {
        queueNotice = null
    }

    suspend fun addLiveSubmissionToQueue(sub: LiveSubmission) {
        queueNotice = null
        if (sub.slug.isBlank() || sub.title.isBlank()) {
            queueNotice = "This work can't be added to the reading queue."
            return
        }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                repo.enqueueReadingQueue(
                    workId = sub.workId,
                    slug = sub.slug,
                    title = sub.title,
                    author = sub.authorName.ifBlank { "Literotica Author" },
                    category = sub.categoryName.ifBlank { "Story" }.uppercase(),
                    contentType = sub.contentType,
                )
            }
        }
        if (result.isSuccess) {
            queueNotice = null
            reloadReadingQueue()
        } else {
            queueNotice = "Couldn't add to the reading queue."
        }
    }

    suspend fun addToReadingQueue(work: Work) {
        queueNotice = null
        val sub = liveSubmissions[work.id]
        if (sub != null) {
            addLiveSubmissionToQueue(sub)
            return
        }
        val slug = work.id.removePrefix("lit:").takeIf { it.isNotBlank() } ?: work.coverKey
        val title = work.title
        if (slug.isBlank() || title.isBlank()) {
            queueNotice = "This work can't be added to the reading queue."
            return
        }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                repo.enqueueReadingQueue(
                    workId = work.id,
                    slug = slug,
                    title = title,
                    author = work.author.ifBlank { "Literotica Author" },
                    category = work.category.ifBlank { "Story" }.uppercase(),
                    contentType = work.contentType.ifBlank { "story" },
                )
            }
        }
        if (result.isSuccess) {
            queueNotice = null
            reloadReadingQueue()
        } else {
            queueNotice = "Couldn't add to the reading queue."
        }
    }

    suspend fun removeFromReadingQueue(workId: String) {
        queueNotice = null
        val result = withContext(Dispatchers.IO) {
            runCatching { repo.removeReadingQueue(workId) }
        }
        if (result.isSuccess) {
            queueNotice = null
            reloadReadingQueue()
        } else {
            queueNotice = "Couldn't remove from the reading queue."
        }
    }

    suspend fun moveReadingQueueItem(workId: String, direction: Int) {
        queueNotice = null
        if (direction != -1 && direction != 1) return
        val result = withContext(Dispatchers.IO) {
            runCatching { repo.moveReadingQueue(workId, direction) }
        }
        if (result.isSuccess) {
            queueNotice = null
            reloadReadingQueue()
        } else {
            queueNotice = "Couldn't move this queue item."
        }
    }

    suspend fun openReadingQueueItem(item: ReadingQueueItem) {
        val request = beginReaderOpen(loading = false)
        try {
            queueNotice = null
            val localManifest = runCatching {
                withContext(Dispatchers.IO) { repo.openReader(item.workId) }
            }.getOrNull()
            if (!isReaderOpenCurrent(request)) return
            val localWork = runCatching {
                withContext(Dispatchers.IO) { repo.openWork(item.workId) }
            }.getOrNull()
            if (!isReaderOpenCurrent(request)) return
            if (localManifest != null && localManifest.blockCount > 0L && localWork != null) {
                openReader(localWork, openRequest = request)
                return
            }
            if (apiClient == null) {
                queueNotice = "This story isn't saved offline. Connect and try again."
                return
            }
            if (item.slug.isBlank()) {
                queueNotice = "This story can't be opened yet."
                return
            }
            val cachedSubmission = liveSubmissions[item.workId]
            lastSeriesRetryItem = null
            lastSharedStorySlug = null
            lastAttemptedLiveSubmission = cachedSubmission
            startOpenTiming("queue_open")
            setReaderOpenLoading(request, true)
            liveReaderError = null
            liveReaderChallengeUrl = null
            val result = openLiveProgressive(
                submission = cachedSubmission,
                slug = item.slug,
                cacheBeforeFetch = cachedSubmission != null,
                request = request,
            )
            if (!isReaderOpenCurrent(request) || result.cancelled) return
            if (!result.opened) {
                liveReaderChallengeUrl = result.challengeUrl
                liveReaderError = result.message ?: "Could not open this story."
                queueNotice = if (result.offline) {
                    "This story isn't saved offline. Connect and try again."
                } else {
                    result.message ?: "Could not open this story."
                }
            } else {
                liveReaderError = null
                liveReaderChallengeUrl = null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            finishReaderOpen(request)
        }
    }

    fun cancelSearch() {
        if (!searchPending) return
        searchGeneration = cancelSearchRequests()
        searchPending = false
        searchCancelled = true
    }

    fun retryLitxdbHandoff(): LitxdbActivationOutcome? {
        ensureLitxdbController()
        val controller = litxdbAgeHandoffController ?: return null
        if (!controller.retryAvailable) return null
        val outcome = controller.retry(litxdbTermsStatus, litxdbSupportsLanguage(languageId))
        refreshLitxdbAvailability()
        return outcome
    }

    fun completeLitxdbHandoff(generation: Long, result: LitXdbAgeHandoffResult) {
        ensureLitxdbController()
        litxdbAgeHandoffController?.completeHandoff(generation, result)
        refreshLitxdbAvailability()
    }

    fun searchAgain() {
        if (searchEngine == SearchEngine.LitXdb) {
            ensureLitxdbController()
            val controller = litxdbAgeHandoffController
            if (controller?.retryAvailable == true) {
                // shortcut: handoff mechanisms are synchronous; production uses Unsupported.
                // Upgrade to an async completion path before enabling a live handoff.
                val outcome = controller.retry(litxdbTermsStatus, litxdbSupportsLanguage(languageId))
                refreshLitxdbAvailability()
                if (!outcome.active || outcome.pending) {
                    searchFailure = outcome.message ?: "LitXDB is currently unavailable."
                    return
                }
            }
        }
        requestSearch(requestedSearchCursor)
    }

    fun closeSearch() = searchRequests.close()

    fun launchUiLoad(block: suspend AppState.() -> Unit) {
        if (!uiScope.isActive) return
        uiScope.launch { this@AppState.block() }
    }

    fun close() {
        cancelReaderPageFetch()
        listenController?.let { ListenPlaybackRuntime.release(it) }
        uiScope.cancel()
        listenScope.cancel()
        readerScope.cancel()
        downloadScope.cancel()
        preferenceScope.cancel()
        memberScope.cancel()
    }

    fun saveSearchListPosition(index: Int, offset: Int) {
        searchListPosition = searchListPosition.save(index, offset)
    }

    fun openSaveDestination(work: Work) {
        saveSheetWork = work
        saveFrom = when (tab) {
            Route.Reader, Route.LiveAccount -> tab
            else -> Route.Details
        }
        tab = Route.SaveDestination
    }

    fun backToTab() {
        if (tab == Route.ListeningSettings && listenVoicePickerOpen) {
            closeListenVoicePicker()
            return
        }
        invalidateReaderOpen()
        tab = when (tab) {
            Route.Details -> {
                val previous = detailsStack.removeLastOrNull()
                if (previous != null) {
                    selected = previous.first
                    detailsFrom = previous.second
                    similarGeneration++
                    similarLoading = false
                    similarStories = emptyList()
                    similarError = null
                    similarChallengeUrl = null
                    detailsDownloadMessage = null
                    detailsDownloadError = null
                    detailsDownloadChallengeUrl = null
                    detailsDownloadBusy = false
                    detailsAvailabilityChecking = false
                    detailsAvailabilityBlockedReason = null
                    detailsRetryAction = DetailsRecoveryAction.Download
                    detailsRecoveryWorkId = null
                    detailsAvailabilityRequestId += 1
                    selectedIsDownloaded = runCatching { repo.hasDownloadedCopy(previous.first.id) }.getOrDefault(false)
                    Route.Details
                } else {
                    detailsFrom.takeIf { it != Route.Details } ?: Route.Browse
                }
            }
            Route.Search -> {
                val origin = searchOrigin
                searchOrigin = null
                val returnToDetails = searchDetailsReturn
                searchDetailsReturn = null
                if (origin == Route.Details && returnToDetails != null) {
                    val work = returnToDetails.selected
                    selected = work
                    detailsFrom = returnToDetails.from
                    detailsStack.clear()
                    detailsStack.addAll(returnToDetails.stack)
                    similarGeneration++
                    similarLoading = false
                    similarStories = emptyList()
                    similarError = null
                    similarChallengeUrl = null
                    detailsDownloadMessage = null
                    detailsDownloadError = null
                    detailsDownloadChallengeUrl = null
                    detailsDownloadBusy = false
                    detailsAvailabilityChecking = false
                    detailsAvailabilityBlockedReason = null
                    detailsRetryAction = DetailsRecoveryAction.Download
                    detailsRecoveryWorkId = null
                    detailsAvailabilityRequestId += 1
                    selectedIsDownloaded = runCatching { repo.hasDownloadedCopy(work.id) }.getOrDefault(false)
                }
                origin ?: Route.Search
            }
            Route.AdvancedFilters -> filtersFrom.takeIf { it != Route.AdvancedFilters } ?: Route.Search
            Route.Reader -> readerFrom
            Route.Privacy -> privacyFrom.takeIf { it != Route.Privacy } ?: Route.Library
            Route.Offline -> offlineFrom.takeIf { it != Route.Offline } ?: Route.Library
            Route.History, Route.DeviceLists, Route.Journal, Route.ReadingInsights -> Route.Library
            Route.Appearance -> appearanceFrom.takeIf { it != Route.Appearance } ?: Route.Library
            Route.Contents, Route.Find -> Route.Reader
            Route.ReaderSettings -> readerSettingsFrom.takeIf { it != Route.ReaderSettings } ?: Route.Reader
            Route.Settings -> settingsFrom.takeIf { it != Route.Settings } ?: Route.Library
            Route.ListeningSettings -> {
                listenVoicePickerOpen = false
                listeningSettingsFrom.takeIf { it != Route.ListeningSettings } ?: Route.Reader
            }
            Route.SaveDestination -> when {
                saveFrom == Route.Details && selected == null -> Route.Browse
                else -> saveFrom
            }
            Route.CloudflareVerify -> cloudflareVerifyReturnTo
            Route.StoryComments -> storyCommentsFrom
            Route.HelpEditorial -> helpFrom
            else -> tab
        }
    }

    suspend fun retryLastLiveSubmission() {
        when (resolveLiveRetryTarget(
            hasSeriesItem = lastSeriesRetryItem != null,
            hasSubmission = lastAttemptedLiveSubmission != null,
            hasSharedStory = !lastSharedStorySlug.isNullOrBlank(),
            hasSpinnerCategory = spinnerRetryCategory != null,
        )) {
            LiveRetryTarget.SeriesItem -> lastSeriesRetryItem?.let { openSeriesItem(it) }
            LiveRetryTarget.Submission -> lastAttemptedLiveSubmission?.let { openLiveSubmission(it) }
            LiveRetryTarget.SharedStory -> lastSharedStorySlug?.let { openSharedStorySlug(it) }
            LiveRetryTarget.Spinner -> spinnerRetryCategory?.let { spinRandomStory(it) }
            null -> Unit
        }
    }

    fun dismissSharedStoryNotice() {
        sharedStoryNotice = null
    }

    suspend fun handleSharedText(raw: String) {
        val slug = parseSharedStorySlug(raw)
        if (slug == null) {
            sharedStoryNotice = SHARED_STORY_INVALID
            return
        }
        val readerWorkId = reader?.work?.id
        val detailsWorkId = if (tab == Route.Details) selected?.id else null
        if (shouldIgnoreSharedOpen(slug, sharedStoryOpenSlug, readerWorkId, detailsWorkId)) return
        openSharedStorySlug(slug)
    }

    private suspend fun openSharedStorySlug(slug: String) {
        val request = beginReaderOpen(loading = false)
        try {
            sharedStoryNotice = null
            liveReaderError = null
            liveReaderChallengeUrl = null
            lastSeriesRetryItem = null
            lastAttemptedLiveSubmission = null
            lastSharedStorySlug = slug
            sharedStoryOpenSlug = slug
            sharedStoryOpening = true
            startOpenTiming("shared_link")
            val workId = "lit:$slug"
            val result = openLiveProgressive(
                submission = null,
                slug = slug,
                cacheBeforeFetch = true,
                request = request,
            )
            if (!isReaderOpenCurrent(request) || result.cancelled) return
            if (result.opened && reader?.work?.id == workId) {
                sharedStoryNotice = null
                liveReaderError = null
                liveReaderChallengeUrl = null
                lastSharedStorySlug = null
            } else if (tab == Route.Reader || tab == Route.Search) {
                sharedStoryNotice = null
                liveReaderChallengeUrl = result.challengeUrl
                liveReaderError = result.message ?: SHARED_STORY_UNAVAILABLE
            } else {
                sharedStoryNotice = SHARED_STORY_UNAVAILABLE
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (!isReaderOpenCurrent(request)) return
            if (tab == Route.Reader || tab == Route.Search) {
                liveReaderChallengeUrl = null
                liveReaderError = SHARED_STORY_UNAVAILABLE
            } else {
                sharedStoryNotice = SHARED_STORY_UNAVAILABLE
            }
        } finally {
            if (finishReaderOpen(request)) {
                sharedStoryOpening = false
                sharedStoryOpenSlug = null
            }
        }
    }

    suspend fun spinRandomStory(category: LiveCategory) {
        val client = apiClient ?: return
        if (category.id <= 0 || spinnerBusy) return
        val gen = ++spinnerGeneration
        val request = beginReaderOpen(loading = true)
        spinnerBusy = true
        liveReaderError = null
        liveReaderChallengeUrl = null
        lastAttemptedLiveSubmission = null
        lastSeriesRetryItem = null
        lastSharedStorySlug = null
        spinnerRetryCategory = category
        try {
            var chosen: LiveSubmission? = null
            var challengeUrl: String? = null
            var errorMessage: String? = null
            var attempts = 0
            while (attempts < 3 && chosen == null) {
                attempts++
                val res = withContext(Dispatchers.IO) {
                    client.fetchCategoryFeed(category.id, LiveFeedOrder.Random, page = 1, limit = 25)
                }
                if (gen != spinnerGeneration || !isReaderOpenCurrent(request)) return
                when (res) {
                    is LiveResult.Ok -> {
                        val openWorkId = reader?.work?.id
                        chosen = res.value.items.firstOrNull { sub ->
                            sub.workId !in spinnerSeenWorkIds && sub.workId != openWorkId
                        }
                    }
                    is LiveResult.ChallengeRequired -> {
                        challengeUrl = res.verifyUrl
                        errorMessage = res.message
                        break
                    }
                    is LiveResult.Offline -> {
                        errorMessage = res.message
                        break
                    }
                    is LiveResult.Unauthorized -> {
                        errorMessage = res.message
                        break
                    }
                    is LiveResult.RateLimited -> {
                        errorMessage = res.message
                        break
                    }
                    is LiveResult.NotFound -> {
                        errorMessage = res.message
                        break
                    }
                    is LiveResult.Unavailable -> {
                        errorMessage = res.message
                        break
                    }
                }
            }
            if (gen != spinnerGeneration || !isReaderOpenCurrent(request)) return
            spinnerBusy = false
            val pick = chosen
            if (pick != null) {
                spinnerSeenWorkIds += pick.workId
                spinnerRetryCategory = null
                finishReaderOpen(request)
                openStoryFromSubmission(pick)
            } else {
                liveReaderChallengeUrl = challengeUrl
                liveReaderError = errorMessage ?: "No fresh story found. Try the spinner again."
                spinnerRetryCategory = category
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (gen == spinnerGeneration) spinnerBusy = false
            finishReaderOpen(request)
        }
    }

    fun openCloudflareVerify(url: String, onRetry: (suspend () -> Unit)? = null) {
        if (tab != Route.CloudflareVerify) {
            cloudflareVerifyReturnTo = tab
        }
        cloudflareVerifyUrl = url
        cloudflareRetryAction = onRetry
        tab = Route.CloudflareVerify
    }

    fun cancelCloudflareVerify() {
        cloudflareRetryAction = null
        if (tab == Route.CloudflareVerify) {
            tab = cloudflareVerifyReturnTo
        }
    }

    suspend fun finishCloudflareVerify(userAgent: String, cookies: Map<String, String>) {
        apiClient?.setCloudflareClearance(userAgent, cookies)
        val retry = cloudflareRetryAction
        cloudflareRetryAction = null
        if (tab == Route.CloudflareVerify) {
            tab = cloudflareVerifyReturnTo
        }
        try {
            retry?.invoke()
        } finally {
            apiClient?.clearCloudflareClearance()
        }
    }

    internal suspend fun openReader(
        work: Work,
        startOrdinal: Long? = null,
        startOffset: Long = 0L,
        preserveTiming: Boolean = false,
        openRequest: ReaderOpenRequest? = null,
    ) {
        if (openRequest == null) {
            invalidateReaderOpen()
        } else if (!isReaderOpenCurrent(openRequest)) {
            return
        }
        if (!preserveTiming) startOpenTiming("local_cache")
        cancelReaderPageFetch()
        stopListeningForContentChange()
        val epoch = ++readerEpoch
        val origin = tab
        if (work.contentType.equals("audio", ignoreCase = true)) {
            pendingReaderOpen = null
            if (tab == origin) openDetails(work)
            return
        }
        val manifest = repo.openReader(work.id) ?: run {
            pendingReaderOpen = null
            if (tab == origin) openDetails(work)
            return
        }
        val partialIncomplete = isPartialPageRevision(
            manifest.partial,
            manifest.pagesDone,
            manifest.pagesTotal,
        )
        // Partial sessions keep all loaded blocks in memory so appending a page
        // cannot desynchronise a fixed window; complete copies use the window.
        val window = if (!manifest.partial && work.contentType != "poetry" &&
            manifest.blockCount in 257L..Int.MAX_VALUE.toLong() - 1
        ) {
            ReaderWindowModel(manifest)
        } else null
        val blocks = if (window == null) repo.loadAllBlocks(manifest.revisionId) else emptyList()
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        var historyFailed = false
        try {
            repo.touchHistory(work.id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            historyFailed = true
        }
        try {
            history = repo.listWorks("history")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            historyFailed = true
        }
        val start = resolveReaderStart(
            startOrdinal = startOrdinal,
            startOffset = startOffset,
            storedAnchorOrdinal = stored?.ordinal,
            storedAnchorRevisionId = stored?.revisionId,
            locatedResolution = located?.resolution,
            locatedOrdinal = located?.ordinal,
            locatedOffset = located?.offset,
            currentRevisionId = manifest.revisionId,
            blockCount = manifest.blockCount,
            isPartial = partialIncomplete,
        )
        // An explicit target wins over the stored position: opening a chapter or a
        // bookmark must land there, not on the last place the reader stopped.
        val focus = start.ordinal ?: located?.ordinal
        if (openRequest != null && !isReaderOpenCurrent(openRequest)) return
        if (tab != origin || readerEpoch != epoch) return
        readerFrom = readerReturnRoute(origin, readerFrom)
        bookmarkFeedback = null
        lastBookmarkTap = null
        lastBookmarkTapAtMs = 0L
        reader = ReaderState(
            epoch = epoch,
            work = work,
            manifest = manifest,
            blocks = blocks,
            restored = located,
            restoredAnchor = stored,
            selectedOrdinal = focus,
            selectedOffset = start.offset,
            message = readerOpenMessage(start.message, historyFailed),
            focusOrdinal = focus,
            window = window,
            hasExplicitSelection = false,
        )
        readerFetchState = if (partialIncomplete) {
            ReaderFetchStatus(
                workId = work.id,
                revisionId = manifest.revisionId,
                pagesLoaded = manifest.pagesDone,
                pagesTotal = manifest.pagesTotal,
            )
        } else {
            null
        }
        markReaderLoadedForTiming(manifest)
        liveReaderError = null
        liveReaderChallengeUrl = null
        readerAtVerifiedEnd = false
        reloadReaderJumps(work.id, manifest.revisionId, manifest.blockCount)
        refreshCurrentHighlights(work.id)
        tab = Route.Reader
        beginReaderInsightSession(work, manifest.revisionId, readingStates[work.id])
    }

    internal suspend fun loadReaderBlock(window: ReaderWindowModel, ordinal: Long): Block? =
        withContext(Dispatchers.IO) {
            window.blockAt(ordinal) { from, limit, budget ->
                repo.readBlocks(window.manifest.revisionId, from, limit, budget)
            }
        }

    private suspend fun refreshWorkAfterAppend(workId: String) {
        val updated = withContext(Dispatchers.IO) {
            runCatching { repo.openWork(workId) }.getOrNull()
        } ?: return
        works = works.map { if (it.id == workId) updated else it }
        saved = saved.map { if (it.id == workId) updated else it }
        history = history.map { if (it.id == workId) updated else it }
        if (selected?.id == workId) selected = updated
    }

    /**
     * Called by ReaderScreen as the visible page changes. At most one adjacent
     * page (the next missing page) is prefetched, and only when the reader has
     * reached the last loaded page. Failed or challenged pages never auto-retry.
     */
    fun onReaderPageVisible(workId: String, revisionId: Long, epoch: Long, page: Int) {
        val current = reader ?: return
        if (current.work.id != workId || current.manifest.revisionId != revisionId ||
            current.epoch != epoch
        ) return
        val listenHoldsSession = listenState.workId != null &&
            listenState.status != ListenPlaybackStatus.Idle &&
            listenState.status != ListenPlaybackStatus.Completed &&
            listenState.status != ListenPlaybackStatus.Failed &&
            listenState.status != ListenPlaybackStatus.Exhausted
        if (listenHoldsSession) return
        val state = readerFetchState ?: return
        if (state.workId != workId || state.revisionId != revisionId) return
        if (!isPartialPageRevision(current.manifest.partial, current.manifest.pagesDone, current.manifest.pagesTotal)) {
            return
        }
        if (state.loading || state.failedPage != null || state.challengeUrl != null) return
        if (readerFetchJob?.isActive == true) return
        val next = nextPageToFetch(current.manifest.pagesDone, current.manifest.pagesTotal) ?: return
        if (page >= current.manifest.pagesDone) {
            startPartialPageFetch(workId, revisionId, epoch, next, targetPage = null)
        }
    }

    /** User-triggered retry of the failed page without moving the visible paragraph. */
    suspend fun retryPartialReaderFetch() {
        val current = reader ?: return
        val state = readerFetchState ?: return
        if (state.workId != current.work.id || state.revisionId != current.manifest.revisionId) return
        if (state.loading || readerFetchJob?.isActive == true) return
        if (!isPartialPageRevision(current.manifest.partial, current.manifest.pagesDone, current.manifest.pagesTotal)) {
            return
        }
        val next = nextPageToFetch(current.manifest.pagesDone, current.manifest.pagesTotal) ?: return
        val pageToLoad = state.failedPage ?: next
        val target = state.targetPage?.takeIf { it > current.manifest.pagesDone }
        startPartialPageFetch(
            workId = current.work.id,
            revisionId = current.manifest.revisionId,
            epoch = current.epoch,
            expectedPage = pageToLoad,
            targetPage = target,
        )
    }

    /** Jumps to a 1-based page; loads missing pages sequentially with inline state. */
    suspend fun openReaderPage(work: Work, page: Int) {
        if (page < 1) return
        val request = beginReaderOpen(loading = false)
        try {
            suspendListenFollow()
            val manifest = runCatching { withContext(Dispatchers.IO) { repo.openReader(work.id) } }
                .getOrNull() ?: return
            if (!isReaderOpenCurrent(request)) return
            if (!isPartialPageRevision(manifest.partial, manifest.pagesDone, manifest.pagesTotal)) {
                val chapter = manifest.chapters.firstOrNull { it.index == (page - 1).toLong() } ?: return
                openReader(work, chapter.firstOrdinal, 0L, openRequest = request)
                return
            }
            val loadedChapter = manifest.chapters.firstOrNull { it.index == (page - 1).toLong() }
            if (loadedChapter != null) {
                val current = reader?.takeIf {
                    it.work.id == work.id && it.manifest.revisionId == manifest.revisionId
                }
                if (current != null) {
                    if (!isReaderOpenCurrent(request)) return
                    reader = current.copy(
                        selectedOrdinal = loadedChapter.firstOrdinal,
                        selectedOffset = 0L,
                        focusOrdinal = loadedChapter.firstOrdinal,
                        restored = null,
                        restoredAnchor = null,
                        message = null,
                        passivePosition = null,
                        hasExplicitSelection = true,
                        passiveSinceSelection = false,
                        selectionGeneration = current.selectionGeneration + 1,
                    )
                } else {
                    openReader(work, loadedChapter.firstOrdinal, 0L, openRequest = request)
                }
                return
            }
            if (page > manifest.pagesTotal) return
            val current = reader?.takeIf {
                it.work.id == work.id && it.manifest.revisionId == manifest.revisionId
            } ?: run {
                openReader(work, openRequest = request)
                reader
            }
            if (current == null || current.work.id != work.id || !isReaderOpenCurrent(request)) return
            val state = readerFetchState ?: ReaderFetchStatus(
                workId = current.work.id,
                revisionId = current.manifest.revisionId,
                pagesLoaded = current.manifest.pagesDone,
                pagesTotal = current.manifest.pagesTotal,
            )
            if (state.loading || readerFetchJob?.isActive == true) return
            val next = nextPageToFetch(current.manifest.pagesDone, current.manifest.pagesTotal) ?: return
            startPartialPageFetch(
                workId = current.work.id,
                revisionId = current.manifest.revisionId,
                epoch = current.epoch,
                expectedPage = next,
                targetPage = page,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            finishReaderOpen(request)
        }
    }

    private fun startPartialPageFetch(
        workId: String,
        revisionId: Long,
        epoch: Long,
        expectedPage: Int,
        targetPage: Int?,
    ) {
        if (readerFetchJob?.isActive == true) return
        val client = apiClient ?: return
        val current = reader ?: return
        val state = readerFetchState ?: return
        if (current.work.id != workId || current.manifest.revisionId != revisionId ||
            current.epoch != epoch
        ) return
        if (state.workId != workId || state.revisionId != revisionId) return
        if (expectedPage !in 1..state.pagesTotal) return
        val slug = liveSubmissions[workId]?.slug?.takeIf { it.isNotBlank() }
            ?: workId.removePrefix("lit:")
        if (slug.isBlank()) return
        val effectiveTarget = targetPage?.takeIf { it in expectedPage..state.pagesTotal }
        val generation = ++readerFetchGeneration
        readerFetchState = state.copy(
            loading = true,
            loadingPage = expectedPage,
            targetPage = effectiveTarget,
            failedPage = null,
            error = null,
            challengeUrl = null,
            offline = false,
        )
        readerFetchJob = readerScope.launch {
            try {
                runPartialPageFetch(
                    client = client,
                    slug = slug,
                    workId = workId,
                    revisionId = revisionId,
                    epoch = epoch,
                    generation = generation,
                    startPage = expectedPage,
                    targetPage = effectiveTarget,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                markPartialFetchFailed(
                    generation,
                    epoch,
                    workId,
                    revisionId,
                    expectedPage,
                    error.message ?: "Could not load this page.",
                )
            } finally {
                if (generation == readerFetchGeneration) {
                    readerFetchJob = null
                }
            }
        }
    }

    private fun markPartialFetchFailed(
        generation: Long,
        epoch: Long,
        workId: String,
        revisionId: Long,
        failedPage: Int,
        message: String,
        challengeUrl: String? = null,
        offline: Boolean = false,
    ) {
        val current = activeReaderFetchState(generation, workId, revisionId, epoch) ?: return
        val listenReason = when {
            challengeUrl != null -> ListenPauseReason.AccessLost
            offline -> ListenPauseReason.NetworkLost
            else -> ListenPauseReason.AccessLost
        }
        listenController?.takeIf {
            it.state.value.workId == workId && it.state.value.revisionId == revisionId
        }?.pauseForReason(listenReason, message)
        readerFetchState = current.copy(
            loading = false,
            loadingPage = null,
            failedPage = failedPage,
            error = message,
            challengeUrl = challengeUrl,
            offline = offline,
        )
    }

    private suspend fun runPartialPageFetch(
        client: LiteroticaApiClient,
        slug: String,
        workId: String,
        revisionId: Long,
        epoch: Long,
        generation: Long,
        startPage: Int,
        targetPage: Int?,
    ) {
        var pageNumber = startPage
        while (true) {
            val state = activeReaderFetchState(generation, workId, revisionId, epoch) ?: return
            if (!state.loading) return
            if (pageNumber !in 1..state.pagesTotal) return
            val res = fetchStoryPage(client, slug, pageNumber)
            val currentState = activeReaderFetchState(generation, workId, revisionId, epoch) ?: return
            val currentReader = reader ?: return
            when (res) {
                is LiveResult.Ok -> {
                    val page = res.value
                    val problem = validateFetchedPage(slug, pageNumber, page)
                        ?: canAppendStoryPage(
                            revisionId = revisionId,
                            currentRevisionId = currentReader.manifest.revisionId,
                            isPartial = currentReader.manifest.partial,
                            isDownloaded = false,
                            expectedPage = pageNumber,
                            pagesTotal = currentState.pagesTotal,
                            responsePage = pageNumber,
                            responsePagesCount = page.pagesCount,
                            responseParagraphs = page.paragraphs,
                            responseReturnedPosition = page.returnedPosition,
                        )
                    if (problem != null) {
                        markPartialFetchFailed(
                            generation,
                            epoch,
                            workId,
                            revisionId,
                            pageNumber,
                            problem,
                        )
                        return
                    }
                    val appended = runCatching {
                        withContext(Dispatchers.IO) {
                            repo.appendLivePage(workId, revisionId, pageNumber, page.paragraphs)
                        }
                    }.getOrElse { error ->
                        markPartialFetchFailed(
                            generation,
                            epoch,
                            workId,
                            revisionId,
                            pageNumber,
                            error.message ?: "Could not save page $pageNumber.",
                        )
                        return
                    }
                    activeReaderFetchState(generation, workId, revisionId, epoch) ?: return
                    val updatedReader = reader
                    if (updatedReader != null && updatedReader.epoch == epoch &&
                        updatedReader.work.id == workId &&
                        updatedReader.manifest.revisionId == revisionId
                    ) {
                        val targetChapter = targetPage?.let { target ->
                            appended.manifest.chapters.firstOrNull {
                                it.index == (target - 1).toLong()
                            }
                        }
                        val reachedTarget = targetPage != null &&
                            appended.manifest.pagesDone >= targetPage &&
                            targetChapter != null
                        val mergedBlocks = mergeAppendedBlocks(updatedReader.blocks, appended.blocks)
                        reader = if (reachedTarget && targetChapter != null) {
                            updatedReader.copy(
                                manifest = appended.manifest,
                                blocks = mergedBlocks,
                                selectedOrdinal = targetChapter.firstOrdinal,
                                selectedOffset = 0L,
                                focusOrdinal = targetChapter.firstOrdinal,
                                restored = null,
                                restoredAnchor = null,
                                message = null,
                                passivePosition = null,
                                hasExplicitSelection = true,
                                passiveSinceSelection = false,
                                selectionGeneration = updatedReader.selectionGeneration + 1,
                            )
                        } else {
                            updatedReader.copy(
                                manifest = appended.manifest,
                                blocks = mergedBlocks,
                            )
                        }
                    }
                    listenController?.updateDocumentBlocks(workId, revisionId, appended.manifest, appended.blocks)
                    refreshWorkAfterAppend(workId)
                    val afterRefresh = activeReaderFetchState(generation, workId, revisionId, epoch) ?: return
                    val completeNow = !isPartialPageRevision(
                        appended.manifest.partial,
                        appended.manifest.pagesDone,
                        appended.manifest.pagesTotal,
                    )
                    val reachedTarget = targetPage != null &&
                        appended.manifest.pagesDone >= targetPage
                    if (completeNow) {
                        readerFetchState = null
                        return
                    }
                    val nextPage = nextPageToFetch(
                        appended.manifest.pagesDone,
                        afterRefresh.pagesTotal,
                    )
                    if (targetPage != null && nextPage != null && nextPage <= targetPage) {
                        pageNumber = nextPage
                        readerFetchState = afterRefresh.copy(
                            pagesLoaded = appended.manifest.pagesDone,
                            loading = true,
                            loadingPage = nextPage,
                            targetPage = targetPage,
                            failedPage = null,
                            error = null,
                            challengeUrl = null,
                            offline = false,
                        )
                        continue
                    }
                    readerFetchState = afterRefresh.copy(
                        pagesLoaded = appended.manifest.pagesDone,
                        loading = false,
                        loadingPage = null,
                        targetPage = if (reachedTarget) null else targetPage,
                        failedPage = null,
                        error = null,
                        challengeUrl = null,
                        offline = false,
                    )
                    return
                }
                is LiveResult.ChallengeRequired -> {
                    markPartialFetchFailed(
                        generation,
                        epoch,
                        workId,
                        revisionId,
                        pageNumber,
                        res.message,
                        challengeUrl = res.verifyUrl,
                    )
                    return
                }
                is LiveResult.Offline -> {
                    markPartialFetchFailed(
                        generation,
                        epoch,
                        workId,
                        revisionId,
                        pageNumber,
                        res.message,
                        offline = true,
                    )
                    return
                }
                is LiveResult.Unauthorized -> {
                    markPartialFetchFailed(generation, epoch, workId, revisionId, pageNumber, res.message)
                    return
                }
                is LiveResult.RateLimited -> {
                    markPartialFetchFailed(generation, epoch, workId, revisionId, pageNumber, res.message)
                    return
                }
                is LiveResult.NotFound -> {
                    markPartialFetchFailed(generation, epoch, workId, revisionId, pageNumber, res.message)
                    return
                }
                is LiveResult.Unavailable -> {
                    markPartialFetchFailed(generation, epoch, workId, revisionId, pageNumber, res.message)
                    return
                }
            }
        }
    }

    fun select(ordinal: Long, offset: Long) {
        val current = reader ?: return
        suspendListenFollow()
        reader = current.copy(
            selectedOrdinal = ordinal,
            selectedOffset = offset,
            hasExplicitSelection = true,
            passiveSinceSelection = false,
            selectionGeneration = current.selectionGeneration + 1,
        )
        noteReaderActivity()
    }

    /**
     * Persist passive prose progress only for the reader/revision that produced
     * the viewport sample. The Rust anchor API rejects missing revisions and
     * out-of-range ordinals/offsets; keep those failures from replacing a valid
     * last position.
     */
    fun saveProsePosition(
        workId: String,
        revisionId: Long,
        epoch: Long,
        ordinal: Long,
        offset: Long,
        capturedSelectionGeneration: Long = -1L,
    ): Boolean {
        if (!maySaveProsePosition(workId, revisionId, epoch, reader?.work?.id ?: workId,
                reader?.manifest?.revisionId ?: revisionId, reader?.epoch ?: readerEpoch,
                reader?.work?.contentType ?: "prose") || readerEpoch != epoch) return false
        val currentSelectionGeneration = reader?.selectionGeneration ?: lastClosedSelectionGeneration
        if (capturedSelectionGeneration >= 0L &&
            !proseCandidateIsCurrent(capturedSelectionGeneration, currentSelectionGeneration)
        ) return false
        return try {
            val anchor = repo.anchorForBlock(revisionId, ordinal, offset) ?: return false
            if (anchor.revisionId != revisionId || anchor.ordinal != ordinal) return false
            val latest = reader
            if (readerEpoch != epoch || latest?.let {
                    !maySaveProsePosition(workId, revisionId, epoch, it.work.id, it.manifest.revisionId, it.epoch, it.work.contentType)
                } == true) return false
            repo.savePosition(workId, anchor)
            runCatching { repo.getReadingState(workId) }.getOrNull()?.let { row ->
                readingStates = readingStates + (workId to row)
            }
            if (readerEpoch == epoch && (capturedSelectionGeneration < 0L ||
                    proseCandidateIsCurrent(
                        capturedSelectionGeneration,
                        reader?.selectionGeneration ?: lastClosedSelectionGeneration,
                    ))
            ) {
                reader = reader?.takeIf { it.epoch == epoch }?.copy(
                    passivePosition = ReaderPositionTarget(ordinal, anchor.utf16Offset),
                    passiveSinceSelection = true,
                )
            }
            if (readerEpoch == epoch) clearReaderProgressFailure()
            noteReaderActivity()
            true
        } catch (failure: Exception) {
            if (!isRecoverableReaderFailure(failure)) throw failure
            if (readerEpoch == epoch) showReaderPersistenceFailure(ReaderPersistenceFailure.Progress)
            false
        }
    }

    private fun showReaderPersistenceFailure(failure: ReaderPersistenceFailure) {
        val current = reader ?: return
        readerPersistenceNotice(failure, current.message)?.let { notice ->
            reader = current.copy(message = notice)
        }
    }

    private fun clearReaderProgressFailure() {
        val current = reader ?: return
        if (current.message == ReaderPersistenceFailure.Progress.message) {
            reader = current.copy(message = null)
        }
    }

    suspend fun bookmark(note: String? = null) {
        val current = reader ?: return
        val candidate = bookmarkAnchor(
            explicitSelection = current.hasExplicitSelection,
            selectedOrdinal = current.selectedOrdinal,
            selectedOffset = current.selectedOffset,
            passiveOrdinal = current.passivePosition?.ordinal,
            passiveOffset = current.passivePosition?.utf16Offset ?: 0L,
            blockCount = current.manifest.blockCount,
            passiveIsNewer = current.passiveSinceSelection,
        )
        if (candidate == null) {
            showBookmarkFeedback(current, bookmarkUnavailableMessage())
            return
        }
        val tap = BookmarkTap(
            workId = current.work.id,
            revisionId = current.manifest.revisionId,
            ordinal = candidate.ordinal,
            utf16Offset = candidate.utf16Offset,
        )
        val nowMs = System.currentTimeMillis()
        if (isAccidentalDuplicateBookmark(lastBookmarkTap, lastBookmarkTapAtMs, tap, nowMs)) {
            showBookmarkFeedback(current, bookmarkAlreadySavedMessage())
            return
        }
        val anchor = runCatching {
            repo.anchorForBlock(current.manifest.revisionId, candidate.ordinal, candidate.utf16Offset)
        }.getOrNull()
        if (anchor == null) {
            showBookmarkFeedback(current, bookmarkUnavailableMessage())
            return
        }
        val existing = runCatching { repo.listBookmarks(current.work.id) }.getOrNull().orEmpty()
        if (existing.any { bookmark ->
                isSameBookmarkPosition(
                    tap,
                    BookmarkTap(current.work.id, bookmark.anchor.revisionId, bookmark.anchor.ordinal, bookmark.anchor.utf16Offset),
                )
            }
        ) {
            showBookmarkFeedback(current, bookmarkAlreadySavedMessage())
            return
        }
        val saved = runCatching { repo.addBookmark(current.work.id, anchor, note) }.isSuccess
        if (!saved) {
            showBookmarkFeedback(current, bookmarkSaveFailedMessage())
            return
        }
        lastBookmarkTap = tap
        lastBookmarkTapAtMs = nowMs
        // Feedback only: never move restored/focus/passive state or it would
        // look like an auto-resume jump.
        showBookmarkFeedback(current, bookmarkSavedMessage(candidate.ordinal))
    }

    private fun showBookmarkFeedback(current: ReaderState, message: String) {
        bookmarkFeedback = BookmarkFeedback(current.work.id, message)
    }

    fun closeReader() {
        invalidateReaderOpen()
        cancelReaderPageFetch()
        stopListeningForContentChange()
        finishReaderInsightSession()
        reader?.work?.id?.let { workId ->
            runCatching { repo.getReadingState(workId) }.getOrNull()?.let { row ->
                readingStates = readingStates + (workId to row)
            }
        }
        lastClosedSelectionGeneration = reader?.selectionGeneration ?: lastClosedSelectionGeneration
        reader = null
        bookmarkFeedback = null
        tab = readerFrom
    }
    /** Loads chapters, progress and bookmarks for the Contents screen. */
    suspend fun openContents(work: Work, startTab: Int = 0) {
        val manifest = repo.openReader(work.id) ?: return
        val stored = repo.getPosition(work.id)
        val located = stored?.let { repo.locate(work.id, it) }
        val bookmarks = repo.listBookmarks(work.id)
        val partialIncomplete = isPartialPageRevision(manifest.partial, manifest.pagesDone, manifest.pagesTotal)
        readerTimeline = buildReaderTimeline(
            workId = work.id,
            revisionId = manifest.revisionId,
            chapters = manifest.chapters,
            loadedBlocks = manifest.blockCount,
            bookmarks = bookmarks,
            currentOrdinal = located?.ordinal ?: stored?.ordinal,
            currentOffset = located?.offset ?: stored?.utf16Offset ?: 0L,
            totalBlocks = manifest.blockCount.takeIf { it > 0L && !partialIncomplete },
            totalChapters = manifest.chapters.size.takeIf { it > 0 && !partialIncomplete },
            partial = manifest.partial,
            pagesLoaded = manifest.pagesDone,
            pagesTotal = manifest.pagesTotal,
        )
        reloadReaderJumps(work.id, manifest.revisionId, manifest.blockCount)
        refreshCurrentHighlights(work.id)
        val chapters = manifest.chapters.map { chapter ->
            val state = chapterState(located?.ordinal, chapter.firstOrdinal, chapter.blockCount)
            val percent = chapterPercent(
                state = state,
                positionOrdinal = located?.ordinal,
                offset = located?.offset ?: 0L,
                blockLength = located?.blockLength ?: 0L,
                firstOrdinal = chapter.firstOrdinal,
                blockCount = chapter.blockCount,
            )
            ChapterProgress(
                index = chapter.index,
                title = chapter.title,
                firstOrdinal = chapter.firstOrdinal,
                blockCount = chapter.blockCount,
                state = state.name.lowercase(),
                percent = percent,
            )
        }
        contents = ContentsState(
            work = work,
            chapters = chapters,
            bookmarks = bookmarks,
            anchorOrdinal = located?.ordinal,
            partial = manifest.partial,
            pagesLoaded = manifest.pagesDone,
            pagesTotal = manifest.pagesTotal,
        )
        contentsTab = startTab
        readerFrom = readerReturnRoute(tab, readerFrom)
        tab = Route.Contents
    }

    suspend fun openChapter(work: Work, chapterIndex: Long) {
        val chapter = contents?.chapters?.firstOrNull { it.index == chapterIndex } ?: return
        recordReaderJumpFor(work.id, "contents", chapter.title)
        openReader(work, chapter.firstOrdinal, 0L)
    }

    suspend fun openBookmark(bookmark: Bookmark) {
        val work = repo.openWork(bookmark.workId) ?: return
        recordReaderJumpFor(bookmark.workId, "bookmark", bookmark.note?.takeIf { it.isNotBlank() })
        val target = repo.locate(work.id, bookmark.anchor)
        openReader(work, target.ordinal, target.offset)
        reader = reader?.copy(message = when (target.resolution) {
            "exact" -> "Opened your bookmark."
            "moved" -> "Opened your bookmark in its new position."
            "clamped" -> "Opened the closest surviving position."
            else -> "Your bookmark is no longer in this revision."
        })
    }

    suspend fun deleteBookmark(bookmark: Bookmark) {
        repo.deleteBookmark(bookmark.id)
        refreshBookmarksAfterChange(bookmark.workId)
    }

    suspend fun setBookmarkNote(bookmark: Bookmark, note: String?) {
        repo.updateBookmark(bookmark.id, note)
        refreshBookmarksAfterChange(bookmark.workId)
    }

    private suspend fun refreshBookmarksAfterChange(workId: String) {
        val currentContents = contents?.takeIf { it.work.id == workId }
        val currentTimeline = readerTimeline?.takeIf { it.workId == workId }
        if (currentContents == null && currentTimeline == null) return
        val updatedBookmarks = repo.listBookmarks(workId)
        if (currentContents != null) {
            contents = currentContents.copy(bookmarks = updatedBookmarks)
        }
        if (currentTimeline != null) {
            val manifest = runCatching { repo.openReader(workId) }.getOrNull()
            if (manifest == null) {
                readerTimeline = null
            } else {
                val stored = repo.getPosition(workId)
                val located = stored?.let { repo.locate(workId, it) }
                val partialIncomplete = isPartialPageRevision(manifest.partial, manifest.pagesDone, manifest.pagesTotal)
                readerTimeline = buildReaderTimeline(
                    workId = workId,
                    revisionId = manifest.revisionId,
                    chapters = manifest.chapters,
                    loadedBlocks = manifest.blockCount,
                    bookmarks = updatedBookmarks,
                    currentOrdinal = located?.ordinal ?: stored?.ordinal,
                    currentOffset = located?.offset ?: stored?.utf16Offset ?: 0L,
                    totalBlocks = manifest.blockCount.takeIf { it > 0L && !partialIncomplete },
                    totalChapters = manifest.chapters.size.takeIf { it > 0 && !partialIncomplete },
                    partial = manifest.partial,
                    pagesLoaded = manifest.pagesDone,
                    pagesTotal = manifest.pagesTotal,
                )
            }
        }
    }

    val findStateCoverageKey: String get() = findState.coverageKey

    val findCoverageKey: String
        get() {
            val manifest = reader?.takeIf { it.work.id == findWork?.id }?.manifest
            return com.litapp.core.findCoverageKey(
                pagesDone = manifest?.pagesDone ?: 0,
                pagesTotal = manifest?.pagesTotal ?: 0,
                blockCount = manifest?.blockCount ?: 0L,
            )
        }

    fun openFind(work: Work) {
        val revisionId = reader?.takeIf { it.work.id == work.id }?.manifest?.revisionId
            ?: runCatching { repo.openReader(work.id)?.revisionId }.getOrNull()
            ?: findState.takeIf { it.workId == work.id }?.revisionId
            ?: 0L
        findWork = work
        val manifest = reader?.takeIf { it.work.id == work.id }?.manifest
        val coverageKey = findCoverageKey(
            pagesDone = manifest?.pagesDone ?: 0,
            pagesTotal = manifest?.pagesTotal ?: 0,
            blockCount = manifest?.blockCount ?: 0L,
        )
        findState = findStateFor(findState, work.id, revisionId, coverageKey)
        readerFrom = readerReturnRoute(tab, readerFrom)
        tab = Route.Find
    }

    fun updateFindQuery(query: String) {
        findState = findState.withQuery(query)
    }

    fun saveFindListPosition(index: Int, offset: Int) {
        findState = findState.saveListPosition(index, offset)
    }

    fun nextFindMatchIndex(): Int = findState.nextMatchIndex()

    fun previousFindMatchIndex(): Int = findState.previousMatchIndex()

    suspend fun searchInWork(query: String, force: Boolean = false) {
        val work = findWork ?: return
        val liveManifest = reader?.takeIf { it.work.id == work.id }?.manifest
        val liveRevision = liveManifest?.revisionId ?: findState.revisionId
        val coverageKey = findCoverageKey(
            pagesDone = liveManifest?.pagesDone ?: 0,
            pagesTotal = liveManifest?.pagesTotal ?: 0,
            blockCount = liveManifest?.blockCount ?: 0L,
        )
        val current = findStateFor(findState, work.id, liveRevision, coverageKey).withQuery(query)
        if (current != findState) findState = current
        if (findSearchSkippable(current.searchedQuery, query, current.searchFailed, force)) return
        val result = if (query.isBlank()) {
            Result.success(emptyList())
        } else {
            withContext(Dispatchers.IO) { runCatching { repo.searchLocal(work.id, query) } }
        }
        val after = findState
        val currentLiveManifest = reader?.takeIf { it.work.id == work.id }?.manifest
        val currentLiveRevision = currentLiveManifest?.revisionId ?: after.revisionId
        val currentCoverageKey = com.litapp.core.findCoverageKey(
            pagesDone = currentLiveManifest?.pagesDone ?: 0,
            pagesTotal = currentLiveManifest?.pagesTotal ?: 0,
            blockCount = currentLiveManifest?.blockCount ?: 0L,
        )
        if (!findResultIsCurrent(
                work.id,
                liveRevision,
                query,
                findWork?.id,
                after,
                currentLiveRevision,
                currentCoverageKey,
            )
        ) return
        if (result.isFailure) {
            findState = after.withSearchFailure(query)
            return
        }
        findState = after.withResults(query, result.getOrDefault(emptyList()))
    }

    suspend fun openSearchHit(hit: SearchHit) {
        val work = findWork ?: return
        val current = findState
        val index = current.hits.indexOf(hit)
        if (index >= 0) findState = current.select(index)
        val readerState = reader?.takeIf {
            it.work.id == work.id && it.manifest.revisionId == current.revisionId
        }
        val blockText = readerState?.let { r ->
            r.blocks.firstOrNull { it.ordinal == hit.ordinal }?.text
                ?: r.window?.let { window -> loadReaderBlock(window, hit.ordinal)?.text }
                ?: withContext(Dispatchers.IO) {
                    runCatching {
                        repo.readBlocks(r.manifest.revisionId, hit.ordinal, 1, 64 * 1024L).firstOrNull()?.text
                    }.getOrNull()
                }
        }
        val offset = blockText?.let { findMatchOffset(it, current.searchedQuery) } ?: 0L
        recordReaderJumpFor(work.id, "find", current.searchedQuery.takeIf { it.isNotBlank() })
        openReader(work, hit.ordinal, offset)
    }

    /** RC-02/FN-02: jumps to a timeline item after the UI confirms its preview. */
    suspend fun openTimelineTarget(
        workId: String,
        revisionId: Long,
        ordinal: Long,
        utf16Offset: Long,
        label: String?,
    ) {
        val work = repo.openWork(workId) ?: return
        if (reader?.manifest?.revisionId == revisionId) {
            recordReaderJumpFor(workId, "contents", label)
        }
        openReader(work, ordinal, utf16Offset)
    }

    suspend fun toggleSaved(work: Work) {
        repo.setSaved(work.id, !repo.isSaved(work.id))
        saved = repo.listWorks("saved")
    }

    /** Explicit saved target avoids double-flipping when a committed write's read-back fails. */
    suspend fun setSavedExplicit(work: Work, target: Boolean): SaveDestinationMutationResult {
        val written = try {
            repo.setSaved(work.id, target)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (!written) return SaveDestinationMutationResult.failed()
        saved = if (target) saved.filterNot { it.id == work.id } + work else saved.filterNot { it.id == work.id }
        return try {
            saved = repo.listWorks("saved")
            SaveDestinationMutationResult.Committed
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            SaveDestinationMutationResult.refreshFailed()
        }
    }

    fun isSaved(work: Work): Boolean = saved.any { it.id == work.id }

    suspend fun clearHistory() {
        repo.clearHistory()
        history = repo.listWorks("history")
        reloadReadingStates()
    }

    suspend fun refreshStorageStats() {
        storageStats = repo.storageStats()
    }

    suspend fun exportLocalMetadataBackup(): BackupExportResult = withContext(Dispatchers.IO) {
        repo.exportLocalMetadataBackup()
    }

    suspend fun previewLocalMetadataRestore(backupJson: String): RestorePreview = withContext(Dispatchers.IO) {
        repo.previewLocalMetadataRestore(backupJson)
    }

    suspend fun restoreLocalMetadataBackup(backupJson: String): RestoreSummary {
        val summary = withContext(NonCancellable + Dispatchers.IO) {
            repo.restoreLocalMetadataBackup(backupJson)
        }
        withContext(NonCancellable) {
            backupRestorePreviousSelectedList = selectedList
            invalidateStaleBackupState()
            refreshBackupRestoreState()
        }
        return summary
    }

    /** Retry only the post-restore view refresh; the restore transaction is never re-applied. */
    suspend fun retryBackupRestoreRefresh(): Boolean {
        if (backupOperationBusy) return backupRestoreRefreshFailed
        backupOperationBusy = true
        return try {
            withContext(NonCancellable) { refreshBackupRestoreState() }
        } finally {
            backupOperationBusy = false
        }
    }

    private fun invalidateStaleBackupState() {
        invalidateReaderOpen()
        cancelReaderPageFetch()
        reader = null
        readerFetchState = null
        contents = null
        readerTimeline = null
        works = emptyList()
        saved = emptyList()
        history = emptyList()
        offline = emptyList()
        readingStates = emptyMap()
        storageStats = null
        listsRevision += 1
        selectedList = null
        listItems = emptyList()
        lists = emptyList()
        localListMemberWorkIds = emptySet()
    }

    private suspend fun refreshBackupRestoreState(): Boolean {
        val outcome = loadBackupRestoreRefresh(
            previousSelectedList = backupRestorePreviousSelectedList,
            readWorks = { withContext(Dispatchers.IO) { repo.listWorks("all") } },
            readSaved = { withContext(Dispatchers.IO) { repo.listWorks("saved") } },
            readHistory = { withContext(Dispatchers.IO) { repo.listWorks("history") } },
            readOffline = { withContext(Dispatchers.IO) { repo.listWorks("offline") } },
            readLists = { withContext(Dispatchers.IO) { repo.lists() } },
            readListItems = { listId -> withContext(Dispatchers.IO) { repo.listItems(listId) } },
            readMemberWorkIds = { lists ->
                withContext(Dispatchers.IO) {
                    lists.flatMap { list -> repo.listItems(list.id).map { it.id } }.toSet()
                }
            },
            readStorageStats = { withContext(Dispatchers.IO) { repo.storageStats() } },
            reloadReadingStates = {
                readingStates = withContext(Dispatchers.IO) { repo.listReadingStates() }
                    .associateBy { it.workId }
            },
        )
        return when (outcome) {
            is BackupRestoreRefreshOutcome.Refreshed -> {
                val data = outcome.data
                works = data.works
                saved = data.saved
                history = data.history
                offline = data.offline
                lists = data.lists
                listsRevision += 1
                localListMemberWorkIds = data.localListMemberWorkIds
                selectedList = data.selectedList
                listItems = data.listItems
                storageStats = data.storageStats
                selected = selected?.let { current -> data.works.firstOrNull { it.id == current.id } ?: current }
                backupRestoreRefreshFailed = false
                backupRestorePreviousSelectedList = null
                true
            }
            BackupRestoreRefreshOutcome.Failed -> {
                backupRestoreRefreshFailed = true
                false
            }
        }
    }

    /**
     * True only when the work has a real site identity. Seeded demo works never
     * do, so a public action is never offered for them.
     */
    fun hasSiteIdentity(work: Work): Boolean =
        work.id.startsWith("lit:") || !work.coverKey.startsWith("work:")

    /** Shared story action policy context so public and member surfaces use one rule set. */
    internal fun storyActionStatesFor(submission: LiveSubmission? = null, work: Work? = null): StoryActionStates {
        val liveSub = submission ?: work?.let { liveSubmissions[it.id] }
        val targetWork = work
            ?: liveSub?.let { sub -> works.firstOrNull { it.id == sub.workId } ?: sub.toWork() }
        val workId = targetWork?.id
        val partial = workId != null && isPartialWork(workId)
        val hasLocalText = targetWork != null && targetWork.blockCount > 0L
        val downloaded = workId != null && workId in downloadedIds
        val allowDownload = downloadEligibilityFor(liveSub?.downloadPermission ?: DownloadPermission.Unknown)
        val identity = targetWork != null && hasSiteIdentity(targetWork)
        val offline = networkStatus() == DownloadConnection.Offline
        val deferred = targetWork?.isDeferredMedia() ?: (liveSub?.type.equals("audio", ignoreCase = true))
        val context = StoryActionContext(
            hasPublicIdentity = identity,
            hasLocalText = hasLocalText,
            localPartialIncomplete = partial,
            isDownloaded = downloaded,
            allowDownload = allowDownload,
            canDownloadNow = apiClient != null && !offline && identity,
            offline = offline,
            hasAuthorId = (liveSub?.authorId ?: 0) > 0,
            hasSeries = liveSub?.series != null,
            isDeferredMedia = deferred,
            canManageOnWebsite = identity,
            inReadingQueue = workId != null && isInReadingQueue(workId),
            inDeviceList = workId != null && workId in localListMemberWorkIds,
        )
        return StoryActionPolicy.states(context)
    }

    /** Real row-open handler for public Search/Browse/member rows: enforces the shared action policy. */
    suspend fun openStoryFromSubmission(submission: LiveSubmission, cacheBeforeFetch: Boolean = true) {
        val work = works.firstOrNull { it.id == submission.workId } ?: submission.toWork()
        val states = storyActionStatesFor(submission, work)
        when {
            states.read.enabled -> openLiveSubmission(submission, cacheBeforeFetch)
            states.details.enabled -> openLiveDetails(submission)
        }
    }

    /** Real row-open handler for stored/local or search result work: enforces the shared policy. */
    suspend fun openStoryFromWork(work: Work) {
        if (work.id in litxdbWorkIds && liveSubmissions[work.id] == null) {
            val slug = work.id.removePrefix("lit:")
            if (slug.isNotBlank()) {
                openSharedStorySlug(slug)
                return
            }
        }
        val submission = liveSubmissions[work.id]
        val states = storyActionStatesFor(submission, work)
        when {
            !states.read.enabled && states.details.enabled -> openDetails(work)
            states.read.enabled && work.blockCount > 0L -> openReader(work)
            states.read.enabled && submission != null -> openLiveSubmission(submission)
            else -> openDetails(work)
        }
    }

}

