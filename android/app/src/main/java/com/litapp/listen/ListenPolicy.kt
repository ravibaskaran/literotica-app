package com.litapp.listen

const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
const val GOOGLE_ENGINE_LABEL = "Google Speech Recognition & Synthesis"
const val NEUTRAL_PREVIEW_PHRASE = "LitApp voice preview."

enum class SpeechEngineState { Ready, Absent, InitFailure, UnsupportedLanguage, MissingData }

enum class SpeechAvailabilityIssue {
    EngineAbsent,
    InitFailure,
    UnsupportedLanguage,
    MissingData,
    Offline,
    MissingVoice,
    NotApproved,
    NetworkNotApproved,
    LocalOnlyExcluded,
    Disabled,
    ProviderNotDefault,
}

data class SpeechVoice(
    val enginePackage: String,
    val engineLabel: String,
    val voiceName: String,
    val localeTag: String,
    val networkRequired: Boolean,
    val quality: Int = 0,
    val latency: Int = 0,
)

data class SpeechEngineInstall(
    val enginePackage: String,
    val engineLabel: String,
    val state: SpeechEngineState = SpeechEngineState.Ready,
    val voices: List<SpeechVoice> = emptyList(),
    /** True only when this package equals the user's current system default TTS engine. */
    val isSystemDefault: Boolean = false,
)

data class SpeechRoute(
    val enginePackage: String,
    val engineLabel: String,
    val voiceName: String,
    val localeTag: String,
    val networkRequired: Boolean,
)

fun SpeechVoice.toRoute(): SpeechRoute = SpeechRoute(
    enginePackage = enginePackage,
    engineLabel = engineLabel,
    voiceName = voiceName,
    localeTag = normalizeLocaleTag(localeTag),
    networkRequired = networkRequired,
)

fun routeKey(route: SpeechRoute): String = listOf(
    route.enginePackage,
    route.voiceName,
    normalizeLocaleTag(route.localeTag),
    if (route.networkRequired) "network" else "local",
).joinToString("|")

data class ListenConsentState(
    val approvedEngines: Set<String> = emptySet(),
    val networkApprovedEngines: Set<String> = emptySet(),
    val localOnly: Boolean = true,
)

enum class ListenConsentChoice { GoogleOnline, LocalOnly, Cancel }

/** Result of validating and applying a chosen narrative voice before any speech starts. */
enum class ListenVoiceApplyOutcome { Applied, Unchanged, Invalid, SaveFailed }

fun applyConsentChoice(current: ListenConsentState, choice: ListenConsentChoice): ListenConsentState = when (choice) {
    ListenConsentChoice.GoogleOnline -> current.copy(
        approvedEngines = current.approvedEngines + GOOGLE_TTS_PACKAGE,
        networkApprovedEngines = current.networkApprovedEngines + GOOGLE_TTS_PACKAGE,
        localOnly = false,
    )
    ListenConsentChoice.LocalOnly -> current.copy(
        approvedEngines = current.approvedEngines + GOOGLE_TTS_PACKAGE,
        networkApprovedEngines = emptySet(),
        localOnly = true,
    )
    ListenConsentChoice.Cancel -> current
}

fun approveEngine(consent: ListenConsentState, enginePackage: String): ListenConsentState {
    val engine = enginePackage.trim()
    if (engine.isEmpty()) return consent
    return consent.copy(approvedEngines = consent.approvedEngines + engine)
}

fun revokeEngine(consent: ListenConsentState, enginePackage: String): ListenConsentState {
    val engine = enginePackage.trim()
    return consent.copy(
        approvedEngines = consent.approvedEngines - engine,
        networkApprovedEngines = consent.networkApprovedEngines - engine,
    )
}

fun setNetworkApproval(consent: ListenConsentState, enginePackage: String, approved: Boolean): ListenConsentState {
    val engine = enginePackage.trim()
    if (engine.isEmpty()) return consent
    val network = if (approved) {
        consent.networkApprovedEngines + engine
    } else {
        consent.networkApprovedEngines - engine
    }
    return consent.copy(networkApprovedEngines = network)
}

fun setLocalOnly(consent: ListenConsentState, localOnly: Boolean): ListenConsentState =
    if (localOnly) {
        // Turning local-only on revokes prior online approvals; turning it off must not silently restore them.
        consent.copy(localOnly = true, networkApprovedEngines = emptySet())
    } else {
        consent.copy(localOnly = false)
    }

fun routeAuthorizationIssue(route: SpeechRoute, consent: ListenConsentState): SpeechAvailabilityIssue? {
    val engine = route.enginePackage.trim()
    return when {
        engine !in consent.approvedEngines -> SpeechAvailabilityIssue.NotApproved
        route.networkRequired && consent.localOnly -> SpeechAvailabilityIssue.LocalOnlyExcluded
        route.networkRequired && engine !in consent.networkApprovedEngines ->
            SpeechAvailabilityIssue.NetworkNotApproved
        else -> null
    }
}

