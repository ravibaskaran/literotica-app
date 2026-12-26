package com.litapp.listen

/**
 * Android's public TextToSpeech API does not expose the engine actually bound to an
 * instance: getDefaultEngine() returns the user's system default, and the public
 * constructor falls back to the default engine when the requested one cannot bind.
 * The only public constraint we can apply before narrative speech is therefore to
 * require that the requested package is the user's current system default engine.
 * Non-default engines remain usable for neutral voice previews only, with the
 * platform limitation surfaced in listening settings and errors.
 */
enum class ProviderRecipientConstraint {
    SystemDefaultRequested,
    NonDefaultRequested,
    Unknown,
}

fun recipientConstraint(requestedPackage: String, systemDefaultPackage: String?): ProviderRecipientConstraint {
    val requested = requestedPackage.trim()
    val default = systemDefaultPackage?.trim().orEmpty()
    if (requested.isEmpty()) return ProviderRecipientConstraint.Unknown
    if (default.isEmpty()) return ProviderRecipientConstraint.Unknown
    return if (requested == default) {
        ProviderRecipientConstraint.SystemDefaultRequested
    } else {
        ProviderRecipientConstraint.NonDefaultRequested
    }
}

fun isRecipientConstrainedForNarrative(constraint: ProviderRecipientConstraint): Boolean =
    constraint == ProviderRecipientConstraint.SystemDefaultRequested

/** Explicit fail-closed categories for why a speak request cannot be treated as a safe recipient. */
enum class ProviderSpeakRejection {
    None,
    NotInitialized,
    PackageChanged,
    SystemDefaultUnknown,
    DefaultEngineChanged,
    NotSystemDefault,
}

fun providerSpeakRejection(
    initialized: Boolean,
    requestedPackage: String?,
    routePackage: String,
    systemDefaultAtInit: String?,
    currentSystemDefault: String?,
): ProviderSpeakRejection {
    if (!initialized) return ProviderSpeakRejection.NotInitialized
    val requested = requestedPackage?.trim().orEmpty()
    if (requested.isEmpty()) return ProviderSpeakRejection.NotInitialized
    if (routePackage.trim() != requested) return ProviderSpeakRejection.PackageChanged
    val current = currentSystemDefault?.trim().orEmpty()
    if (current.isEmpty()) return ProviderSpeakRejection.SystemDefaultUnknown
    if (current == requested) return ProviderSpeakRejection.None
    val atInit = systemDefaultAtInit?.trim().orEmpty()
    return if (atInit.isNotEmpty() && atInit == requested) {
        ProviderSpeakRejection.DefaultEngineChanged
    } else {
        ProviderSpeakRejection.NotSystemDefault
    }
}

// Neutral previews may use a non-default/unknown default engine, but must still match the
// initialized package; narrative prose requires ProviderSpeakRejection.None.
fun isProviderRequestBlocked(rejection: ProviderSpeakRejection, allowUnverifiedProvider: Boolean): Boolean =
    when (rejection) {
        ProviderSpeakRejection.None -> false
        ProviderSpeakRejection.NotInitialized,
        ProviderSpeakRejection.PackageChanged,
        -> true
        ProviderSpeakRejection.SystemDefaultUnknown,
        ProviderSpeakRejection.DefaultEngineChanged,
        ProviderSpeakRejection.NotSystemDefault,
        -> !allowUnverifiedProvider
    }

fun voiceMarkedNotInstalled(features: Set<String>?, notInstalledFeature: String): Boolean {
    if (notInstalledFeature.isEmpty()) return false
    return features?.any { it == notInstalledFeature } == true
}

data class SpeechVoiceMatchCandidate(
    val name: String?,
    val localeTag: String?,
    val networkRequired: Boolean?,
    val features: Set<String>?,
)

/**
 * Public Voice objects do not expose their engine package. Match every available identity
 * field so a same-named substitute with another locale, network mode or install state fails closed.
 */
fun voiceMatchesRoute(
    candidate: SpeechVoiceMatchCandidate,
    route: SpeechRoute,
    notInstalledFeature: String,
): Boolean {
    val name = candidate.name
    if (name.isNullOrBlank() || name != route.voiceName) return false
    val candidateLocale = normalizeLocaleTag(candidate.localeTag.orEmpty())
    val routeLocale = normalizeLocaleTag(route.localeTag)
    if (candidateLocale.isEmpty() || candidateLocale != routeLocale) return false
    if (candidate.networkRequired == null || candidate.networkRequired != route.networkRequired) return false
    if (voiceMarkedNotInstalled(candidate.features, notInstalledFeature)) return false
    return true
}

data class CatalogVoiceSnapshot(
    val name: String?,
    val localeTag: String?,
    val networkRequired: Boolean?,
    val notInstalled: Boolean,
    val quality: Int = 0,
    val latency: Int = 0,
)

/** Filters unusable catalog voices; unknown network mode defaults to network-required (fail closed). */
fun catalogVoice(
    enginePackage: String,
    engineLabel: String,
    snapshot: CatalogVoiceSnapshot,
): SpeechVoice? {
    val name = snapshot.name
    val locale = normalizeLocaleTag(snapshot.localeTag.orEmpty())
    if (name.isNullOrBlank() || locale.isEmpty() || snapshot.notInstalled) return null
    return SpeechVoice(
        enginePackage = enginePackage,
        engineLabel = engineLabel,
        voiceName = name,
        localeTag = locale,
        networkRequired = snapshot.networkRequired ?: true,
        quality = snapshot.quality,
        latency = snapshot.latency,
    )
}

/** Ready only when voices exist and the requested locale is represented. */
fun catalogEngineState(
    voices: List<SpeechVoice>,
    localeTag: String?,
): SpeechEngineState = when {
    voices.isEmpty() -> SpeechEngineState.MissingData
    localeTag != null && voices.none { speechLanguageMatches(it.localeTag, localeTag) } ->
        SpeechEngineState.UnsupportedLanguage
    else -> SpeechEngineState.Ready
}

/** Explicit system-default flag; unknown/blank defaults never match. */
fun engineIsSystemDefault(enginePackage: String, systemDefaultPackage: String?): Boolean {
    val engine = enginePackage.trim()
    val default = systemDefaultPackage?.trim().orEmpty()
    return engine.isNotEmpty() && default.isNotEmpty() && engine == default
}
