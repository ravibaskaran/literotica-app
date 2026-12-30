package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.listen.DefaultListenSourcePolicy
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.ListenConsentState
import com.litapp.listen.ListenPlaybackStatus
import com.litapp.listen.ListenPreferenceEntry
import com.litapp.listen.ListenRouteCandidate
import com.litapp.listen.ListenSourcePolicy
import com.litapp.listen.ListenTimerOption
import com.litapp.listen.SourceNarrativeDecision
import com.litapp.listen.SpeechAvailabilityIssue
import com.litapp.listen.SpeechEngineInstall
import com.litapp.listen.SpeechEngineState
import com.litapp.listen.SpeechRoute
import com.litapp.listen.evaluateSourceNarrativePolicy
import com.litapp.listen.formatTimerRemaining
import com.litapp.listen.issueLabel
import com.litapp.listen.normalizeLocaleTag
import com.litapp.listen.routeAuthorizationIssue
import com.litapp.listen.routeKey
import com.litapp.listen.timerLabel
import com.litapp.listen.toRoute
import kotlin.math.abs

private val TIMER_CYCLE = listOf(
    ListenTimerOption.Off,
    ListenTimerOption.Minutes5,
    ListenTimerOption.Minutes10,
    ListenTimerOption.Minutes15,
    ListenTimerOption.Minutes30,
    ListenTimerOption.Minutes45,
    ListenTimerOption.Minutes60,
    ListenTimerOption.EndOfParagraph,
    ListenTimerOption.EndOfPage,
    ListenTimerOption.EndOfChapter,
)

internal const val LISTEN_ELIGIBILITY_EXPLANATION =
    "Stories use a downloaded Google voice. Other voices can only play a sample."

internal const val LISTEN_PREVIEW_ONLY_DETAIL =
    "Sample only: this voice can play a short sample, not story text."

internal const val LISTEN_PROVIDER_NOT_DEFAULT_DETAIL =
    "Sample only: set Google as your default speech engine to read stories aloud."

internal const val LISTEN_INSTALL_GOOGLE_STEPS =
    "Install or enable Google Speech Recognition & Synthesis in Android Settings > Apps, then tap Refresh engines. LitApp doesn't install or change speech engines automatically."

internal const val LISTEN_STEP_SYSTEM_DEFAULT =
    "Open Android Settings > System > Languages & input > Text-to-speech output (wording varies by device), choose Google as the preferred engine, then tap Refresh engines."

internal const val LISTEN_VOICE_DATA_STEPS =
    "Open Android Settings > System > Languages & input > Text-to-speech output > Google speech synthesis > Install voice data, download this language, then tap Refresh engines."

internal const val LISTEN_NOTIFICATION_SETTINGS_MESSAGE =
    "Narration needs LitApp notifications. Open Android Settings > Apps > LitApp > Notifications, turn on notifications and allow the Narration channel, then tap Play again. Keeping the app open does not bypass this check."

internal data class ListenRouteEligibility(
    val canNarrate: Boolean,
    val narratableIfEnabled: Boolean,
    val previewOnly: Boolean,
    val canPrefer: Boolean,
    val canToggleEnabled: Boolean,
    val canReorder: Boolean,
    val statusLabel: String,
    val detail: String?,
)

internal data class ListenVoiceOrderControls(
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
    val canMakePreferred: Boolean,
    val isPreferred: Boolean,
)

// Preferred means first in the ordered voice list; boundary moves are withheld as no-ops.
internal fun listenVoiceOrderControls(
    entries: List<ListenPreferenceEntry>,
    index: Int,
    eligibility: ListenRouteEligibility,
): ListenVoiceOrderControls {
    val inRange = index in entries.indices
    val isFirst = inRange && index == 0
    return ListenVoiceOrderControls(
        canMoveUp = eligibility.canReorder && inRange && index > 0,
        canMoveDown = eligibility.canReorder && inRange && index < entries.lastIndex,
        canMakePreferred = eligibility.canPrefer && inRange && !isFirst,
        isPreferred = eligibility.canPrefer && isFirst,
    )
}