fun isRouteAuthorized(route: SpeechRoute, consent: ListenConsentState): Boolean =
    routeAuthorizationIssue(route, consent) == null

data class ListenPreferenceEntry(val route: SpeechRoute, val enabled: Boolean = true)

data class ListenPreferences(
    val routesByLanguage: Map<String, List<ListenPreferenceEntry>> = emptyMap(),
    val rate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val follow: Boolean = false,
    val headphonesOnly: Boolean = false,
) {
    fun entriesFor(localeTag: String): List<ListenPreferenceEntry> {
        val normalized = normalizeLocaleTag(localeTag)
        if (normalized.isEmpty()) return emptyList()
        routesByLanguage[normalized]?.let { return it }
        return routesByLanguage.entries
            .firstOrNull { normalizeLocaleTag(it.key) == normalized }
            ?.value
            .orEmpty()
    }

    companion object {
        val Default = ListenPreferences()
    }
}

fun normalizeLocaleTag(tag: String): String {
    val cleaned = tag.trim().replace('_', '-')
    if (cleaned.isEmpty()) return ""
    return cleaned.split('-')
        .filter { it.isNotEmpty() }
        .mapIndexed { index, part ->
            when {
                index == 0 -> part.lowercase()
                part.length == 4 && part.all { it.isLetter() } ->
                    part.lowercase().replaceFirstChar { it.uppercase() }
                part.length == 2 && part.all { it.isLetter() } -> part.uppercase()
                else -> part.lowercase()
            }
        }
        .joinToString("-")
}

fun speechLanguageMatches(voiceLocaleTag: String, requestedLocaleTag: String): Boolean {
    val voice = normalizeLocaleTag(voiceLocaleTag)
    val requested = normalizeLocaleTag(requestedLocaleTag)
    if (voice.isEmpty() || requested.isEmpty()) return false
    return voice.substringBefore('-') == requested.substringBefore('-')
}

@Suppress("UNUSED_PARAMETER")
fun defaultPreferenceEntries(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
): List<ListenPreferenceEntry> {
    val requested = normalizeLocaleTag(localeTag)
    if (requested.isEmpty()) return emptyList()
    return engines
        .asSequence()
        .filter { it.state == SpeechEngineState.Ready }
        .flatMap { it.voices.asSequence() }
        .filter { it.enginePackage == GOOGLE_TTS_PACKAGE }
        .filter { speechLanguageMatches(it.localeTag, requested) }
        .groupBy { VoiceGroupKey(normalizeLocaleTag(it.localeTag), it.networkRequired) }
        .values
        .map { voices ->
            voices.minWithOrNull(
                compareBy<SpeechVoice>({ -it.quality }, { it.latency }, { it.voiceName }),
            ) ?: error("Empty voice group")
        }
        .sortedWith(
            compareBy<SpeechVoice>(
                { if (normalizeLocaleTag(it.localeTag) == requested) 0 else 1 },
                { if (it.networkRequired) 0 else 1 },
                { normalizeLocaleTag(it.localeTag) },
                { -it.quality },
                { it.latency },
                { it.voiceName },
            ),
        )
        .map { ListenPreferenceEntry(route = it.toRoute()) }
        .distinctBy { routeKey(it.route) }
        .toList()
}

private data class VoiceGroupKey(val localeTag: String, val networkRequired: Boolean)

fun hasStoredPreferenceEntries(preferences: ListenPreferences, localeTag: String): Boolean {
    val normalized = normalizeLocaleTag(localeTag)
    if (normalized.isEmpty()) return false
    return preferences.routesByLanguage.keys.any { normalizeLocaleTag(it) == normalized }
}

fun ensurePreferenceEntries(
    prefs: ListenPreferences,
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
): List<ListenPreferenceEntry> {
    return if (hasStoredPreferenceEntries(prefs, localeTag)) {
        prefs.entriesFor(localeTag)
    } else {
        defaultPreferenceEntries(localeTag, engines, consent)
    }
}

fun reorderPreference(
    entries: List<ListenPreferenceEntry>,
    fromIndex: Int,
    toIndex: Int,
): List<ListenPreferenceEntry> {
    if (fromIndex == toIndex || fromIndex !in entries.indices || toIndex !in entries.indices) return entries
    val reordered = entries.toMutableList()
    val moved = reordered.removeAt(fromIndex)
    reordered.add(toIndex, moved)
    return reordered
}

fun setPreferenceEnabled(
    entries: List<ListenPreferenceEntry>,
    key: String,
    enabled: Boolean,
): List<ListenPreferenceEntry> = entries.map { entry ->
    if (routeKey(entry.route) == key) entry.copy(enabled = enabled) else entry
}

