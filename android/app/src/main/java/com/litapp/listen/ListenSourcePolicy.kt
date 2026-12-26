package com.litapp.listen

import com.litapp.data.Block
import com.litapp.data.Chapter

enum class SourceNarrativeDecision { Allowed, NeutralPreviewOnly, Prohibited }

data class ListenSourcePolicy(
    val allowsNarration: Boolean = true,
    val allowsOnDeviceSynthesis: Boolean = true,
    val allowsOffDeviceProcessing: Boolean = false,
    val allowsExternalEngineProcessing: Boolean = false,
    val evidenceNeeded: String? = "Source permission for off-device or third-party speech processing is not recorded.",
)

// Owner decision: no approved source permission permits off-device Google network TTS or
// external-engine narrative, so production stays local-Google-only until evidence exists.
val ProductionListenSourcePolicy: ListenSourcePolicy = ListenSourcePolicy(
    allowsNarration = true,
    allowsOnDeviceSynthesis = true,
    allowsOffDeviceProcessing = false,
    allowsExternalEngineProcessing = false,
    evidenceNeeded = "Source permission for off-device or third-party speech processing is not recorded.",
)

val DefaultListenSourcePolicy: ListenSourcePolicy = ProductionListenSourcePolicy

fun productionListenSourcePolicy(): ListenSourcePolicy = ProductionListenSourcePolicy

/**
 * Production seam for Reader/AppState documents. Callers cannot pass a permissive policy here,
 * and tests exercise this factory instead of only constructing ListenDocument with a test policy.
 */
fun productionListenDocument(
    workId: String,
    revisionId: Long,
    blockCount: Long,
    partial: Boolean,
    pagesDone: Int,
    pagesTotal: Int,
    loadedBlocks: Map<Long, Block>?,
    chapters: List<Chapter> = emptyList(),
    languageTag: String = "en",
    readerEpoch: Long = 0L,
    loadBlock: (suspend (Long) -> Block?)? = null,
): ListenDocument = ListenDocument(
    workId = workId,
    revisionId = revisionId,
    blockCount = blockCount,
    partial = partial,
    pagesDone = pagesDone,
    pagesTotal = pagesTotal,
    loadedBlocks = loadedBlocks,
    chapters = chapters,
    languageTag = languageTag,
    readerEpoch = readerEpoch,
    sourcePolicy = productionListenSourcePolicy(),
    loadBlock = loadBlock,
)

fun evaluateSourceNarrativePolicy(policy: ListenSourcePolicy, route: SpeechRoute): SourceNarrativeDecision {
    if (!policy.allowsNarration) return SourceNarrativeDecision.Prohibited
    if (!policy.allowsOnDeviceSynthesis) return SourceNarrativeDecision.Prohibited
    val externalEngine = route.enginePackage != GOOGLE_TTS_PACKAGE
    if (!route.networkRequired && !externalEngine) return SourceNarrativeDecision.Allowed
    val offDeviceAllowed = !route.networkRequired || policy.allowsOffDeviceProcessing
    val externalEngineAllowed = !externalEngine || policy.allowsExternalEngineProcessing
    return if (offDeviceAllowed && externalEngineAllowed) {
        SourceNarrativeDecision.Allowed
    } else {
        SourceNarrativeDecision.NeutralPreviewOnly
    }
}