internal fun listenRouteEligibility(
    route: SpeechRoute,
    candidate: ListenRouteCandidate?,
    consent: ListenConsentState,
    sourcePolicy: ListenSourcePolicy = DefaultListenSourcePolicy,
): ListenRouteEligibility {
    val sourcePreviewOnly = evaluateSourceNarrativePolicy(sourcePolicy, route) != SourceNarrativeDecision.Allowed
    val authIssue = routeAuthorizationIssue(route, consent)
    val availability = candidate?.availability
    val providerNotDefault = availability == SpeechAvailabilityIssue.ProviderNotDefault
    val previewOnly = sourcePreviewOnly || providerNotDefault
    val canNarrate = !sourcePreviewOnly &&
        candidate != null &&
        candidate.enabled &&
        candidate.authorized &&
        availability == null
    val narratableIfEnabled = !sourcePreviewOnly &&
        candidate != null &&
        candidate.authorized &&
        (availability == null || availability == SpeechAvailabilityIssue.Disabled)
    val statusLabel = when {
        canNarrate -> "Narrates stories"
        previewOnly -> "Sample only"
        else -> authIssue?.let { issueLabel(it) } ?: availability?.let { issueLabel(it) } ?: "Voice unavailable"
    }
    val detail = when {
        canNarrate -> null
        sourcePreviewOnly -> if (authIssue == null) {
            LISTEN_PREVIEW_ONLY_DETAIL
        } else {
            "$LISTEN_PREVIEW_ONLY_DETAIL ${listenIssueDetail(authIssue)}"
        }
        providerNotDefault -> LISTEN_PROVIDER_NOT_DEFAULT_DETAIL
        else -> listenIssueDetail(authIssue ?: availability)
    }
    return ListenRouteEligibility(
        canNarrate = canNarrate,
        narratableIfEnabled = narratableIfEnabled,
        previewOnly = previewOnly,
        canPrefer = canNarrate,
        canToggleEnabled = narratableIfEnabled,
        canReorder = canNarrate,
        statusLabel = statusLabel,
        detail = detail,
    )
}

private fun listenIssueDetail(issue: SpeechAvailabilityIssue?): String? = when (issue) {
    null -> null
    SpeechAvailabilityIssue.EngineAbsent ->
        "Install or enable this speech engine in Android Settings > Apps, then tap Refresh engines. LitApp doesn't install speech engines automatically."
    SpeechAvailabilityIssue.InitFailure ->
        "The speech engine could not start. Tap Refresh engines or check Android text-to-speech settings."
    SpeechAvailabilityIssue.UnsupportedLanguage ->
        "The installed speech engine does not support this story language."
    SpeechAvailabilityIssue.MissingData -> LISTEN_VOICE_DATA_STEPS
    SpeechAvailabilityIssue.Offline ->
        "This online voice needs a network connection; the sample is unavailable offline."
    SpeechAvailabilityIssue.MissingVoice ->
        "This voice isn't available for the story language."
    SpeechAvailabilityIssue.NotApproved ->
        "Approve this engine under Voice access & privacy."
    SpeechAvailabilityIssue.NetworkNotApproved ->
        "Online voices need separate permission under Voice access & privacy."
    SpeechAvailabilityIssue.LocalOnlyExcluded ->
        "Local voices only is on, so online voices are excluded."
    SpeechAvailabilityIssue.Disabled ->
        "This voice is turned off in Manage saved voices. Enable it to use it for narration."
    SpeechAvailabilityIssue.ProviderNotDefault -> LISTEN_PROVIDER_NOT_DEFAULT_DETAIL
}

