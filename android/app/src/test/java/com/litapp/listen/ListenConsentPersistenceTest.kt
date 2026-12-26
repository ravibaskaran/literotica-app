package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeConsentDisk(
    var storedConsent: ListenConsentState = ListenConsentState(),
    var pendingMarker: String? = null,
) : ConsentPersistenceWriter {
    var failMarkerWrite = false
    var failConsentWrite = false
    var failMarkerClear = false
    var markerWrites = 0
    var consentWrites = 0
    var markerClears = 0
    val writeOrder = mutableListOf<String>()

    fun readEffective(): ListenConsentState = mergePendingRevocation(storedConsent, pendingMarker)

    fun save(next: ListenConsentState): ConsentSaveOutcome =
        persistConsentChange(previous = readEffective(), next = next, writer = this)

    override fun writePendingMarker(marker: String): Boolean {
        markerWrites += 1
        writeOrder += "marker"
        if (failMarkerWrite) return false
        pendingMarker = marker
        return true
    }

    override fun writeConsent(consent: ListenConsentState): Boolean {
        consentWrites += 1
        writeOrder += "consent"
        if (failConsentWrite) return false
        storedConsent = consent
        return true
    }

    override fun clearPendingMarker(): Boolean {
        writeOrder += "clear"
        if (pendingMarker == null) return true
        markerClears += 1
        if (failMarkerClear) return false
        pendingMarker = null
        return true
    }
}

