package com.litapp.ui

import com.litapp.listen.AudioOutputState
import com.litapp.listen.DefaultListenSourcePolicy
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.HeadphonePolicyResult
import com.litapp.listen.ListenConsentState
import com.litapp.listen.ListenPauseReason
import com.litapp.listen.ListenPlaybackStatus
import com.litapp.listen.ListenPreferences
import com.litapp.listen.ListenTimerOption
import com.litapp.listen.ListenVoiceApplyOutcome
import com.litapp.listen.SpeechEngineInstall
import com.litapp.listen.SpeechEngineState
import com.litapp.listen.SpeechRoute
import com.litapp.listen.SourceNarrativeDecision
import com.litapp.listen.ensurePreferenceEntries
import com.litapp.listen.evaluateHeadphonesOnly
import com.litapp.listen.evaluateSourceNarrativePolicy
import com.litapp.listen.formatTimerRemaining
import com.litapp.listen.hasStoredPreferenceEntries
import com.litapp.listen.normalizeLocaleTag
import com.litapp.listen.resolveRouteCandidates
import com.litapp.listen.routeAuthorizationIssue
import com.litapp.listen.routeKey
import com.litapp.listen.speechLanguageMatches
import com.litapp.listen.toRoute
import com.litapp.listen.usableRouteCandidates
import java.util.Locale
import kotlin.math.abs

internal val LISTEN_SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
internal val LISTEN_PITCH_PRESETS = listOf(0.85f, 1.0f, 1.15f)

internal val LISTEN_TIMER_SHORTCUTS: List<ListenTimerOption> = listOf(
    ListenTimerOption.Off,
    ListenTimerOption.Minutes15,
    ListenTimerOption.Minutes30,
    ListenTimerOption.EndOfPage,
)

internal val LISTEN_TIMER_ADDITIONAL: List<ListenTimerOption> = listOf(
    ListenTimerOption.Minutes5,
    ListenTimerOption.Minutes10,
    ListenTimerOption.Minutes45,
    ListenTimerOption.Minutes60,
    ListenTimerOption.EndOfParagraph,
    ListenTimerOption.EndOfChapter,
)

internal const val LISTEN_CONSENT_BLOCKER_TITLE = "Allow local narration?"
internal const val LISTEN_CONSENT_LOCAL_DETAIL =
    "Google Speech Recognition & Synthesis will receive story text on this device only when you tap Play in Reader. You can withdraw permission here."
internal const val LISTEN_CONSENT_ALLOW_LOCAL = "Allow local Google"
internal const val LISTEN_CONSENT_NOT_NOW = "Not now"
internal const val LISTEN_CONSENT_DECLINED_TITLE = "Reading without speech"
internal const val LISTEN_CONSENT_DECLINED_DETAIL =
    "Narration stays off until you allow local Google voices under Voice access & privacy."
internal const val LISTEN_NOTIFICATION_BLOCKER_DETAIL =
    "Allow LitApp notifications and the Narration channel in Android settings. Then tap Play in Reader."
internal const val LISTEN_HEADPHONES_REQUIRED_DETAIL =
    "Headphones only is on. Connect headphones to play narration."
internal const val LISTEN_ROUTE_UNCERTAIN_DETAIL =
    "Headphones only is on and Android couldn't confirm the audio route. Playback pauses rather than guessing."
internal const val LISTEN_VOICE_STALE_DETAIL =
    "This voice is no longer available. Choose another downloaded local Google voice."
internal const val LISTEN_VOICE_SAVE_FAILED_FALLBACK =
    "Voice selection couldn't be saved. Check storage and try again."
internal const val LISTEN_VOICE_CHANGED_MESSAGE =
    "Voice changed. Tap Play in Reader to restart."
internal const val LISTEN_VOICE_UNCHANGED_MESSAGE =
    "This is already your current voice."
internal const val LISTEN_TIMER_MORE_LABEL = "More times"
internal const val LISTEN_TIMER_FEWER_LABEL = "Fewer times"

internal fun listenTimerVisibleOptions(
    selected: ListenTimerOption,
    expanded: Boolean,
): List<ListenTimerOption> {
    val base = if (expanded) {
        LISTEN_TIMER_SHORTCUTS + LISTEN_TIMER_ADDITIONAL
    } else {
        LISTEN_TIMER_SHORTCUTS
    }
    return if (selected in base) base else base + selected
}

