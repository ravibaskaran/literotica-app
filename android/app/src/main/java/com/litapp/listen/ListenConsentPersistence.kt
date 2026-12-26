package com.litapp.listen

import java.util.Base64

// Pure consent persistence rules. No Android imports so JVM tests can exercise
// failed grants, failed revocations, retries, restarts and stale markers.

private const val PENDING_MARKER_PREFIX = "litapp-pending-revocation-v1"
private const val PENDING_MARKER_PARTS = 4

/** True when [next] removes any prior grant or turns local-only on. */
fun consentIsNarrowing(previous: ListenConsentState, next: ListenConsentState): Boolean {
    if (previous.approvedEngines.any { it !in next.approvedEngines }) return true
    if (previous.networkApprovedEngines.any { it !in next.networkApprovedEngines }) return true
    return !previous.localOnly && next.localOnly
}

/** Intersects a stored grant with a pending revocation so a marker can only narrow access. */
fun effectiveConsent(consent: ListenConsentState, pending: ListenConsentState?): ListenConsentState {
    if (pending == null) return consent
    return ListenConsentState(
        approvedEngines = consent.approvedEngines intersect pending.approvedEngines,
        networkApprovedEngines = consent.networkApprovedEngines intersect pending.networkApprovedEngines,
        localOnly = consent.localOnly || pending.localOnly,
    )
}

fun encodePendingRevocation(consent: ListenConsentState): String {
    val approved = consent.approvedEngines.map { it.trim() }.filter { it.isNotEmpty() }.toSortedSet()
    val network = consent.networkApprovedEngines.map { it.trim() }.filter { it.isNotEmpty() }.toSortedSet()
    return listOf(
        PENDING_MARKER_PREFIX,
        encodeMarkerField(approved.joinToString("\n")),
        encodeMarkerField(network.joinToString("\n")),
        if (consent.localOnly) "1" else "0",
    ).joinToString("|")
}

/** Returns null for an absent or malformed marker; callers must treat a present marker fail-closed. */
fun decodePendingRevocation(raw: String?): ListenConsentState? {
    if (raw == null) return null
    val parts = raw.split('|')
    if (parts.size != PENDING_MARKER_PARTS || parts[0] != PENDING_MARKER_PREFIX) return null
    val localOnly = when (parts[3]) {
        "1" -> true
        "0" -> false
        else -> return null
    }
    val approved = decodeMarkerSet(parts[1]) ?: return null
    val network = decodeMarkerSet(parts[2]) ?: return null
    return ListenConsentState(
        approvedEngines = approved,
        networkApprovedEngines = network,
        localOnly = localOnly,
    )
}

/**
 * Merges a stored grant with a durable pending-revocation marker.
 * An absent marker leaves the stored grant alone; a malformed marker denies everything.
 */
fun mergePendingRevocation(storedConsent: ListenConsentState, rawMarker: String?): ListenConsentState {
    if (rawMarker == null) return storedConsent
    val pending = decodePendingRevocation(rawMarker) ?: return ListenConsentState()
    return effectiveConsent(storedConsent, pending)
}

interface ConsentPersistenceWriter {
    fun writePendingMarker(marker: String): Boolean
    fun writeConsent(consent: ListenConsentState): Boolean
    fun clearPendingMarker(): Boolean
}

data class ConsentSaveOutcome(
    val saved: Boolean,
    val narrowing: Boolean,
    val failClosedConsent: ListenConsentState,
)

/**
 * Durable save order: write the pending marker for a narrowing change, commit the consent,
 * then clear the marker only after the consent commit succeeds. A failed grant leaves the
 * previous grant in place. A failed revocation returns the narrower fail-closed consent and
 * leaves the marker so a restart cannot restore the broader grant.
 */
fun persistConsentChange(
    previous: ListenConsentState,
    next: ListenConsentState,
    writer: ConsentPersistenceWriter,
): ConsentSaveOutcome {
    val narrowing = consentIsNarrowing(previous, next)
    val failClosed = if (narrowing) effectiveConsent(previous, next) else previous
    val markerWritten = if (narrowing) {
        writer.writePendingMarker(encodePendingRevocation(failClosed))
    } else {
        true
    }
    if (!writer.writeConsent(next)) {
        return ConsentSaveOutcome(saved = false, narrowing = narrowing, failClosedConsent = failClosed)
    }
    // If the marker failed but the narrower consent commit succeeded, consent is already durable;
    // clear any stale marker instead of treating the save as a failure.
    if (narrowing && !markerWritten) {
        return ConsentSaveOutcome(
            saved = writer.clearPendingMarker(),
            narrowing = narrowing,
            failClosedConsent = failClosed,
        )
    }
    if (!writer.clearPendingMarker()) {
        return ConsentSaveOutcome(saved = false, narrowing = narrowing, failClosedConsent = failClosed)
    }
    return ConsentSaveOutcome(saved = true, narrowing = narrowing, failClosedConsent = next)
}

private fun encodeMarkerField(value: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

private fun decodeMarkerSet(value: String): Set<String>? {
    val decoded = runCatching {
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
    }.getOrNull() ?: return null
    if (decoded.isEmpty()) return emptySet()
    val items = decoded.split('\n')
    if (items.any { it.isBlank() }) return null
    return items.toSet()
}
