package com.litapp.listen

import com.litapp.data.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenSourcePolicyTest {

    private val googleLocalRoute = SpeechRoute(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "google-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val googleNetworkRoute = SpeechRoute(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "google-network",
        localeTag = "en-US",
        networkRequired = true,
    )
    private val externalLocalRoute = SpeechRoute(
        enginePackage = "com.example.tts",
        engineLabel = "Example TTS",
        voiceName = "external-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val externalNetworkRoute = externalLocalRoute.copy(
        voiceName = "external-network",
        networkRequired = true,
    )

    private fun assertDecision(
        policy: ListenSourcePolicy,
        googleLocal: SourceNarrativeDecision,
        googleNetwork: SourceNarrativeDecision,
        externalLocal: SourceNarrativeDecision,
        externalNetwork: SourceNarrativeDecision,
    ) {
        assertEquals("Google local", googleLocal, evaluateSourceNarrativePolicy(policy, googleLocalRoute))
        assertEquals("Google network", googleNetwork, evaluateSourceNarrativePolicy(policy, googleNetworkRoute))
        assertEquals("external local", externalLocal, evaluateSourceNarrativePolicy(policy, externalLocalRoute))
        assertEquals("external network", externalNetwork, evaluateSourceNarrativePolicy(policy, externalNetworkRoute))
    }

    @Test
    fun defaultPolicyAllowsLocalGoogleNarrativeOnly() {
        val policy = DefaultListenSourcePolicy
        assertTrue(policy.allowsNarration)
        assertTrue(policy.allowsOnDeviceSynthesis)
        assertFalse(policy.allowsOffDeviceProcessing)
        assertFalse(policy.allowsExternalEngineProcessing)
        assertNotNull(policy.evidenceNeeded)
        assertTrue(policy.evidenceNeeded!!.isNotBlank())

        assertDecision(
            policy,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
            externalLocal = SourceNarrativeDecision.NeutralPreviewOnly,
            externalNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
        )
    }

    @Test
    fun narrationDisabledProhibitsEveryRoute() {
        val policy = ListenSourcePolicy(
            allowsNarration = false,
            allowsOnDeviceSynthesis = true,
            allowsOffDeviceProcessing = true,
            allowsExternalEngineProcessing = true,
        )
        assertDecision(
            policy,
            googleLocal = SourceNarrativeDecision.Prohibited,
            googleNetwork = SourceNarrativeDecision.Prohibited,
            externalLocal = SourceNarrativeDecision.Prohibited,
            externalNetwork = SourceNarrativeDecision.Prohibited,
        )
    }

    @Test
    fun onDeviceSynthesisDisabledProhibitsEvenWhenOffDeviceAllowed() {
        val policy = ListenSourcePolicy(
            allowsOnDeviceSynthesis = false,
            allowsOffDeviceProcessing = true,
            allowsExternalEngineProcessing = true,
        )
        assertDecision(
            policy,
            googleLocal = SourceNarrativeDecision.Prohibited,
            googleNetwork = SourceNarrativeDecision.Prohibited,
            externalLocal = SourceNarrativeDecision.Prohibited,
            externalNetwork = SourceNarrativeDecision.Prohibited,
        )
    }

    @Test
    fun offDevicePermissionAloneAllowsGoogleNetworkButNotExternalNarrative() {
        val policy = ListenSourcePolicy(allowsOffDeviceProcessing = true)
        assertDecision(
            policy,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.Allowed,
            externalLocal = SourceNarrativeDecision.NeutralPreviewOnly,
            externalNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
        )
    }

    @Test
    fun externalEnginePermissionAloneAllowsExternalLocalOnly() {
        val policy = ListenSourcePolicy(allowsExternalEngineProcessing = true)
        assertDecision(
            policy,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
            externalLocal = SourceNarrativeDecision.Allowed,
            externalNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
        )
    }

    @Test
    fun externalNetworkVoiceRequiresBothOffDeviceAndExternalPermissions() {
        val bothAllowed = ListenSourcePolicy(
            allowsOffDeviceProcessing = true,
            allowsExternalEngineProcessing = true,
        )
        assertDecision(
            bothAllowed,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.Allowed,
            externalLocal = SourceNarrativeDecision.Allowed,
            externalNetwork = SourceNarrativeDecision.Allowed,
        )
    }

    @Test
    fun missingOrUnknownPermissionEvidenceFailsClosedToNeutralPreviewOnly() {
        val missingEvidence = ListenSourcePolicy(evidenceNeeded = null)
        assertDecision(
            missingEvidence,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
            externalLocal = SourceNarrativeDecision.NeutralPreviewOnly,
            externalNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
        )
        val unknown = ListenSourcePolicy(
            allowsOffDeviceProcessing = false,
            allowsExternalEngineProcessing = false,
            evidenceNeeded = null,
        )
        assertDecision(
            unknown,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
            externalLocal = SourceNarrativeDecision.NeutralPreviewOnly,
            externalNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
        )
    }

    @Test
    fun externalNetworkNarrativeStillRequiresUserConsent() {
        val policy = ListenSourcePolicy(
            allowsOffDeviceProcessing = true,
            allowsExternalEngineProcessing = true,
        )
        assertEquals(SourceNarrativeDecision.Allowed, evaluateSourceNarrativePolicy(policy, externalNetworkRoute))

        val noConsent = ListenConsentState()
        assertEquals(SpeechAvailabilityIssue.NotApproved, routeAuthorizationIssue(externalNetworkRoute, noConsent))

        val localOnly = ListenConsentState(
            approvedEngines = setOf("com.example.tts"),
            networkApprovedEngines = emptySet(),
            localOnly = true,
        )
        assertEquals(SpeechAvailabilityIssue.LocalOnlyExcluded, routeAuthorizationIssue(externalNetworkRoute, localOnly))

        val engineOnly = ListenConsentState(
            approvedEngines = setOf("com.example.tts"),
            networkApprovedEngines = emptySet(),
            localOnly = false,
        )
        assertEquals(SpeechAvailabilityIssue.NetworkNotApproved, routeAuthorizationIssue(externalNetworkRoute, engineOnly))

        val fullyApproved = ListenConsentState(
            approvedEngines = setOf("com.example.tts"),
            networkApprovedEngines = setOf("com.example.tts"),
            localOnly = false,
        )
        assertNull(routeAuthorizationIssue(externalNetworkRoute, fullyApproved))
        assertTrue(isRouteAuthorized(externalNetworkRoute, fullyApproved))
    }

    @Test
    fun productionFactoryPinsPolicyAndRejectsOnlineAndExternalNarrative() {
        val policy = productionListenSourcePolicy()
        assertEquals(ProductionListenSourcePolicy, policy)
        assertEquals(DefaultListenSourcePolicy, policy)
        assertTrue(policy.allowsNarration)
        assertTrue(policy.allowsOnDeviceSynthesis)
        assertFalse(policy.allowsOffDeviceProcessing)
        assertFalse(policy.allowsExternalEngineProcessing)

        val block = Block(0L, 0L, "Plain prose.")
        val document = productionListenDocument(
            workId = "lit:prod",
            revisionId = 42L,
            blockCount = 1L,
            partial = false,
            pagesDone = 1,
            pagesTotal = 1,
            loadedBlocks = mapOf(0L to block),
            languageTag = "en-US",
            readerEpoch = 9L,
        )
        assertEquals("lit:prod", document.workId)
        assertEquals(42L, document.revisionId)
        assertEquals(1L, document.blockCount)
        assertEquals("en-US", document.languageTag)
        assertEquals(9L, document.readerEpoch)
        assertEquals(policy, document.sourcePolicy)

        assertDecision(
            document.sourcePolicy,
            googleLocal = SourceNarrativeDecision.Allowed,
            googleNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
            externalLocal = SourceNarrativeDecision.NeutralPreviewOnly,
            externalNetwork = SourceNarrativeDecision.NeutralPreviewOnly,
        )
    }
}