internal fun listenTimerMoreLabel(expanded: Boolean): String =
    if (expanded) LISTEN_TIMER_FEWER_LABEL else LISTEN_TIMER_MORE_LABEL

internal fun listenTimerRemainingLabel(remainingMs: Long?): String? =
    remainingMs?.let { "Timer remaining ${formatTimerRemaining(it)}" }

internal fun listenHeadphoneUncertaintyNote(headphonesOnly: Boolean): String? =
    if (headphonesOnly) "Playback pauses if headphones cannot be verified." else null

internal fun listenPitchLabel(pitch: Float): String {
    if (LISTEN_PITCH_PRESETS.isEmpty()) return "Normal"
    val index = if (!pitch.isFinite()) {
        1
    } else {
        LISTEN_PITCH_PRESETS.indices.minByOrNull { abs(LISTEN_PITCH_PRESETS[it] - pitch) } ?: 1
    }
    return when (index) {
        0 -> "Lower"
        2 -> "Higher"
        else -> "Normal"
    }
}

internal fun listenProviderLocalityLabel(route: SpeechRoute): String {
    val provider = if (route.enginePackage == GOOGLE_TTS_PACKAGE) {
        "Google"
    } else {
        route.engineLabel.ifBlank { "Speech engine" }
    }
    val locality = if (route.networkRequired) "Online voice" else "On this device"
    return "$provider · $locality"
}

internal fun listenVoiceAccessSummary(consent: ListenConsentState): String = when {
    consent.localOnly -> "Google · Local voices only"
    GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines -> "Google · Online samples allowed"
    else -> "Google · Online samples off"
}

internal fun listenLiveRouteKey(
    workId: String?,
    status: ListenPlaybackStatus,
    routeKey: String?,
): String? = routeKey?.takeIf {
    workId != null && status !in setOf(
        ListenPlaybackStatus.Idle,
        ListenPlaybackStatus.Completed,
        ListenPlaybackStatus.Failed,
        ListenPlaybackStatus.Exhausted,
    )
}

internal fun listenDisplayedNarratableRoute(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
    liveRouteKey: String?,
): SpeechRoute? {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return null
    val usable = usableRouteCandidates(resolveRouteCandidates(locale, engines, consent, preferences))
        .map { it.route }
        .filter { evaluateSourceNarrativePolicy(DefaultListenSourcePolicy, it) == SourceNarrativeDecision.Allowed }
    val liveRoute = liveRouteKey?.let { key -> usable.firstOrNull { routeKey(it) == key } }
    return liveRoute ?: usable.firstOrNull()
}

internal fun listenEffectiveNarratableRoute(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
): SpeechRoute? {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return null
    val candidates = resolveRouteCandidates(locale, engines, consent, preferences)
    return usableRouteCandidates(candidates)
        .map { it.route }
        .firstOrNull {
            evaluateSourceNarrativePolicy(DefaultListenSourcePolicy, it) == SourceNarrativeDecision.Allowed
        }
}

internal enum class ListenBlockerKind {
    Discovery,
    EngineAbsent,
    EngineInitFailure,
    UnsupportedLanguage,
    MissingData,
    ProviderNotDefault,
    ConsentRequired,
    ConsentDeclined,
    ConsentSaveFailed,
    NoVoiceToChoose,
    VoiceDisabled,
    VoiceUnavailable,
    NoLocalVoiceData,
    NotificationsOff,
    HeadphonesRequired,
    RouteUncertain,
    PlaybackFault,
}

internal enum class ListenBlockerAction {
    None,
    RefreshEngines,
    OpenVoicePicker,
    AllowLocalGoogle,
    DismissConsent,
    RetryConsentSave,
    RefreshEnvironment,
    RetryPlayback,
}

internal data class ListenBlocker(
    val kind: ListenBlockerKind,
    val headline: String,
    val detail: String,
    val primaryLabel: String? = null,
    val primaryAction: ListenBlockerAction = ListenBlockerAction.None,
    val secondaryLabel: String? = null,
    val secondaryAction: ListenBlockerAction = ListenBlockerAction.None,
)