class ListenConsentPersistenceTest {
    private val onlineGoogle = ListenConsentState(
        approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
        networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE),
        localOnly = false,
    )
    private val localGoogle = ListenConsentState(
        approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
        networkApprovedEngines = emptySet(),
        localOnly = true,
    )
    private val revokedGoogle = ListenConsentState(
        approvedEngines = emptySet(),
        networkApprovedEngines = emptySet(),
        localOnly = false,
    )

    @Test
    fun defaultReadWithNoStoredDataIsDenyAll() {
        val disk = FakeConsentDisk()
        assertEquals(ListenConsentState(), disk.readEffective())
        assertTrue(disk.readEffective().localOnly)
        assertTrue(disk.readEffective().approvedEngines.isEmpty())
        assertTrue(disk.readEffective().networkApprovedEngines.isEmpty())
    }

    @Test
    fun narrowingCoversRevocationNetworkRemovalAndLocalOnlyOn() {
        assertTrue(consentIsNarrowing(onlineGoogle, revokedGoogle))
        assertTrue(consentIsNarrowing(onlineGoogle, localGoogle))
        assertTrue(consentIsNarrowing(onlineGoogle, onlineGoogle.copy(networkApprovedEngines = emptySet())))
        assertTrue(consentIsNarrowing(onlineGoogle, onlineGoogle.copy(localOnly = true)))
        assertFalse(consentIsNarrowing(onlineGoogle, onlineGoogle))
        assertFalse(consentIsNarrowing(localGoogle, onlineGoogle))
        assertFalse(
            consentIsNarrowing(
                localGoogle,
                localGoogle.copy(approvedEngines = localGoogle.approvedEngines + "com.example.tts"),
            ),
        )
        assertTrue(
            consentIsNarrowing(
                onlineGoogle,
                ListenConsentState(
                    approvedEngines = setOf("com.example.tts"),
                    networkApprovedEngines = emptySet(),
                    localOnly = false,
                ),
            ),
        )
    }

    @Test
    fun effectiveConsentIntersectsGrantsAndIsMonotonic() {
        assertEquals(onlineGoogle, effectiveConsent(onlineGoogle, null))
        assertEquals(revokedGoogle, effectiveConsent(onlineGoogle, revokedGoogle))
        assertEquals(localGoogle, effectiveConsent(onlineGoogle, localGoogle))
        assertEquals(localGoogle, effectiveConsent(localGoogle, onlineGoogle))
        assertEquals(ListenConsentState(), effectiveConsent(onlineGoogle, ListenConsentState()))

        val mixedStored = ListenConsentState(
            approvedEngines = setOf("com.example.a", "com.example.b"),
            networkApprovedEngines = setOf("com.example.a"),
            localOnly = false,
        )
        val mixedPending = ListenConsentState(
            approvedEngines = setOf("com.example.b", "com.example.c"),
            networkApprovedEngines = emptySet(),
            localOnly = true,
        )
        assertEquals(
            ListenConsentState(
                approvedEngines = setOf("com.example.b"),
                networkApprovedEngines = emptySet(),
                localOnly = true,
            ),
            effectiveConsent(mixedStored, mixedPending),
        )
    }

    @Test
    fun pendingMarkerRoundTripsAndMalformedValuesDecodeNull() {
        val consent = ListenConsentState(
            approvedEngines = setOf(GOOGLE_TTS_PACKAGE, "com.example.tts|odd"),
            networkApprovedEngines = setOf("com.example.tts|odd"),
            localOnly = false,
        )
        val encoded = encodePendingRevocation(consent)
        assertEquals(consent, decodePendingRevocation(encoded))
        assertEquals(ListenConsentState(), decodePendingRevocation(encodePendingRevocation(ListenConsentState())))

        assertNull(decodePendingRevocation(null))
        assertNull(decodePendingRevocation(""))
        assertNull(decodePendingRevocation("not-a-marker"))
        assertNull(decodePendingRevocation(encoded.substringBeforeLast('|') + "|2"))
        assertNull(decodePendingRevocation(encoded.substringBeforeLast('|')))
        assertNull(decodePendingRevocation("$encoded|extra"))
        assertNull(decodePendingRevocation("wrong|AA|AA|1"))
        assertNull(decodePendingRevocation("litapp-pending-revocation-v1|%%%|AA|1"))
        assertNull(decodePendingRevocation("litapp-pending-revocation-v1|Cg|Cg|1"))
    }

    @Test
    fun absentMarkerKeepsStoredGrantWhileMalformedMarkerFailsClosed() {
        assertEquals(onlineGoogle, mergePendingRevocation(onlineGoogle, null))
        assertEquals(ListenConsentState(), mergePendingRevocation(onlineGoogle, "corrupt"))
        assertEquals(revokedGoogle, mergePendingRevocation(onlineGoogle, encodePendingRevocation(revokedGoogle)))
    }

    @Test
    fun failedGrantKeepsPreviousGrantWithoutWritingMarker() {
        val disk = FakeConsentDisk(storedConsent = onlineGoogle)
        disk.failConsentWrite = true
        val granted = onlineGoogle.copy(approvedEngines = onlineGoogle.approvedEngines + "com.example.tts")

        val outcome = disk.save(granted)

        assertFalse(outcome.saved)
        assertFalse(outcome.narrowing)
        assertEquals(onlineGoogle, outcome.failClosedConsent)
        assertEquals(0, disk.markerWrites)
        assertNull(disk.pendingMarker)
        assertEquals(onlineGoogle, disk.readEffective())

        disk.failConsentWrite = false
        val retry = disk.save(granted)
        assertTrue(retry.saved)
        assertEquals(granted, disk.storedConsent)
        assertEquals(granted, disk.readEffective())
        assertNull(disk.pendingMarker)
        assertEquals(listOf("consent", "clear"), disk.writeOrder.takeLast(2))
    }

    @Test
    fun failedRevocationSuppressesImmediatelyAndSurvivesRestart() {
        val disk = FakeConsentDisk(storedConsent = onlineGoogle)
        disk.failConsentWrite = true

        val outcome = disk.save(revokedGoogle)

        assertFalse(outcome.saved)
        assertTrue(outcome.narrowing)
        assertEquals(revokedGoogle, outcome.failClosedConsent)
        assertEquals(1, disk.markerWrites)
        assertTrue(disk.pendingMarker != null)
        assertEquals(onlineGoogle, disk.storedConsent)
        assertEquals(revokedGoogle, disk.readEffective())
        assertTrue(disk.writeOrder.indexOf("marker") < disk.writeOrder.indexOf("consent"))
        assertEquals("consent", disk.writeOrder.last())

        val restarted = FakeConsentDisk(
            storedConsent = disk.storedConsent,
            pendingMarker = disk.pendingMarker,
        )
        assertEquals(revokedGoogle, restarted.readEffective())

        disk.failConsentWrite = false
        val retry = disk.save(revokedGoogle)
        assertTrue(retry.saved)
        assertNull(disk.pendingMarker)
        assertEquals(revokedGoogle, disk.storedConsent)
        assertEquals(revokedGoogle, disk.readEffective())
        assertTrue(disk.writeOrder.indexOf("clear") > disk.writeOrder.indexOf("consent"))
    }

    @Test
    fun failedNarrowingWithMixedChangesWithholdsNewGrantsToo() {
        val previous = ListenConsentState(
            approvedEngines = setOf(GOOGLE_TTS_PACKAGE, "com.example.a"),
            networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE),
            localOnly = false,
        )
        val mixed = ListenConsentState(
            approvedEngines = setOf(GOOGLE_TTS_PACKAGE, "com.example.b"),
            networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE),
            localOnly = false,
        )
        val expectedFailClosed = ListenConsentState(
            approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
            networkApprovedEngines = setOf(GOOGLE_TTS_PACKAGE),
            localOnly = false,
        )
        val disk = FakeConsentDisk(storedConsent = previous)
        disk.failConsentWrite = true

        val outcome = disk.save(mixed)

        assertFalse(outcome.saved)
        assertTrue(outcome.narrowing)
        assertEquals(expectedFailClosed, outcome.failClosedConsent)
        assertEquals(expectedFailClosed, disk.readEffective())
        assertEquals(expectedFailClosed, FakeConsentDisk(disk.storedConsent, disk.pendingMarker).readEffective())
    }

    @Test
    fun failedMarkerWriteStillSavesWhenConsentCommitSucceeds() {
        val disk = FakeConsentDisk(storedConsent = onlineGoogle)
        disk.failMarkerWrite = true

        val outcome = disk.save(revokedGoogle)

        assertTrue(outcome.saved)
        assertEquals(revokedGoogle, disk.storedConsent)
        assertNull(disk.pendingMarker)
        assertEquals(revokedGoogle, disk.readEffective())
    }

    @Test
    fun clearFailureReportsUnsavedAndKeepsStaleMarkerFailClosed() {
        val disk = FakeConsentDisk(storedConsent = onlineGoogle)
        disk.failMarkerClear = true

        val outcome = disk.save(revokedGoogle)

        assertFalse(outcome.saved)
        assertTrue(outcome.narrowing)
        assertEquals(revokedGoogle, outcome.failClosedConsent)
        assertEquals(revokedGoogle, disk.storedConsent)
        assertTrue(disk.pendingMarker != null)
        assertEquals(revokedGoogle, disk.readEffective())

        disk.failMarkerClear = false
        val retry = disk.save(revokedGoogle)
        assertTrue(retry.saved)
        assertNull(disk.pendingMarker)
        assertEquals(revokedGoogle, disk.readEffective())
    }

    @Test
    fun staleMarkerFromFailedClearCapsLaterGrantUntilClearSucceeds() {
        val disk = FakeConsentDisk(storedConsent = revokedGoogle, pendingMarker = encodePendingRevocation(revokedGoogle))
        disk.failMarkerClear = true

        val outcome = disk.save(onlineGoogle)

        assertFalse(outcome.saved)
        assertFalse(outcome.narrowing)
        assertEquals(revokedGoogle, outcome.failClosedConsent)
        assertEquals(onlineGoogle, disk.storedConsent)
        assertEquals(revokedGoogle, disk.readEffective())

        disk.failMarkerClear = false
        val retry = disk.save(onlineGoogle)
        assertTrue(retry.saved)
        assertNull(disk.pendingMarker)
        assertEquals(onlineGoogle, disk.readEffective())
    }

    @Test
    fun grantWithNoPendingMarkerDoesNotDependOnMarkerClear() {
        val disk = FakeConsentDisk(storedConsent = localGoogle)
        disk.failMarkerClear = true

        val outcome = disk.save(onlineGoogle)

        assertTrue(outcome.saved)
        assertFalse(outcome.narrowing)
        assertEquals(onlineGoogle, disk.storedConsent)
        assertNull(disk.pendingMarker)
        assertEquals(onlineGoogle, disk.readEffective())
    }

    @Test
    fun staleMarkerAloneNeverWidensStoredConsent() {
        val staleWideMarker = encodePendingRevocation(onlineGoogle)
        assertEquals(localGoogle, mergePendingRevocation(localGoogle, staleWideMarker))
        assertEquals(
            ListenConsentState(),
            mergePendingRevocation(ListenConsentState(), staleWideMarker),
        )
    }
}
