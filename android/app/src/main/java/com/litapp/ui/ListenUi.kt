package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.listen.DefaultListenSourcePolicy
import com.litapp.listen.GOOGLE_ENGINE_LABEL
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.ListenConsentChoice
import com.litapp.listen.ListenConsentState
import com.litapp.listen.ListenPlaybackState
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
import com.litapp.listen.addPreference
import com.litapp.listen.ensurePreferenceEntries
import com.litapp.listen.evaluateSourceNarrativePolicy
import com.litapp.listen.formatTimerRemaining
import com.litapp.listen.issueLabel
import com.litapp.listen.normalizeLocaleTag
import com.litapp.listen.removePreference
import com.litapp.listen.reorderPreference
import com.litapp.listen.resolveRouteCandidates
import com.litapp.listen.routeAuthorizationIssue
import com.litapp.listen.routeKey
import com.litapp.listen.setPreferenceEnabled
import com.litapp.listen.speechLanguageMatches
import com.litapp.listen.timerLabel
import com.litapp.listen.toRoute
import com.litapp.listen.usableRouteCandidates
import kotlin.math.abs

private val SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val PITCH_PRESETS = listOf(0.85f, 1.0f, 1.15f)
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
    "Local Google voices on the system default speech engine can narrate stories. " +
        "Online voices and other engines are neutral preview only because source permission for off-device or third-party speech processing is not recorded. " +
        "Approving an online voice does not enable story narration with it."

internal const val LISTEN_PREVIEW_ONLY_DETAIL =
    "Neutral preview only: this voice can play the neutral preview phrase, not story text."

internal const val LISTEN_PROVIDER_NOT_DEFAULT_DETAIL =
    "Neutral preview only: Android doesn't expose which speech engine is bound, so story narration uses only the system default speech engine."

internal const val LISTEN_INSTALL_GOOGLE_STEPS =
    "Install or enable Google Speech Recognition & Synthesis in Android Settings > Apps, then tap Refresh engines. LitApp doesn't install or change speech engines automatically."

internal const val LISTEN_STEP_SYSTEM_DEFAULT =
    "Open Android Settings > System > Languages & input > Text-to-speech output (wording varies by device), choose Google as the preferred engine, then tap Refresh engines."

internal const val LISTEN_VOICE_DATA_STEPS =
    "Open Android Settings > System > Languages & input > Text-to-speech output > Google speech synthesis > Install voice data, download this language, then tap Refresh engines."

internal const val LISTEN_NOTIFICATION_SETTINGS_MESSAGE =
    "Narration needs LitApp notifications. Open Android Settings > Apps > LitApp > Notifications, turn on notifications and allow the Listening playback channel, then tap Play again. Keeping the app open does not bypass this check."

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
        previewOnly -> "Neutral preview only"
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
        "This online voice needs a network connection; neutral preview is unavailable offline."
    SpeechAvailabilityIssue.MissingVoice ->
        "This voice isn't available for the story language."
    SpeechAvailabilityIssue.NotApproved ->
        "Approve this engine under Consent and privacy."
    SpeechAvailabilityIssue.NetworkNotApproved ->
        "Online voices need separate permission under Consent and privacy."
    SpeechAvailabilityIssue.LocalOnlyExcluded ->
        "Local voices only is on, so online voices are excluded."
    SpeechAvailabilityIssue.Disabled ->
        "This voice is turned off in Voice order. Enable it to use it for narration."
    SpeechAvailabilityIssue.ProviderNotDefault -> LISTEN_PROVIDER_NOT_DEFAULT_DETAIL
}

internal data class ListenNarrationSummary(
    val headline: String,
    val steps: List<String>,
    val narratableRoute: SpeechRoute?,
)