internal data class ListenBlockerInput(
    val localeTag: String,
    val engines: List<SpeechEngineInstall>,
    val consent: ListenConsentState,
    val preferences: ListenPreferences,
    val discovering: Boolean = false,
    val discoveryRequested: Boolean = true,
    val notificationsAllowed: Boolean? = null,
    val audioOutput: AudioOutputState? = null,
    val playbackStatus: ListenPlaybackStatus = ListenPlaybackStatus.Idle,
    val pauseReason: ListenPauseReason? = null,
    val playbackMessage: String? = null,
    val consentMessage: String? = null,
    val consentDismissed: Boolean = false,
)

internal fun listenVoiceBlocker(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
    discovering: Boolean = false,
    discoveryRequested: Boolean = true,
    consentDismissed: Boolean = false,
): ListenBlocker? {
    val locale = normalizeLocaleTag(localeTag)
    val localeName = listenLocaleDisplayName(locale).ifBlank { locale.ifBlank { "this language" } }
    if (engines.isEmpty()) {
        return if (discovering || !discoveryRequested) {
            ListenBlocker(
                kind = ListenBlockerKind.Discovery,
                headline = "Checking installed speech engines",
                detail = "Looking for Google Speech Recognition & Synthesis on this device.",
                primaryLabel = "Check again",
                primaryAction = ListenBlockerAction.RefreshEngines,
            )
        } else {
            ListenBlocker(
                kind = ListenBlockerKind.EngineAbsent,
                headline = "Install Google Speech Recognition & Synthesis",
                detail = LISTEN_INSTALL_GOOGLE_STEPS,
                primaryLabel = "Check again",
                primaryAction = ListenBlockerAction.RefreshEngines,
            )
        }
    }
    val google = engines.firstOrNull { it.enginePackage == GOOGLE_TTS_PACKAGE }
    if (google == null || google.state == SpeechEngineState.Absent) {
        return ListenBlocker(
            kind = ListenBlockerKind.EngineAbsent,
            headline = "Install Google Speech Recognition & Synthesis",
            detail = LISTEN_INSTALL_GOOGLE_STEPS,
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEngines,
        )
    }
    when (google.state) {
        SpeechEngineState.Absent -> Unit
        SpeechEngineState.InitFailure -> return ListenBlocker(
            kind = ListenBlockerKind.EngineInitFailure,
            headline = "Google speech synthesis could not start",
            detail = "Check Android text-to-speech settings, then check again.",
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEngines,
        )
        SpeechEngineState.UnsupportedLanguage -> return ListenBlocker(
            kind = ListenBlockerKind.UnsupportedLanguage,
            headline = "This language isn't supported",
            detail = "Google speech synthesis does not support $localeName.",
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEngines,
        )
        SpeechEngineState.MissingData -> return ListenBlocker(
            kind = ListenBlockerKind.MissingData,
            headline = "Download a voice for $localeName",
            detail = LISTEN_VOICE_DATA_STEPS,
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEngines,
        )
        SpeechEngineState.Ready -> Unit
    }
    if (!google.isSystemDefault) {
        return ListenBlocker(
            kind = ListenBlockerKind.ProviderNotDefault,
            headline = "Set Google as the default speech engine",
            detail = LISTEN_STEP_SYSTEM_DEFAULT,
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEngines,
        )
    }
    if (GOOGLE_TTS_PACKAGE !in consent.approvedEngines) {
        return if (consentDismissed) {
            ListenBlocker(
                kind = ListenBlockerKind.ConsentDeclined,
                headline = LISTEN_CONSENT_DECLINED_TITLE,
                detail = LISTEN_CONSENT_DECLINED_DETAIL,
            )
        } else {
            ListenBlocker(
                kind = ListenBlockerKind.ConsentRequired,
                headline = LISTEN_CONSENT_BLOCKER_TITLE,
                detail = LISTEN_CONSENT_LOCAL_DETAIL,
                primaryLabel = LISTEN_CONSENT_ALLOW_LOCAL,
                primaryAction = ListenBlockerAction.AllowLocalGoogle,
                secondaryLabel = LISTEN_CONSENT_NOT_NOW,
                secondaryAction = ListenBlockerAction.DismissConsent,
            )
        }
    }
    val installedLocal = google.voices
        .filter { !it.networkRequired && speechLanguageMatches(it.localeTag, locale) }
        .map { it.toRoute() }
        .distinctBy(::routeKey)
    if (installedLocal.isEmpty()) {
        return ListenBlocker(
            kind = ListenBlockerKind.NoLocalVoiceData,
            headline = "Download a voice for $localeName",
            detail = LISTEN_VOICE_DATA_STEPS,
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEngines,
        )
    }
    val current = listenEffectiveNarratableRoute(locale, engines, consent, preferences)
    if (current == null) {
        val entries = ensurePreferenceEntries(preferences, locale, engines, consent)
        val localEntries = entries.filter {
            it.route.enginePackage == GOOGLE_TTS_PACKAGE &&
                !it.route.networkRequired &&
                speechLanguageMatches(it.route.localeTag, locale)
        }
        return when {
            localEntries.isEmpty() -> ListenBlocker(
                kind = ListenBlockerKind.NoVoiceToChoose,
                headline = "Choose a local Google voice",
                detail = "Add a downloaded local Google voice for $localeName under Manage saved voices.",
                primaryLabel = "Change voice",
                primaryAction = ListenBlockerAction.OpenVoicePicker,
            )
            localEntries.none { it.enabled } -> ListenBlocker(
                kind = ListenBlockerKind.VoiceDisabled,
                headline = "Enable a local Google voice",
                detail = "All saved local Google voices for $localeName are turned off. Enable one under Manage saved voices.",
                primaryLabel = "Change voice",
                primaryAction = ListenBlockerAction.OpenVoicePicker,
            )
            else -> ListenBlocker(
                kind = ListenBlockerKind.VoiceUnavailable,
                headline = "Saved voice unavailable",
                detail = "The saved local Google voice isn't installed for $localeName. Choose another downloaded voice.",
                primaryLabel = "Change voice",
                primaryAction = ListenBlockerAction.OpenVoicePicker,
            )
        }
    }
    return null
}

