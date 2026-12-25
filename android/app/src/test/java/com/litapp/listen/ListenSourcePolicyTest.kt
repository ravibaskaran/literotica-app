package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test
    fun defaultPolicyAllowsLocalGoogleNarrativeOnly() {
        val policy = DefaultListenSourcePolicy
        assertTrue(policy.allowsNarration)
        assertTrue(policy.allowsOnDeviceSynthesis)
        assertFalse(policy.allowsOffDeviceProcessing)
        assertFalse(policy.allowsExternalEngineProcessing)
        assertNotNull(policy.evidenceNeeded)
        assertTrue(policy.evidenceNeeded!!.isNotBlank())

        assertEquals(SourceNarrativeDecision.Allowed, evaluateSourceNarrativePolicy(policy, googleLocalRoute))
        assertEquals(
            SourceNarrativeDecision.NeutralPreviewOnly,
            evaluateSourceNarrativePolicy(policy, googleNetworkRoute),
        )
        assertEquals(
            SourceNarrativeDecision.NeutralPreviewOnly,
            evaluateSourceNarrativePolicy(policy, externalLocalRoute),
        )
        assertEquals(
            SourceNarrativeDecision.NeutralPreviewOnly,
            evaluateSourceNarrativePolicy(policy, externalNetworkRoute),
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
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, googleLocalRoute))
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, googleNetworkRoute))
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, externalLocalRoute))
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, externalNetworkRoute))
    }

    @Test
    fun onDeviceSynthesisDisabledProhibitsEvenWhenOffDeviceAllowed() {
        val policy = ListenSourcePolicy(
            allowsOnDeviceSynthesis = false,
            allowsOffDeviceProcessing = true,
            allowsExternalEngineProcessing = true,
        )
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, googleLocalRoute))
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, googleNetworkRoute))
        assertEquals(SourceNarrativeDecision.Prohibited, evaluateSourceNarrativePolicy(policy, externalLocalRoute))
    }

    @Test
    fun offDevicePermissionAllowsNetworkRoutes() {
        val policy = ListenSourcePolicy(allowsOffDeviceProcessing = true)
        assertEquals(SourceNarrativeDecision.Allowed, evaluateSourceNarrativePolicy(policy, googleNetworkRoute))
        assertEquals(
            SourceNarrativeDecision.Allowed,
            evaluateSourceNarrativePolicy(policy, externalNetworkRoute),
        )
        assertEquals(SourceNarrativeDecision.Allowed, evaluateSourceNarrativePolicy(policy, googleLocalRoute))
        assertEquals(
            SourceNarrativeDecision.NeutralPreviewOnly,
            evaluateSourceNarrativePolicy(policy, externalLocalRoute),
        )
    }

    @Test
    fun externalEnginePermissionAllowsLocalExternalRoutesOnly() {
        val policy = ListenSourcePolicy(allowsExternalEngineProcessing = true)
        assertEquals(
            SourceNarrativeDecision.Allowed,
            evaluateSourceNarrativePolicy(policy, externalLocalRoute),
        )
        assertEquals(
            SourceNarrativeDecision.NeutralPreviewOnly,
            evaluateSourceNarrativePolicy(policy, googleNetworkRoute),
        )
        assertEquals(
            SourceNarrativeDecision.NeutralPreviewOnly,
            evaluateSourceNarrativePolicy(policy, externalNetworkRoute),
        )
        assertEquals(SourceNarrativeDecision.Allowed, evaluateSourceNarrativePolicy(policy, googleLocalRoute))
    }
}
