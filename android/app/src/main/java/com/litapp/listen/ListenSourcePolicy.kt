package com.litapp.listen

enum class SourceNarrativeDecision { Allowed, NeutralPreviewOnly, Prohibited }

data class ListenSourcePolicy(
    val allowsNarration: Boolean = true,
    val allowsOnDeviceSynthesis: Boolean = true,
    val allowsOffDeviceProcessing: Boolean = false,
    val allowsExternalEngineProcessing: Boolean = false,
    val evidenceNeeded: String? = "Source permission for off-device or third-party speech processing is not recorded.",
)

val DefaultListenSourcePolicy = ListenSourcePolicy()

fun evaluateSourceNarrativePolicy(policy: ListenSourcePolicy, route: SpeechRoute): SourceNarrativeDecision {
    if (!policy.allowsNarration) return SourceNarrativeDecision.Prohibited
    if (!policy.allowsOnDeviceSynthesis) return SourceNarrativeDecision.Prohibited
    if (route.networkRequired) {
        return if (policy.allowsOffDeviceProcessing) {
            SourceNarrativeDecision.Allowed
        } else {
            SourceNarrativeDecision.NeutralPreviewOnly
        }
    }
    if (route.enginePackage != GOOGLE_TTS_PACKAGE) {
        return if (policy.allowsExternalEngineProcessing) {
            SourceNarrativeDecision.Allowed
        } else {
            SourceNarrativeDecision.NeutralPreviewOnly
        }
    }
    return SourceNarrativeDecision.Allowed
}