internal fun listenConsentSaveBlocker(consentMessage: String?): ListenBlocker? {
    val detail = consentMessage?.takeIf { listenNeedsConsentSaveRetry(it) } ?: return null
    return ListenBlocker(
        kind = ListenBlockerKind.ConsentSaveFailed,
        headline = "Consent couldn't be saved",
        detail = detail,
        primaryLabel = "Retry saving consent",
        primaryAction = ListenBlockerAction.RetryConsentSave,
    )
}

internal fun listenPrimaryBlocker(input: ListenBlockerInput): ListenBlocker? {
    val consentFailure = listOfNotNull(input.consentMessage, input.playbackMessage)
        .firstOrNull { listenNeedsConsentSaveRetry(it) }
    listenConsentSaveBlocker(consentFailure)?.let { return it }
    val voiceBlocker = listenVoiceBlocker(
        localeTag = input.localeTag,
        engines = input.engines,
        consent = input.consent,
        preferences = input.preferences,
        discovering = input.discovering,
        discoveryRequested = input.discoveryRequested,
        consentDismissed = input.consentDismissed,
    )
    if (voiceBlocker != null) return voiceBlocker
    val mappedMessage = listenDisplayMessage(input.playbackMessage)
    if (input.notificationsAllowed == false || listenIsNotificationBlocked(mappedMessage)) {
        return ListenBlocker(
            kind = ListenBlockerKind.NotificationsOff,
            headline = "Notifications are off",
            detail = LISTEN_NOTIFICATION_BLOCKER_DETAIL,
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEnvironment,
        )
    }
    if (input.preferences.headphonesOnly) {
        val output = input.audioOutput
        val result = if (output == null) {
            HeadphonePolicyResult.BlockedUncertain
        } else {
            evaluateHeadphonesOnly(true, output)
        }
        when (result) {
            HeadphonePolicyResult.BlockedNoHeadset -> return ListenBlocker(
                kind = ListenBlockerKind.HeadphonesRequired,
                headline = "Connect headphones",
                detail = LISTEN_HEADPHONES_REQUIRED_DETAIL,
                primaryLabel = "Check again",
                primaryAction = ListenBlockerAction.RefreshEnvironment,
            )
            HeadphonePolicyResult.BlockedUncertain -> return ListenBlocker(
                kind = ListenBlockerKind.RouteUncertain,
                headline = "Audio route unconfirmed",
                detail = LISTEN_ROUTE_UNCERTAIN_DETAIL,
                primaryLabel = "Check again",
                primaryAction = ListenBlockerAction.RefreshEnvironment,
            )
            HeadphonePolicyResult.Allowed, HeadphonePolicyResult.NotRequired -> Unit
        }
    }
    return listenPlaybackFault(input.playbackStatus, input.pauseReason, input.playbackMessage)
}