internal fun listenCanAddNarrativeRoute(
    route: SpeechRoute,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    sourcePolicy: ListenSourcePolicy = DefaultListenSourcePolicy,
): Boolean {
    if (evaluateSourceNarrativePolicy(sourcePolicy, route) != SourceNarrativeDecision.Allowed) return false
    val engine = engines.firstOrNull { it.enginePackage == route.enginePackage } ?: return false
    if (engine.state != SpeechEngineState.Ready || !engine.isSystemDefault) return false
    if (routeAuthorizationIssue(route, consent) != null) return false
    return engine.voices.any { routeKey(it.toRoute()) == routeKey(route) }
}

internal fun listenEngineDetail(
    engine: SpeechEngineInstall,
    localeTag: String,
    consent: ListenConsentState,
): String? {
    if (engine.enginePackage != GOOGLE_TTS_PACKAGE) {
        return when (engine.state) {
            SpeechEngineState.Ready ->
                "Sample only: this engine can't narrate stories."
            SpeechEngineState.Absent -> "This external engine is not installed."
            SpeechEngineState.InitFailure -> "This external engine could not start. Tap Refresh engines."
            SpeechEngineState.UnsupportedLanguage -> "This external engine does not support this language."
            SpeechEngineState.MissingData -> "This external engine is missing voice data."
        }
    }
    return when (engine.state) {
        SpeechEngineState.Absent -> LISTEN_INSTALL_GOOGLE_STEPS
        SpeechEngineState.InitFailure ->
            "Google speech synthesis could not start. Tap Refresh engines or check Android text-to-speech settings."
        SpeechEngineState.UnsupportedLanguage ->
            "Google speech synthesis does not support ${normalizeLocaleTag(localeTag).ifBlank { "this language" }}."
        SpeechEngineState.MissingData -> LISTEN_VOICE_DATA_STEPS
        SpeechEngineState.Ready -> when {
            !engine.isSystemDefault ->
                "$LISTEN_PROVIDER_NOT_DEFAULT_DETAIL $LISTEN_STEP_SYSTEM_DEFAULT"
            GOOGLE_TTS_PACKAGE !in consent.approvedEngines ->
                "Approve Google speech engine under Voice access & privacy to allow local story narration."
            else -> null
        }
    }
}

internal fun listenDisplayMessage(message: String?): String? {
    if (message == null) return null
    val notificationsDisabled = message.contains("Notifications are off", ignoreCase = true) ||
        message.contains("Enable notifications", ignoreCase = true)
    return when {
        notificationsDisabled -> LISTEN_NOTIFICATION_SETTINGS_MESSAGE
        message.contains("neutral voice preview", ignoreCase = true) -> LISTEN_PREVIEW_ONLY_DETAIL
        else -> message
    }
}

internal fun listenNeedsConsentSaveRetry(message: String?): Boolean {
    val text = message ?: return false
    if (text.contains("retry saving", ignoreCase = true)) return true
    return text.contains("consent", ignoreCase = true) &&
        (text.contains("couldn't be saved", ignoreCase = true) ||
            text.contains("revocation couldn't be saved", ignoreCase = true))
}

// Consent save failures stay visible until the controller clears consentSaveError or a retry succeeds.
internal fun listenVisiblePreviewMessage(
    previewMessage: String?,
    consentSaveError: String?,
): String? = consentSaveError?.takeIf { it.isNotBlank() }
    ?: previewMessage?.takeIf { it.isNotBlank() }

@Composable
internal fun ListenConsentDialog(
    palette: Palette,
    onGoogleOnline: () -> Unit,
    onLocalOnly: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Listen to this story?", color = palette.ink, style = AppType.storyTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Stories use a downloaded Google voice on this device. Other voices can only play a sample.",
                    color = palette.ink,
                    style = AppType.body,
                )
                Text(
                    "Online samples send sample text off this device. Local voices only disables online samples.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                Text(
                    "Narration starts only when you tap Play. You can change voices or revoke consent in Listening settings.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppButton(
                    label = "Use local Google voices",
                    onClick = onLocalOnly,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppButton(
                    label = "Allow Google online samples",
                    onClick = onGoogleOnline,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                    style = AppButtonStyle.Secondary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(LISTEN_CONSENT_NOT_NOW, color = palette.mut, fontSize = 15.sp)
            }
        },
    )
}

