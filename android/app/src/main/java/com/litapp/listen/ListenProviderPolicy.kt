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

fun voiceMarkedNotInstalled(features: Set<String>?, notInstalledFeature: String): Boolean {
    if (notInstalledFeature.isEmpty()) return false
    return features?.any { it == notInstalledFeature } == true
}