private fun listenIsNotificationBlocked(message: String?): Boolean {
    val text = message ?: return false
    return text == LISTEN_NOTIFICATION_SETTINGS_MESSAGE ||
        text.contains("Notifications are off", ignoreCase = true) ||
        text.contains("Narration channel", ignoreCase = true)
}

private fun listenPlaybackFault(
    status: ListenPlaybackStatus,
    pauseReason: ListenPauseReason?,
    message: String?,
): ListenBlocker? {
    val mapped = listenDisplayMessage(message)
    return when (status) {
        ListenPlaybackStatus.Failed -> ListenBlocker(
            kind = ListenBlockerKind.PlaybackFault,
            headline = "Narration stopped",
            detail = mapped ?: "Narration couldn't start. Check the steps below and retry.",
            primaryLabel = "Retry",
            primaryAction = ListenBlockerAction.RetryPlayback,
        )
        ListenPlaybackStatus.Exhausted -> ListenBlocker(
            kind = ListenBlockerKind.PlaybackFault,
            headline = "No approved local voice can play",
            detail = mapped ?: "Choose or enable a local Google voice, then retry.",
            primaryLabel = "Retry",
            primaryAction = ListenBlockerAction.RetryPlayback,
        )
        ListenPlaybackStatus.Gap -> ListenBlocker(
            kind = ListenBlockerKind.PlaybackFault,
            headline = "Waiting for the next passage to load",
            detail = mapped ?: "Load the next page or retry.",
            primaryLabel = "Retry",
            primaryAction = ListenBlockerAction.RetryPlayback,
        )
        ListenPlaybackStatus.PausedForPrivacy -> ListenBlocker(
            kind = ListenBlockerKind.PlaybackFault,
            headline = "Narration paused for privacy",
            detail = mapped ?: "Playback is paused until the audio route is safe.",
            primaryLabel = "Check again",
            primaryAction = ListenBlockerAction.RefreshEnvironment,
        )
        ListenPlaybackStatus.PausedForFocus -> ListenBlocker(
            kind = ListenBlockerKind.PlaybackFault,
            headline = "Narration paused for audio focus",
            detail = mapped ?: "Another app has audio focus. Tap Play in Reader to resume.",
        )
        ListenPlaybackStatus.Paused -> when (pauseReason) {
            ListenPauseReason.FocusLost, ListenPauseReason.FocusDenied -> ListenBlocker(
                kind = ListenBlockerKind.PlaybackFault,
                headline = "Narration paused for audio focus",
                detail = mapped ?: "Tap Play in Reader to resume.",
            )
            ListenPauseReason.RevisionChanged,
            ListenPauseReason.NetworkLost,
            ListenPauseReason.AccessLost,
            -> ListenBlocker(
                kind = ListenBlockerKind.PlaybackFault,
                headline = "Narration paused",
                detail = mapped ?: "Tap Play in Reader to try again.",
            )
            else -> null
        }
        else -> null
    }
}

internal fun listenLocaleDisplayName(localeTag: String): String {
    val normalized = normalizeLocaleTag(localeTag)
    if (normalized.isEmpty()) return ""
    val locale = Locale.forLanguageTag(normalized)
    val language = locale.getDisplayLanguage(Locale.ENGLISH).ifBlank {
        normalized.substringBefore('-')
    }
    val country = locale.getDisplayCountry(Locale.ENGLISH)
    return if (country.isNotBlank()) "$language ($country)" else language
}

internal fun listenVoiceStableSuffix(route: SpeechRoute): String {
    var hash = -3750763034362895579L
    for (byte in routeKey(route).toByteArray(Charsets.UTF_8)) {
        hash = hash xor (byte.toLong() and 0xffL)
        hash *= 1099511628211L
    }
    return java.lang.Long.toUnsignedString(hash, 36)
        .uppercase(Locale.ROOT)
        .take(6)
        .padEnd(6, '0')
}