@Composable
internal fun ListenCompactBar(
    state: AppState,
    palette: Palette,
    readerPalette: ReaderPalette,
    modifier: Modifier = Modifier,
    onRequestNotificationPermission: () -> Unit = {},
    onRequestListen: (() -> Unit)? = null,
) {
    val listen = state.listenState
    if (listen.status == ListenPlaybackStatus.Idle &&
        listen.message == null &&
        listen.lastFallbackReason == null &&
        state.listenPreviewMessage == null
    ) return
    val readerWorkId = state.reader?.work?.id ?: return
    if (listen.workId != null && listen.workId != readerWorkId) return
    val navigationEnabled = listen.status != ListenPlaybackStatus.Completed &&
        listen.status != ListenPlaybackStatus.Gap &&
        (listen.segmentIndex != null || listen.confirmedSegmentIndex != null)
    val partial = state.reader?.manifest?.let {
        com.litapp.core.isPartialPageRevision(it.partial, it.pagesDone, it.pagesTotal)
    } == true
    val notice = listOfNotNull(
        listenVisiblePreviewMessage(state.listenPreviewMessage, state.listenConsentSaveError),
        listenDisplayMessage(listen.message),
        listen.lastFallbackReason?.takeIf { it.isNotBlank() && it != listen.message },
    ).distinct().joinToString(" ").ifBlank { null }
    ListenBottomPlayer(
        status = listen.status,
        pauseReason = listen.pauseReason,
        palette = palette,
        readerPalette = readerPalette,
        onPlayPause = {
            when {
                listen.status == ListenPlaybackStatus.Idle -> {
                    if (onRequestListen != null) {
                        onRequestListen()
                    } else {
                        onRequestNotificationPermission()
                        state.requestListenAtCurrentPassage()
                    }
                }
                listen.status == ListenPlaybackStatus.Exhausted ||
                    listen.status == ListenPlaybackStatus.Failed ||
                    listen.status == ListenPlaybackStatus.Gap -> state.retryListening()
                listen.isActive -> state.pauseListening()
                else -> state.resumeListening()
            }
        },
        onStop = state::stopListening,
        modifier = modifier,
        routeLabel = listenRouteLabel(listen.routeKey, state.listenEngines),
        notice = notice,
        playPauseEnabled = listen.status != ListenPlaybackStatus.Completed,
        showRetry = listen.status == ListenPlaybackStatus.Exhausted ||
            listen.status == ListenPlaybackStatus.Failed ||
            listen.status == ListenPlaybackStatus.Gap,
        canLoadNextPage = listen.status == ListenPlaybackStatus.Gap && partial,
        canPreviousSentence = navigationEnabled,
        canNextSentence = navigationEnabled,
        canPreviousParagraph = navigationEnabled,
        canNextParagraph = navigationEnabled,
        onPreviousParagraph = state::previousListenParagraph,
        onNextParagraph = state::nextListenParagraph,
        showReturnToNarration = state.listenFollowSuspended,
        speedLabel = "Speed ${formatRate(state.listenPreferences.rate)}",
        onSpeedClick = {
            val current = state.listenPreferences.rate
            val next = LISTEN_SPEED_PRESETS.firstOrNull { it > current + 0.01f } ?: LISTEN_SPEED_PRESETS.first()
            state.setListenRate(next)
        },
        timerLabel = timerLabel(state.listenTimer.option) +
            (state.listenTimerRemainingMs?.let { " ${formatTimerRemaining(it)}" } ?: ""),
        onTimerClick = {
            val current = state.listenTimer.option
            val index = TIMER_CYCLE.indexOf(current).coerceAtLeast(0)
            state.setListenTimer(TIMER_CYCLE[(index + 1) % TIMER_CYCLE.size])
        },
        onOpenVoiceSettings = { state.openListeningSettings() },
        onPreviousSentence = state::previousListenSentence,
        onNextSentence = state::nextListenSentence,
        onRetry = state::retryListening,
        onLoadNextPage = state::loadNextPartialPageForListening,
        onReturnToNarration = state::resumeListenFollow,
    )
}
@Composable
internal fun ListenSettingsScreen(state: AppState, palette: Palette) {
    val locale = state.listenLanguageTag()
    val consent = state.listenConsent
    val engines = state.listenEngines
    val preferences = state.listenPreferences
    val density = LocalDensityTokens.current
    var listenDiscoveryRequested by rememberSaveable { mutableStateOf(false) }
    var consentDismissed by rememberSaveable { mutableStateOf(false) }
    var timerExpanded by rememberSaveable { mutableStateOf(false) }
    var pitchExpanded by rememberSaveable { mutableStateOf(false) }
    var voiceAccessExpanded by rememberSaveable { mutableStateOf(false) }
    var voiceSetupExpanded by rememberSaveable { mutableStateOf(false) }
    var localFeedback by remember { mutableStateOf<String?>(null) }
    val openVoicePicker: () -> Unit = {
        localFeedback = null
        state.openListenVoicePicker()
    }

    LaunchedEffect(Unit) {
        state.refreshListenEnvironment()
        listenDiscoveryRequested = true
        state.discoverListenEngines()
    }
    LaunchedEffect(consent.approvedEngines) {
        if (GOOGLE_TTS_PACKAGE in consent.approvedEngines) localFeedback = null
    }
    DisposableEffect(Unit) {
        onDispose { state.cancelListenPreview() }
    }

    if (state.listenVoicePickerOpen) {
        ListenVoicePickerScreen(
            state = state,
            palette = palette,
            onClose = { message ->
                if (message != null) localFeedback = message
            },
        )
        return
    }

    val currentRoute = listenDisplayedNarratableRoute(
        localeTag = locale,
        engines = engines,
        consent = consent,
        preferences = preferences,
        liveRouteKey = listenLiveRouteKey(
            workId = state.listenState.workId,
            status = state.listenState.status,
            routeKey = state.listenState.routeKey,
        ),
    )
    val consentMessage = listenVisiblePreviewMessage(state.listenPreviewMessage, state.listenConsentSaveError)
    val previewNotice = listenDisplayMessage(consentMessage)
    val playbackNotice = listenDisplayMessage(state.listenState.message)
    val blocker = listenPrimaryBlocker(
        ListenBlockerInput(
            localeTag = locale,
            engines = engines,
            consent = consent,
            preferences = preferences,
            discovering = state.listenDiscovering,
            discoveryRequested = listenDiscoveryRequested,
            notificationsAllowed = state.listenNotificationsAllowed,
            audioOutput = state.listenAudioOutput,
            playbackStatus = state.listenState.status,
            pauseReason = state.listenState.pauseReason,
            playbackMessage = state.listenState.message,
            consentMessage = consentMessage,
            consentDismissed = consentDismissed,
        ),
    )
    val notices = listOfNotNull(
        localFeedback,
        previewNotice?.takeIf { it != blocker?.detail },
        playbackNotice?.takeIf { it != previewNotice && it != blocker?.detail },
        state.listenState.lastFallbackReason
            ?.takeIf { it.isNotBlank() && it != state.listenState.message && it != blocker?.detail },
    ).distinct()
    val peers = listenVoicePeers(locale, engines, preferences)
    val currentLabel = currentRoute?.let { listenVoiceLabel(it, peers) }
    val refreshEngines: () -> Unit = {
        state.refreshListenEnvironment()
        state.discoverListenEngines(force = true)
    }
    val handleBlockerAction: (ListenBlockerAction) -> Unit = { action ->
        when (action) {
            ListenBlockerAction.None -> Unit
            ListenBlockerAction.RefreshEngines -> refreshEngines()
            ListenBlockerAction.OpenVoicePicker -> openVoicePicker()
            ListenBlockerAction.AllowLocalGoogle -> {
                localFeedback = null
                consentDismissed = false
                state.dismissListenConsentPrompt()
                state.approveListenEngine(GOOGLE_TTS_PACKAGE)
                state.refreshListenEnvironment()
            }
            ListenBlockerAction.DismissConsent -> {
                consentDismissed = true
                state.dismissListenConsentPrompt()
                localFeedback = "Not now. Reading still works without speech."
            }
            ListenBlockerAction.RetryConsentSave -> {
                localFeedback = null
                state.retryPendingListenConsentSave()
            }
            ListenBlockerAction.RefreshEnvironment -> refreshEngines()
            ListenBlockerAction.RetryPlayback -> {
                state.retryListening()
                state.refreshListenEnvironment()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = density.gutter, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(density.sectionGap),
    ) {
        Text(
            "Listening",
            color = palette.ink,
            style = AppType.screenTitle,
            modifier = Modifier.semantics { heading() },
        )

        if (blocker != null) {
            ListenBlockerCard(
                blocker = blocker,
                palette = palette,
                onAction = handleBlockerAction,
            )
        } else if (currentRoute != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(15.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Voice ready",
                    color = palette.act,
                    style = AppType.supporting,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    currentLabel ?: listenLocaleDisplayName(currentRoute.localeTag),
                    color = palette.ink,
                    style = AppType.storyTitle,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(
                    listenProviderLocalityLabel(currentRoute),
                    color = palette.mut,
                    style = AppType.supporting,
                )
                ChoiceFlowRow {
                    AppButton(
                        label = "Change voice",
                        onClick = openVoicePicker,
                        palette = palette,
                        style = AppButtonStyle.Primary,
                    )
                    AppButton(
                        label = "Sample",
                        onClick = {
                            localFeedback = null
                            state.previewListenVoice(currentRoute)
                        },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                    )
                }
            }
        }

        if (notices.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                notices.forEach { notice ->
                    Text(
                        notice,
                        color = palette.act,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(density.gridGap)) {
            SectionHeading("Playback", palette)
            Text("Speed", color = palette.ink, style = AppType.control)
            ChoiceFlowRow(selectableGroup = true) {
                LISTEN_SPEED_PRESETS.forEach { preset ->
                    FlowChip(
                        label = "${formatRate(preset)}×",
                        selected = abs(preferences.rate - preset) < 0.01f,
                        palette = palette,
                        onClick = { state.setListenRate(preset) },
                        role = Role.RadioButton,
                        a11yLabel = "Speed ${formatRate(preset)} times",
                    )
                }
            }
            Text("Sleep timer", color = palette.ink, style = AppType.control)
            ChoiceFlowRow(selectableGroup = true) {
                listenTimerVisibleOptions(state.listenTimer.option, timerExpanded).forEach { option ->
                    FlowChip(
                        label = timerLabel(option),
                        selected = state.listenTimer.option == option,
                        palette = palette,
                        onClick = { state.setListenTimer(option) },
                        role = Role.RadioButton,
                        a11yLabel = "Sleep timer ${timerLabel(option)}",
                    )
                }
            }
            TextButton(
                onClick = { timerExpanded = !timerExpanded },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    listenTimerMoreLabel(timerExpanded),
                    color = palette.act,
                    style = AppType.control,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            listenTimerRemainingLabel(state.listenTimerRemainingMs)?.let { remaining ->
                Text(
                    remaining,
                    color = palette.mut,
                    style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                )
            }
            ChoiceFlowRow {
                FlowChip(
                    label = "Follow narration",
                    selected = preferences.follow,
                    palette = palette,
                    onClick = { state.setListenFollow(!preferences.follow) },
                    role = Role.Checkbox,
                    a11yLabel = "Follow narration",
                )
                FlowChip(
                    label = "Headphones only",
                    selected = preferences.headphonesOnly,
                    palette = palette,
                    onClick = { state.setListenHeadphonesOnly(!preferences.headphonesOnly) },
                    role = Role.Checkbox,
                    a11yLabel = "Headphones only",
                )
            }
            listenHeadphoneUncertaintyNote(preferences.headphonesOnly)?.let { note ->
                Text(
                    note,
                    color = palette.mut,
                    style = AppType.supporting,
                )
            }
        }

        ListenDisclosureRow(
            title = "Pitch",
            summary = listenPitchLabel(preferences.pitch),
            expanded = pitchExpanded,
            palette = palette,
            onToggle = { pitchExpanded = !pitchExpanded },
        ) {
            ChoiceFlowRow(selectableGroup = true) {
                LISTEN_PITCH_PRESETS.forEach { preset ->
                    val label = listenPitchLabel(preset)
                    FlowChip(
                        label = label,
                        selected = abs(preferences.pitch - preset) < 0.01f,
                        palette = palette,
                        onClick = { state.setListenPitch(preset) },
                        role = Role.RadioButton,
                        a11yLabel = "Pitch $label",
                    )
                }
            }
        }

        ListenDisclosureRow(
            title = "Voice access & privacy",
            summary = listenVoiceAccessSummary(consent),
            expanded = voiceAccessExpanded,
            palette = palette,
            onToggle = { voiceAccessExpanded = !voiceAccessExpanded },
        ) {
            Text(
                LISTEN_ELIGIBILITY_EXPLANATION,
                color = palette.mut,
                style = AppType.supporting,
            )
            Text(
                "Local voices only: ${if (consent.localOnly) "On" else "Off"}. " +
                    "Consent is saved separately from Play. Online voices send sample text off this device; online and external voices are never used for story text.",
                color = palette.mut,
                style = AppType.supporting,
            )
            ChoiceFlowRow {
                FlowChip(
                    label = "Local voices only",
                    selected = consent.localOnly,
                    palette = palette,
                    onClick = {
                        localFeedback = null
                        state.setListenLocalOnly(!consent.localOnly)
                    },
                    role = Role.Checkbox,
                    a11yLabel = "Local voices only",
                )
                FlowChip(
                    label = "Allow Google online samples",
                    selected = GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly,
                    palette = palette,
                    onClick = {
                        localFeedback = null
                        val allow = !(GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly)
                        state.setListenEngineOnline(GOOGLE_TTS_PACKAGE, allow)
                    },
                    role = Role.Checkbox,
                    a11yLabel = "Allow Google online samples",
                )
            }
            val googleApproved = GOOGLE_TTS_PACKAGE in consent.approvedEngines
            AppButton(
                label = if (googleApproved) "Withdraw local permission" else LISTEN_CONSENT_ALLOW_LOCAL,
                onClick = {
                    localFeedback = null
                    consentDismissed = false
                    if (googleApproved) {
                        state.revokeListenEngine(GOOGLE_TTS_PACKAGE)
                    } else {
                        state.approveListenEngine(GOOGLE_TTS_PACKAGE)
                    }
                },
                palette = palette,
                style = if (googleApproved) AppButtonStyle.Destructive else AppButtonStyle.Secondary,
            )
            Text(
                "Preview uses a neutral phrase only. Story text is never stored as audio, in backups or in logs.",
                color = palette.mut,
                style = AppType.supporting,
            )
        }

        ListenDisclosureRow(
            title = "Voice setup",
            summary = "Google speech engine and downloaded voices",
            expanded = voiceSetupExpanded,
            palette = palette,
            onToggle = { voiceSetupExpanded = !voiceSetupExpanded },
        ) {
            Text(
                "Use Google Speech Recognition & Synthesis as the default Android speech engine. Install voice data for the story language.",
                color = palette.mut,
                style = AppType.supporting,
            )
            ChoiceFlowRow {
                AppButton(
                    label = if (state.listenDiscovering) "Refreshing voices" else "Refresh voices",
                    onClick = refreshEngines,
                    enabled = !state.listenDiscovering,
                    palette = palette,
                    style = AppButtonStyle.Secondary,
                )
                AppButton(
                    label = "Manage saved voices",
                    onClick = openVoicePicker,
                    palette = palette,
                    style = AppButtonStyle.Secondary,
                )
            }
        }
    }
}

@Composable
internal fun ListenBlockerCard(
    blocker: ListenBlocker,
    palette: Palette,
    onAction: (ListenBlockerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.soft, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            blocker.headline,
            color = palette.ink,
            style = AppType.storyTitle,
            fontWeight = FontWeight.SemiBold,
        )
        Text(blocker.detail, color = palette.mut, style = AppType.supporting)
        val showPrimary = blocker.primaryAction != ListenBlockerAction.None && !blocker.primaryLabel.isNullOrBlank()
        val showSecondary = blocker.secondaryAction != ListenBlockerAction.None && !blocker.secondaryLabel.isNullOrBlank()
        if (showPrimary || showSecondary) {
            ChoiceFlowRow {
                blocker.primaryLabel?.takeIf { showPrimary }?.let { label ->
                    AppButton(
                        label = label,
                        onClick = { onAction(blocker.primaryAction) },
                        palette = palette,
                        style = AppButtonStyle.Primary,
                    )
                }
                blocker.secondaryLabel?.takeIf { showSecondary }?.let { label ->
                    AppButton(
                        label = label,
                        onClick = { onAction(blocker.secondaryAction) },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ListenDisclosureRow(
    title: String,
    summary: String,
    expanded: Boolean,
    palette: Palette,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    contentDescription = listOf(
                        title,
                        summary,
                        if (expanded) "Expanded" else "Collapsed",
                    ).filter { it.isNotBlank() }.joinToString(". ")
                }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.ink, style = AppType.control)
                if (summary.isNotBlank()) {
                    Text(summary, color = palette.mut, style = AppType.supporting)
                }
            }
            Text(
                if (expanded) "Hide" else "Show",
                color = palette.act,
                style = AppType.supporting,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
        Hairline(palette)
    }
}

internal fun engineStateLabel(engine: SpeechEngineInstall): String = when (engine.state) {
    SpeechEngineState.Ready -> "Ready"
    SpeechEngineState.Absent -> "Not installed"
    SpeechEngineState.InitFailure -> "Could not start"
    SpeechEngineState.UnsupportedLanguage -> "Language not supported"
    SpeechEngineState.MissingData -> "Voice data missing"
}

private fun listenRouteLabel(routeKey: String?, engines: List<SpeechEngineInstall>): String {
    if (routeKey.isNullOrBlank()) return "No voice selected"
    val parts = routeKey.split('|')
    val packageName = parts.getOrNull(0).orEmpty()
    val voiceName = parts.getOrNull(1).orEmpty()
    val locale = parts.getOrNull(2).orEmpty()
    val online = parts.getOrNull(3) == "network"
    val engineLabel = engines.firstOrNull { it.enginePackage == packageName }?.engineLabel ?: packageName
    return listOf(engineLabel, voiceName, locale, if (online) "Online voice" else "Local voice")
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

private fun formatRate(rate: Float): String {
    val rounded = kotlin.math.round(rate * 100f) / 100f
    return if (abs(rounded - rounded.toInt().toFloat()) < 0.005f) "${rounded.toInt()}.0" else rounded.toString()
}