internal fun listenNarrationSummary(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    candidates: List<ListenRouteCandidate>,
    entries: List<ListenPreferenceEntry>,
    sourcePolicy: ListenSourcePolicy = DefaultListenSourcePolicy,
): ListenNarrationSummary {
    val normalizedLocale = normalizeLocaleTag(localeTag)
    val narratable = usableRouteCandidates(candidates)
        .firstOrNull { evaluateSourceNarrativePolicy(sourcePolicy, it.route) == SourceNarrativeDecision.Allowed }
    if (narratable != null) {
        return ListenNarrationSummary(
            headline = "Story narration will use: ${listenRouteDescription(narratable.route)}",
            steps = emptyList(),
            narratableRoute = narratable.route,
        )
    }
    val google = engines.firstOrNull { it.enginePackage == GOOGLE_TTS_PACKAGE }
    val steps = mutableListOf<String>()
    val headline = when {
        engines.isEmpty() -> {
            steps += "Tap Refresh engines under Installed engines. If $GOOGLE_ENGINE_LABEL isn't installed, $LISTEN_INSTALL_GOOGLE_STEPS"
            "Story narration isn't available yet."
        }
        google == null || google.state == SpeechEngineState.Absent -> {
            steps += LISTEN_INSTALL_GOOGLE_STEPS
            "Story narration needs Google Speech Recognition & Synthesis."
        }
        google.state == SpeechEngineState.InitFailure -> {
            steps += "Tap Refresh engines, or open Android Settings > System > Languages & input > Text-to-speech output and check Google speech synthesis."
            "Google speech synthesis could not start."
        }
        google.state == SpeechEngineState.UnsupportedLanguage -> {
            steps += "Choose a story language supported by the installed Google speech engine."
            "Google speech synthesis does not support this language."
        }
        google.state == SpeechEngineState.MissingData -> {
            steps += LISTEN_VOICE_DATA_STEPS
            "Google voice data is missing for ${normalizedLocale.ifBlank { "this language" }}."
        }
        !google.isSystemDefault -> {
            steps += LISTEN_STEP_SYSTEM_DEFAULT
            "Google isn't the system default speech engine, so its voices are neutral preview only."
        }
        GOOGLE_TTS_PACKAGE !in consent.approvedEngines -> {
            steps += "Approve Google speech engine under Consent and privacy. Local Google voices can narrate stories; online voices remain neutral preview only."
            "Google speech engine isn't approved for speech yet."
        }
        else -> {
            val localVoices = google.voices.filter {
                speechLanguageMatches(it.localeTag, normalizedLocale) && !it.networkRequired
            }
            val localEntries = entries.filter {
                it.route.enginePackage == GOOGLE_TTS_PACKAGE &&
                    !it.route.networkRequired &&
                    speechLanguageMatches(it.route.localeTag, normalizedLocale)
            }
            when {
                localVoices.isEmpty() -> {
                    steps += "No local Google voice is installed for ${normalizedLocale.ifBlank { "this language" }}. $LISTEN_VOICE_DATA_STEPS"
                }
                localEntries.isEmpty() -> {
                    steps += "Add a local Google voice in Voice order below, then tap Play in Reader."
                }
                localEntries.none { it.enabled } -> {
                    steps += "Enable a local Google voice in Voice order below, then tap Play in Reader."
                }
                else -> {
                    steps += "Check Voice order below and tap Refresh engines."
                }
            }
            "No local Google voice is ready to narrate stories yet."
        }
    }
    val hasPreviewOnly = candidates.any { candidate ->
        evaluateSourceNarrativePolicy(sourcePolicy, candidate.route) != SourceNarrativeDecision.Allowed ||
            candidate.availability == SpeechAvailabilityIssue.ProviderNotDefault
    }
    if (hasPreviewOnly) {
        steps += "Neutral preview still works for preview-only voices."
    }
    return ListenNarrationSummary(headline = headline, steps = steps, narratableRoute = null)
}

internal fun listenRouteDescription(route: SpeechRoute): String = listOf(
    route.engineLabel,
    route.voiceName,
    normalizeLocaleTag(route.localeTag),
    if (route.networkRequired) "Online voice" else "Local voice",
).filter { it.isNotBlank() }.joinToString(" · ")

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
                "Neutral preview only: external engines cannot narrate stories under current source policy."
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
                "Approve Google speech engine under Consent and privacy to allow local story narration."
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