internal fun listenVoicePeers(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    preferences: ListenPreferences,
): List<SpeechRoute> {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return emptyList()
    val installed = engines
        .filter { it.state == SpeechEngineState.Ready }
        .flatMap { engine -> engine.voices.map { it.toRoute() } }
    val saved = preferences.routesByLanguage.values
        .flatMap { entries -> entries.map { it.route } }
    return (installed + saved)
        .filter { speechLanguageMatches(it.localeTag, locale) }
        .map { it.copy(localeTag = normalizeLocaleTag(it.localeTag)) }
        .distinctBy(::routeKey)
}

internal fun listenVoiceLabel(route: SpeechRoute, peers: List<SpeechRoute>): String {
    val region = listenLocaleDisplayName(route.localeTag).ifBlank { normalizeLocaleTag(route.localeTag) }
    val locale = normalizeLocaleTag(route.localeTag)
    val all = (peers + route).distinctBy(::routeKey)
    val hasSameLocalePeer = all.count { normalizeLocaleTag(it.localeTag) == locale } > 1
    return if (hasSameLocalePeer) "$region · ${listenVoiceStableSuffix(route)}" else region
}

internal data class ListenVoiceOption(
    val route: SpeechRoute,
    val routeKey: String,
    val label: String,
    val regionLabel: String,
    val detail: String,
    val isCurrent: Boolean,
    val isDraft: Boolean,
)

internal fun listenInstalledEligibleLocalGoogleRoutes(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
): List<SpeechRoute> {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return emptyList()
    val google = engines.firstOrNull { it.enginePackage == GOOGLE_TTS_PACKAGE } ?: return emptyList()
    if (google.state != SpeechEngineState.Ready || !google.isSystemDefault) return emptyList()
    return google.voices
        .asSequence()
        .filter { !it.networkRequired && speechLanguageMatches(it.localeTag, locale) }
        .map { it.toRoute() }
        .filter { evaluateSourceNarrativePolicy(DefaultListenSourcePolicy, it) == SourceNarrativeDecision.Allowed }
        .distinctBy(::routeKey)
        .sortedWith(
            compareBy<SpeechRoute>(
                { if (normalizeLocaleTag(it.localeTag) == locale) 0 else 1 },
                { normalizeLocaleTag(it.localeTag) },
                { it.voiceName },
            ),
        )
        .toList()
}

internal fun listenVoiceOptions(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
    currentRouteKey: String?,
    draftRouteKey: String?,
): List<ListenVoiceOption> {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return emptyList()
    val installed = listenInstalledEligibleLocalGoogleRoutes(locale, engines)
    val installedByKey = installed.associateBy(::routeKey)
    val routes = if (hasStoredPreferenceEntries(preferences, locale)) {
        preferences.entriesFor(locale)
            .asSequence()
            .filter { it.enabled }
            .mapNotNull { installedByKey[routeKey(it.route)] }
            .filter { routeAuthorizationIssue(it, consent) == null }
            .distinctBy(::routeKey)
            .toList()
    } else {
        installed.filter { routeAuthorizationIssue(it, consent) == null }
    }
    val peers = listenVoicePeers(locale, engines, preferences)
    return routes.map { route ->
        val key = routeKey(route)
        val label = listenVoiceLabel(route, peers)
        ListenVoiceOption(
            route = route,
            routeKey = key,
            label = label,
            regionLabel = listenLocaleDisplayName(route.localeTag).ifBlank { normalizeLocaleTag(route.localeTag) },
            detail = listenProviderLocalityLabel(route),
            isCurrent = key == currentRouteKey,
            isDraft = key == draftRouteKey,
        )
    }
}

internal data class ListenVoicePickerState(
    val localeTag: String,
    val options: List<ListenVoiceOption>,
    val currentRoute: SpeechRoute?,
    val currentLabel: String?,
    val currentKey: String?,
    val draftRoute: SpeechRoute?,
    val draftLabel: String?,
    val draftRouteKey: String?,
    val draftEligible: Boolean,
    val canUseVoice: Boolean,
    val staleDraft: Boolean,
    val emptyMessage: String?,
)

internal fun listenVoicePickerEmptyMessage(localeTag: String): String {
    val localeName = listenLocaleDisplayName(localeTag).ifBlank { normalizeLocaleTag(localeTag) }
    return "No eligible downloaded Google voices for ${localeName.ifBlank { "this language" }}."
}