fun removePreference(entries: List<ListenPreferenceEntry>, key: String): List<ListenPreferenceEntry> =
    entries.filterNot { routeKey(it.route) == key }

fun addPreference(entries: List<ListenPreferenceEntry>, route: SpeechRoute): List<ListenPreferenceEntry> =
    if (entries.any { routeKey(it.route) == routeKey(route) }) {
        entries
    } else {
        entries + ListenPreferenceEntry(route = route)
    }

data class ListenRouteCandidate(
    val route: SpeechRoute,
    val preferenceIndex: Int,
    val enabled: Boolean,
    val availability: SpeechAvailabilityIssue?,
    val authorized: Boolean,
    val isDefaultGoogleOnline: Boolean,
)

fun resolveRouteCandidates(
    localeTag: String,
    engines: List<SpeechEngineInstall>,
    consent: ListenConsentState,
    preferences: ListenPreferences,
    offline: Boolean = false,
): List<ListenRouteCandidate> {
    val normalizedLocale = normalizeLocaleTag(localeTag)
    if (normalizedLocale.isEmpty()) return emptyList()
    val entries = if (hasStoredPreferenceEntries(preferences, normalizedLocale)) {
        preferences.entriesFor(normalizedLocale)
    } else {
        defaultPreferenceEntries(normalizedLocale, engines, consent)
    }
    val seenRoutes = mutableSetOf<String>()
    return entries.mapIndexedNotNull { index, entry ->
        val key = routeKey(entry.route)
        if (!seenRoutes.add(key)) return@mapIndexedNotNull null
        val engine = engines.firstOrNull { it.enginePackage == entry.route.enginePackage }
        ListenRouteCandidate(
            route = entry.route,
            preferenceIndex = index,
            enabled = entry.enabled,
            availability = routeAvailability(entry, normalizedLocale, engine, consent, offline),
            authorized = routeAuthorizationIssue(entry.route, consent) == null,
            isDefaultGoogleOnline = entry.route.enginePackage == GOOGLE_TTS_PACKAGE &&
                entry.route.networkRequired &&
                speechLanguageMatches(entry.route.localeTag, normalizedLocale),
        )
    }
}

private fun routeAvailability(
    entry: ListenPreferenceEntry,
    localeTag: String,
    engine: SpeechEngineInstall?,
    consent: ListenConsentState,
    offline: Boolean,
): SpeechAvailabilityIssue? {
    val route = entry.route
    if (engine == null) return SpeechAvailabilityIssue.EngineAbsent
    when (engine.state) {
        SpeechEngineState.Ready -> Unit
        SpeechEngineState.Absent -> return SpeechAvailabilityIssue.EngineAbsent
        SpeechEngineState.InitFailure -> return SpeechAvailabilityIssue.InitFailure
        SpeechEngineState.UnsupportedLanguage -> return SpeechAvailabilityIssue.UnsupportedLanguage
        SpeechEngineState.MissingData -> return SpeechAvailabilityIssue.MissingData
    }
    if (!speechLanguageMatches(route.localeTag, localeTag)) return SpeechAvailabilityIssue.MissingVoice
    val key = routeKey(route)
    if (engine.voices.none { routeKey(it.toRoute()) == key }) return SpeechAvailabilityIssue.MissingVoice
    if (!engine.isSystemDefault) return SpeechAvailabilityIssue.ProviderNotDefault
    if (route.networkRequired && offline) return SpeechAvailabilityIssue.Offline
    if (!entry.enabled) return SpeechAvailabilityIssue.Disabled
    return routeAuthorizationIssue(route, consent)
}

fun usableRouteCandidates(candidates: List<ListenRouteCandidate>): List<ListenRouteCandidate> =
    candidates.filter { it.enabled && it.authorized && it.availability == null }

fun firstUsableRoute(candidates: List<ListenRouteCandidate>): ListenRouteCandidate? =
    usableRouteCandidates(candidates).firstOrNull()

fun issueLabel(issue: SpeechAvailabilityIssue?): String? = when (issue) {
    null -> null
    SpeechAvailabilityIssue.EngineAbsent -> "Engine not installed"
    SpeechAvailabilityIssue.InitFailure -> "Engine could not start"
    SpeechAvailabilityIssue.UnsupportedLanguage -> "Language not supported"
    SpeechAvailabilityIssue.MissingData -> "Voice data missing"
    SpeechAvailabilityIssue.Offline -> "Offline"
    SpeechAvailabilityIssue.MissingVoice -> "Voice unavailable"
    SpeechAvailabilityIssue.NotApproved -> "Engine not approved"
    SpeechAvailabilityIssue.NetworkNotApproved -> "Online use not approved"
    SpeechAvailabilityIssue.LocalOnlyExcluded -> "Local-only mode"
    SpeechAvailabilityIssue.Disabled -> "Disabled"
    SpeechAvailabilityIssue.ProviderNotDefault -> "Sample only; not the system speech engine"
}