private fun listenDiscoveredCandidate(
    route: SpeechRoute,
    engines: List<SpeechEngineInstall>,
    localeTag: String,
    consent: ListenConsentState,
): ListenRouteCandidate? {
    val engine = engines.firstOrNull { it.enginePackage == route.enginePackage } ?: return null
    val authIssue = routeAuthorizationIssue(route, consent)
    val availability = when {
        engine.state == SpeechEngineState.Absent -> SpeechAvailabilityIssue.EngineAbsent
        engine.state == SpeechEngineState.InitFailure -> SpeechAvailabilityIssue.InitFailure
        engine.state == SpeechEngineState.UnsupportedLanguage -> SpeechAvailabilityIssue.UnsupportedLanguage
        engine.state == SpeechEngineState.MissingData -> SpeechAvailabilityIssue.MissingData
        !speechLanguageMatches(route.localeTag, localeTag) -> SpeechAvailabilityIssue.MissingVoice
        engine.voices.none { routeKey(it.toRoute()) == routeKey(route) } -> SpeechAvailabilityIssue.MissingVoice
        !engine.isSystemDefault -> SpeechAvailabilityIssue.ProviderNotDefault
        else -> authIssue
    }
    return ListenRouteCandidate(
        route = route,
        preferenceIndex = -1,
        enabled = true,
        availability = availability,
        authorized = authIssue == null,
        isDefaultGoogleOnline = route.enginePackage == GOOGLE_TTS_PACKAGE &&
            route.networkRequired &&
            speechLanguageMatches(route.localeTag, localeTag),
    )
}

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
                    "$GOOGLE_ENGINE_LABEL can read stories aloud using Android speech synthesis on this device. " +
                        "This is the installed Android speech service, not Google Cloud Text-to-Speech.",
                    color = palette.ink,
                    style = AppType.body,
                )
                Text(
                    LISTEN_ELIGIBILITY_EXPLANATION,
                    color = palette.mut,
                    style = AppType.supporting,
                )
                Text(
                    "An online voice sends text off this device for synthesis. " +
                        "Local voices only keeps online voices off and needs an installed local voice. " +
                        "No story text is sent until you choose an option and then tap Play.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                Text(
                    "Choosing an option saves consent only. Narration does not start until you tap Play or Listen in Reader. " +
                        "You can approve other installed speech engines, change voice order or revoke consent in Listening settings.",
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
                    label = "Allow Google online (neutral preview only)",
                    onClick = onGoogleOnline,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                    style = AppButtonStyle.Secondary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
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
) {
    val listen = state.listenState
    if (listen.status == ListenPlaybackStatus.Idle &&
        listen.message == null &&
        listen.lastFallbackReason == null &&
        state.listenPreviewMessage == null
    ) return
    val readerWorkId = state.reader?.work?.id ?: return
    if (listen.workId != null && listen.workId != readerWorkId) return
    val routeLabel = listenRouteLabel(listen.routeKey, state.listenEngines)
    val statusText = listenStatusText(listen)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(readerPalette.background, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics(mergeDescendants = false) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "Listening · $statusText",
            color = readerPalette.text,
            style = AppType.control,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            routeLabel,
            color = readerPalette.muted,
            style = AppType.supporting,
            maxLines = 2,
        )
        listenDisplayMessage(listen.message)?.let { message ->
            Text(
                message,
                color = readerPalette.muted,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        listen.lastFallbackReason?.takeIf { it.isNotBlank() && it != listen.message }?.let { reason ->
            Text(reason, color = readerPalette.muted, style = AppType.supporting)
        }
        listenDisplayMessage(state.listenPreviewMessage)
            ?.takeIf { it.isNotBlank() && it != listenDisplayMessage(listen.message) }
            ?.let { notice ->
                Text(
                    notice,
                    color = readerPalette.muted,
                    style = AppType.supporting,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        if (state.listenFollowSuspended) {
            AppButton(
                label = "Return to narration",
                onClick = state::resumeListenFollow,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Secondary,
            )
        }
        val active = listen.isActive
        val navigationEnabled = listen.status != ListenPlaybackStatus.Completed &&
            listen.status != ListenPlaybackStatus.Gap &&
            (listen.segmentIndex != null || listen.confirmedSegmentIndex != null)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(
                onClick = { state.previousListenSentence() },
                enabled = navigationEnabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LitIcons.Previous, contentDescription = "Previous sentence", tint = readerPalette.text)
            }
            IconButton(
                onClick = {
                    when {
                        listen.status == ListenPlaybackStatus.Idle -> {
                            onRequestNotificationPermission()
                            state.requestListenAtCurrentPassage()
                        }
                        listen.status == ListenPlaybackStatus.Exhausted ||
                            listen.status == ListenPlaybackStatus.Failed ||
                            listen.status == ListenPlaybackStatus.Gap -> state.retryListening()
                        active -> state.pauseListening()
                        else -> state.resumeListening()
                    }
                },
                enabled = listen.status != ListenPlaybackStatus.Completed,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    if (active) LitIcons.Pause else LitIcons.Play,
                    contentDescription = if (active) "Pause narration" else "Play narration",
                    tint = readerPalette.accent,
                )
            }
            IconButton(
                onClick = state::stopListening,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LitIcons.Stop, contentDescription = "Stop narration", tint = readerPalette.text)
            }
            IconButton(
                onClick = { state.nextListenSentence() },
                enabled = navigationEnabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LitIcons.Next, contentDescription = "Next sentence", tint = readerPalette.text)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = "Speed ${formatRate(state.listenPreferences.rate)}",
                selected = false,
                palette = palette,
                onClick = {
                    val current = state.listenPreferences.rate
                    val next = SPEED_PRESETS.firstOrNull { it > current + 0.01f } ?: SPEED_PRESETS.first()
                    state.setListenRate(next)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
                a11yLabel = "Change speed, current ${formatRate(state.listenPreferences.rate)} times",
            )
            FlowChip(
                label = "Voice",
                selected = false,
                palette = palette,
                onClick = { state.tab = Route.ListeningSettings },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
                a11yLabel = "Open listening voice settings",
            )
            FlowChip(
                label = timerLabel(state.listenTimer.option) + (state.listenTimerRemainingMs?.let { " ${formatTimerRemaining(it)}" } ?: ""),
                selected = state.listenTimer.option != ListenTimerOption.Off,
                palette = palette,
                onClick = {
                    val current = state.listenTimer.option
                    val index = TIMER_CYCLE.indexOf(current).coerceAtLeast(0)
                    state.setListenTimer(TIMER_CYCLE[(index + 1) % TIMER_CYCLE.size])
                },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
                a11yLabel = "Timer ${timerLabel(state.listenTimer.option)}. Change timer",
            )
            if (listen.status == ListenPlaybackStatus.Exhausted ||
                listen.status == ListenPlaybackStatus.Failed ||
                listen.status == ListenPlaybackStatus.Gap
            ) {
                FlowChip(
                    label = "Retry",
                    selected = false,
                    palette = palette,
                    onClick = { state.retryListening() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    role = Role.Button,
                    a11yLabel = "Retry narration",
                )
            }
            if (listen.status == ListenPlaybackStatus.Gap) {
                val reader = state.reader
                val partial = reader?.manifest?.let {
                    com.litapp.core.isPartialPageRevision(it.partial, it.pagesDone, it.pagesTotal)
                } == true
                if (partial) {
                    FlowChip(
                        label = "Load next page",
                        selected = false,
                        palette = palette,
                        onClick = { state.loadNextPartialPageForListening() },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Load next page for narration",
                    )
                }
            }
        }
        if (navigationEnabled) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowChip(
                    label = "Previous paragraph",
                    selected = false,
                    palette = palette,
                    onClick = { state.previousListenParagraph() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    role = Role.Button,
                )
                FlowChip(
                    label = "Next paragraph",
                    selected = false,
                    palette = palette,
                    onClick = { state.nextListenParagraph() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    role = Role.Button,
                )
            }
        }
    }
}