internal fun listenVoicePickerState(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
    draftRouteKey: String?,
    liveRouteKey: String? = null,
): ListenVoicePickerState {
    val locale = normalizeLocaleTag(localeTag)
    val currentRoute = listenDisplayedNarratableRoute(locale, engines, consent, preferences, liveRouteKey)
    val currentKey = currentRoute?.let(::routeKey)
    val options = listenVoiceOptions(
        localeTag = locale,
        engines = engines,
        consent = consent,
        preferences = preferences,
        currentRouteKey = currentKey,
        draftRouteKey = draftRouteKey,
    )
    val peers = listenVoicePeers(locale, engines, preferences)
    val draftOption = options.firstOrNull { it.routeKey == draftRouteKey }
    val draftRoute = draftOption?.route
    val draftLabel = draftRoute?.let { listenVoiceLabel(it, peers) }
    val staleDraft = draftRouteKey != null && draftOption == null
    val canUseVoice = draftRoute != null && draftRouteKey != currentKey
    return ListenVoicePickerState(
        localeTag = locale,
        options = options,
        currentRoute = currentRoute,
        currentLabel = currentRoute?.let { listenVoiceLabel(it, peers) },
        currentKey = currentKey,
        draftRoute = draftRoute,
        draftLabel = draftLabel,
        draftRouteKey = draftRoute?.let(::routeKey),
        draftEligible = draftRoute != null,
        canUseVoice = canUseVoice,
        staleDraft = staleDraft,
        emptyMessage = if (options.isEmpty()) listenVoicePickerEmptyMessage(locale) else null,
    )
}

internal fun listenAddableNarrativeRoutes(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
): List<SpeechRoute> {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return emptyList()
    if (!hasStoredPreferenceEntries(preferences, locale)) return emptyList()
    val entries = ensurePreferenceEntries(preferences, locale, engines, consent)
    val existing = entries.map { routeKey(it.route) }.toSet()
    return listenInstalledEligibleLocalGoogleRoutes(locale, engines)
        .filter { routeKey(it) !in existing && listenCanAddNarrativeRoute(it, engines, consent) }
}

internal fun listenSampleOnlyRoutes(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
): List<SpeechRoute> {
    val locale = normalizeLocaleTag(localeTag)
    if (locale.isEmpty()) return emptyList()
    return engines
        .filter { it.state == SpeechEngineState.Ready }
        .flatMap { it.voices }
        .map { it.toRoute() }
        .filter { speechLanguageMatches(it.localeTag, locale) }
        .distinctBy(::routeKey)
        .filter { route ->
            val engine = engines.firstOrNull { it.enginePackage == route.enginePackage }
            val storyEligible = route.enginePackage == GOOGLE_TTS_PACKAGE &&
                !route.networkRequired &&
                engine?.state == SpeechEngineState.Ready &&
                engine.isSystemDefault &&
                evaluateSourceNarrativePolicy(DefaultListenSourcePolicy, route) == SourceNarrativeDecision.Allowed
            !storyEligible
        }
}

internal data class ListenVoiceApplyFeedback(
    val closePicker: Boolean,
    val message: String?,
    val revalidate: Boolean,
)

internal fun listenVoiceApplyFeedback(
    outcome: ListenVoiceApplyOutcome,
    saveError: String? = null,
): ListenVoiceApplyFeedback = when (outcome) {
    ListenVoiceApplyOutcome.Applied -> ListenVoiceApplyFeedback(
        closePicker = true,
        message = LISTEN_VOICE_CHANGED_MESSAGE,
        revalidate = false,
    )
    ListenVoiceApplyOutcome.Unchanged -> ListenVoiceApplyFeedback(
        closePicker = true,
        message = LISTEN_VOICE_UNCHANGED_MESSAGE,
        revalidate = false,
    )
    ListenVoiceApplyOutcome.Invalid -> ListenVoiceApplyFeedback(
        closePicker = false,
        message = LISTEN_VOICE_STALE_DETAIL,
        revalidate = true,
    )
    ListenVoiceApplyOutcome.SaveFailed -> ListenVoiceApplyFeedback(
        closePicker = false,
        message = saveError?.takeIf { it.isNotBlank() } ?: LISTEN_VOICE_SAVE_FAILED_FALLBACK,
        revalidate = false,
    )
}
