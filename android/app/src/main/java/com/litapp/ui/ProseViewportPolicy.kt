package com.litapp.ui

import com.litapp.core.proseCandidateIsCurrent
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flow

internal data class ProseViewportCandidate(val ordinal: Long, val utf16Offset: Long)

/** Ignore the unchanged viewport until the reader actually scrolls after an effect restart. */
internal class ProseViewportSampleGate {
    private var baseline: ProseViewportCandidate? = null
    private var hasBaseline = false
    private var moved = false

    fun accept(candidate: ProseViewportCandidate?): Boolean {
        if (candidate == null) return false
        if (!hasBaseline) {
            baseline = candidate
            hasBaseline = true
            return false
        }
        if (!moved && candidate == baseline) return false
        moved = true
        return true
    }
}

internal fun shouldCommitProseCandidate(
    candidate: ProseViewportCandidate?,
    lastCommitted: ProseViewportCandidate?,
): Boolean = candidate != null && candidate != lastCommitted

internal fun shouldCommitProseViewportSave(
    candidate: ProseViewportCandidate?,
    lastCommitted: ProseViewportCandidate?,
    capturedSelectionGeneration: Long,
    currentSelectionGeneration: Long,
): Boolean = proseCandidateIsCurrent(capturedSelectionGeneration, currentSelectionGeneration) &&
    shouldCommitProseCandidate(candidate, lastCommitted)

/**
 * Debounces only accepted prose viewport samples: candidates rejected by
 * [gate] (initial, programmatic, clamped or post-selection baselines) never
 * reach [onAccepted], debounce, or [onSave].
 */
@OptIn(FlowPreview::class)
internal suspend fun collectProseViewportSaves(
    candidates: Flow<ProseViewportCandidate?>,
    gate: ProseViewportSampleGate,
    debounceMillis: Long,
    onAccepted: (ProseViewportCandidate) -> Unit,
    onSave: suspend (ProseViewportCandidate) -> Unit,
) {
    flow {
        candidates.collect { candidate ->
            if (candidate != null && gate.accept(candidate)) {
                onAccepted(candidate)
                emit(candidate)
            }
        }
    }
        .debounce(debounceMillis)
        .collect { candidate ->
            onSave(candidate)
        }
}