@Composable
internal fun ListenSettingsScreen(state: AppState, palette: Palette) {
    val locale = state.listenLanguageTag()
    val consent = state.listenConsent
    val engines = state.listenEngines
    val preferences = state.listenPreferences
    val entries = ensurePreferenceEntries(preferences, locale, engines, consent)
    val candidates = resolveRouteCandidates(locale, engines, consent, preferences)
    val candidateByKey = candidates.associateBy { routeKey(it.route) }
    val narrationSummary = listenNarrationSummary(locale, engines, consent, candidates, entries)
    val discoveredRoutes = engines
        .filter { it.state == SpeechEngineState.Ready }
        .flatMap { engine -> engine.voices.map { it.toRoute() } }
        .filter { speechLanguageMatches(it.localeTag, locale) }
        .distinctBy(::routeKey)
    val missingRoutes = discoveredRoutes.filter { route -> entries.none { routeKey(it.route) == routeKey(route) } }

    LaunchedEffect(Unit) {
        state.discoverListenEngines()
    }
    DisposableEffect(Unit) {
        onDispose { state.cancelListenPreview() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Listening", color = palette.ink, style = AppType.screenTitle)
        Text(
            "$LISTEN_ELIGIBILITY_EXPLANATION No audio is saved and no cloud speech API key is used.",
            color = palette.mut,
            style = AppType.supporting,
        )

        SectionHeading("What will play", palette)
        Text(
            narrationSummary.headline,
            color = palette.ink,
            style = AppType.control,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        narrationSummary.steps.forEach { step ->
            Text(step, color = palette.mut, style = AppType.supporting)
        }

        SectionHeading("Consent and privacy", palette)
        Text(
            "Local voices only: ${if (consent.localOnly) "On" else "Off"}. " +
                "Consent is saved separately from Play; narration starts only when you tap Play or Listen in Reader. " +
                "Online voices send text off this device; online and external voices stay neutral preview only under current source policy.",
            color = palette.mut,
            style = AppType.supporting,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = if (consent.localOnly) "Local voices only: On" else "Local voices only: Off",
                selected = consent.localOnly,
                palette = palette,
                onClick = { state.setListenLocalOnly(!consent.localOnly) },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Local voices only, ${if (consent.localOnly) "on" else "off"}",
            )
            FlowChip(
                label = "Approve Google engine",
                selected = GOOGLE_TTS_PACKAGE in consent.approvedEngines,
                palette = palette,
                onClick = {
                    if (GOOGLE_TTS_PACKAGE in consent.approvedEngines) state.revokeListenEngine(GOOGLE_TTS_PACKAGE)
                    else state.approveListenEngine(GOOGLE_TTS_PACKAGE)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Approve Google speech engine, ${if (GOOGLE_TTS_PACKAGE in consent.approvedEngines) "on" else "off"}",
            )
            FlowChip(
                label = "Allow Google online (preview only)",
                selected = GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly,
                palette = palette,
                onClick = {
                    val allow = !(GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly)
                    state.setListenEngineOnline(GOOGLE_TTS_PACKAGE, allow)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Allow Google online preview only, ${if (GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly) "on" else "off"}",
            )
        }

        SectionHeading("Installed engines", palette)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = if (state.listenDiscovering) "Refreshing engines" else "Refresh engines",
                selected = false,
                palette = palette,
                onClick = { state.discoverListenEngines(force = true) },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
            )
        }
        if (engines.isEmpty()) {
            Text(
                if (state.listenDiscovering) "Checking installed speech engines." else "No installed speech engines were found.",
                color = palette.mut,
                style = AppType.supporting,
            )
        }
        engines.forEach { engine ->
            val approved = engine.enginePackage in consent.approvedEngines
            val hasNetwork = engine.voices.any { it.networkRequired }
            val engineDetail = listenEngineDetail(engine, locale, consent)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(engine.engineLabel, color = palette.ink, style = AppType.control, fontWeight = FontWeight.SemiBold)
                Text(
                    "${engine.enginePackage} · ${engineStateLabel(engine)} · ${engine.voices.size} voices · " +
                        if (engine.isSystemDefault) "System default" else "Not system default (neutral preview only)",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                engineDetail?.let { detail ->
                    Text(detail, color = palette.mut, style = AppType.supporting)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FlowChip(
                        label = if (approved) "Approved" else "Approve engine",
                        selected = approved,
                        palette = palette,
                        onClick = {
                            if (approved) state.revokeListenEngine(engine.enginePackage)
                            else state.approveListenEngine(engine.enginePackage)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        a11yLabel = "Approve ${engine.engineLabel}, ${if (approved) "on" else "off"}",
                    )
                    if (approved && hasNetwork) {
                        val online = engine.enginePackage in consent.networkApprovedEngines && !consent.localOnly
                        FlowChip(
                            label = if (online) "Online approved (preview only)" else "Allow online (preview only)",
                            selected = online,
                            palette = palette,
                            onClick = {
                                state.setListenEngineOnline(engine.enginePackage, !online)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            a11yLabel = "Allow ${engine.engineLabel} online preview only, ${if (online) "on" else "off"}",
                        )
                    }
                }
            }
        }

        SectionHeading("Voice order for ${normalizeLocaleTag(locale)}", palette)
        Text(
            "Ordered fallback list. Preferred and on/off controls appear only for voices that can narrate stories. " +
                "Preview-only voices keep the neutral preview and removal controls. " +
                "Changing voice settings pauses active narration; restart from Reader to apply.",
            color = palette.mut,
            style = AppType.supporting,
        )
        if (entries.isEmpty()) {
            Text("No voices are available for this language.", color = palette.mut, style = AppType.supporting)
        }
        entries.forEachIndexed { index, entry ->
            val key = routeKey(entry.route)
            val candidate = candidateByKey[key]
            val eligibility = listenRouteEligibility(entry.route, candidate, consent)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "${index + 1}. ${entry.route.engineLabel} · ${entry.route.voiceName} · ${entry.route.localeTag} · ${if (entry.route.networkRequired) "Online" else "Local"}",
                    color = palette.ink,
                    style = AppType.control,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    eligibility.statusLabel,
                    color = if (eligibility.canNarrate) palette.act else palette.mut,
                    style = AppType.supporting,
                    fontWeight = FontWeight.SemiBold,
                )
                eligibility.detail?.let { detail ->
                    Text(detail, color = palette.mut, style = AppType.supporting)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (eligibility.canReorder) {
                        FlowChip(
                            label = "Up",
                            selected = false,
                            palette = palette,
                            onClick = { state.updateListenRouteEntries(locale, reorderPreference(entries, index, index - 1)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            role = Role.Button,
                            a11yLabel = "Move ${entry.route.voiceName} up",
                        )
                        FlowChip(
                            label = "Down",
                            selected = false,
                            palette = palette,
                            onClick = { state.updateListenRouteEntries(locale, reorderPreference(entries, index, index + 1)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            role = Role.Button,
                            a11yLabel = "Move ${entry.route.voiceName} down",
                        )
                    }
                    if (eligibility.canPrefer) {
                        FlowChip(
                            label = "Preferred",
                            selected = false,
                            palette = palette,
                            onClick = { state.updateListenRouteEntries(locale, reorderPreference(entries, index, 0)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            role = Role.Button,
                            a11yLabel = "Make ${entry.route.voiceName} preferred",
                        )
                    }
                    if (eligibility.canToggleEnabled) {
                        FlowChip(
                            label = if (entry.enabled) "Disable" else "Enable",
                            selected = false,
                            palette = palette,
                            onClick = {
                                state.updateListenRouteEntries(locale, setPreferenceEnabled(entries, key, !entry.enabled))
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            role = Role.Button,
                            a11yLabel = if (entry.enabled) "Disable ${entry.route.voiceName}" else "Enable ${entry.route.voiceName}",
                        )
                    }
                    FlowChip(
                        label = "Preview",
                        selected = false,
                        palette = palette,
                        onClick = { state.previewListenVoice(entry.route) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Preview neutral phrase with ${entry.route.voiceName}",
                    )
                    FlowChip(
                        label = "Remove",
                        selected = false,
                        palette = palette,
                        onClick = { state.updateListenRouteEntries(locale, removePreference(entries, key)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Remove ${entry.route.voiceName}",
                    )
                }
            }
        }
        if (missingRoutes.isNotEmpty()) {
            Text("Discovered voices", color = palette.mut, style = AppType.supporting)
            missingRoutes.forEach { route ->
                val candidate = listenDiscoveredCandidate(route, engines, locale, consent)
                val eligibility = listenRouteEligibility(route, candidate, consent)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.soft, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (listenCanAddNarrativeRoute(route, engines, consent)) {
                        FlowChip(
                            label = "Add ${route.engineLabel} · ${route.voiceName} (${if (route.networkRequired) "Online" else "Local"})",
                            selected = false,
                            palette = palette,
                            onClick = { state.updateListenRouteEntries(locale, addPreference(entries, route)) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            role = Role.Button,
                            a11yLabel = "Add ${route.voiceName} to voice order",
                        )
                    } else {
                        Text(
                            "${route.engineLabel} · ${route.voiceName} · ${route.localeTag} · ${if (route.networkRequired) "Online" else "Local"} · ${eligibility.statusLabel}",
                            color = palette.ink,
                            style = AppType.control,
                        )
                        eligibility.detail?.let { detail ->
                            Text(detail, color = palette.mut, style = AppType.supporting)
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            FlowChip(
                                label = "Preview neutral phrase",
                                selected = false,
                                palette = palette,
                                onClick = { state.previewListenVoice(route) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Preview neutral phrase with ${route.voiceName}",
                            )
                        }
                    }
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = "Reset voice order",
                selected = false,
                palette = palette,
                onClick = { state.resetListenRoutePreferences(locale) },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
            )
        }
        listenDisplayMessage(state.listenPreviewMessage)?.let { message ->
            Text(
                message,
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (message.contains("retry saving", ignoreCase = true)) {
                AppButton(
                    label = "Retry saving consent",
                    onClick = { state.retryPendingListenConsentSave() },
                    palette = palette,
                    style = AppButtonStyle.Secondary,
                )
            }
        }

        SectionHeading("Playback controls", palette)
        Text(
            "Speed ${formatRate(preferences.rate)}×",
            color = palette.ink,
            style = AppType.control,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SPEED_PRESETS.forEach { preset ->
                FlowChip(
                    label = "${formatRate(preset)}×",
                    selected = abs(preferences.rate - preset) < 0.01f,
                    palette = palette,
                    onClick = { state.setListenRate(preset) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Speed ${formatRate(preset)} times",
                )
            }
        }
        Text("Pitch ${formatPitch(preferences.pitch)}", color = palette.ink, style = AppType.control)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PITCH_PRESETS.forEach { preset ->
                FlowChip(
                    label = formatPitch(preset),
                    selected = abs(preferences.pitch - preset) < 0.01f,
                    palette = palette,
                    onClick = { state.setListenPitch(preset) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Pitch ${formatPitch(preset)}",
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = "Follow narration",
                selected = preferences.follow,
                palette = palette,
                onClick = { state.setListenFollow(!preferences.follow) },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Follow narration, ${if (preferences.follow) "on" else "off"}",
            )
            FlowChip(
                label = "Headphones only",
                selected = preferences.headphonesOnly,
                palette = palette,
                onClick = { state.setListenHeadphonesOnly(!preferences.headphonesOnly) },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Headphones only, ${if (preferences.headphonesOnly) "on" else "off"}",
            )
        }
        Text(
            "Headphones only checks the active audio route before playback, during route changes and failover. " +
                "It cannot replace device-level headphone safety; Android versions below 13 report routes as uncertain, so playback pauses rather than guessing.",
            color = palette.mut,
            style = AppType.supporting,
        )
        Text(
            "Background narration requires LitApp notifications. If notifications are off, open Android Settings > Apps > LitApp > Notifications, " +
                "allow notifications and the Listening playback channel, then tap Play again. Keeping the app open does not bypass this check.",
            color = palette.mut,
            style = AppType.supporting,
        )
        Text("Sleep timer", color = palette.ink, style = AppType.control)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TIMER_CYCLE.forEach { option ->
                FlowChip(
                    label = timerLabel(option),
                    selected = state.listenTimer.option == option,
                    palette = palette,
                    onClick = { state.setListenTimer(option) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Sleep timer ${timerLabel(option)}",
                )
            }
        }
        state.listenTimerRemainingMs?.let { remaining ->
            Text(
                "Timer remaining ${formatTimerRemaining(remaining)}",
                color = palette.mut,
                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
            )
        }
        listenDisplayMessage(state.listenState.message)?.let { message ->
            Text(
                message,
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(
            "Preview uses a neutral phrase only. Story text is never stored as audio, in backups or in logs.",
            color = palette.mut,
            style = AppType.supporting,
        )
    }
}

private fun engineStateLabel(engine: SpeechEngineInstall): String = when (engine.state) {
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

private fun listenStatusText(listen: ListenPlaybackState): String = when (listen.status) {
    ListenPlaybackStatus.Idle -> "Idle"
    ListenPlaybackStatus.Preparing -> "Preparing"
    ListenPlaybackStatus.Playing -> "Playing"
    ListenPlaybackStatus.Paused -> "Paused"
    ListenPlaybackStatus.PausedForPrivacy -> "Paused for privacy"
    ListenPlaybackStatus.PausedForFocus -> "Paused for audio focus"
    ListenPlaybackStatus.Gap -> "Paused at an unloaded passage"
    ListenPlaybackStatus.Exhausted -> "Paused. Choose a voice"
    ListenPlaybackStatus.Completed -> "Complete"
    ListenPlaybackStatus.Failed -> "Stopped"
}

private fun formatRate(rate: Float): String {
    val rounded = kotlin.math.round(rate * 100f) / 100f
    return if (abs(rounded - rounded.toInt().toFloat()) < 0.005f) "${rounded.toInt()}.0" else rounded.toString()
}

private fun formatPitch(pitch: Float): String = String.format(java.util.Locale.US, "%.2f", pitch)
