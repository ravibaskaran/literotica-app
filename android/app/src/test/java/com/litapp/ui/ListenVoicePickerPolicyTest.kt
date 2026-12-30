package com.litapp.ui

import com.litapp.listen.GOOGLE_ENGINE_LABEL
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.ListenConsentState
import com.litapp.listen.ListenPreferenceEntry
import com.litapp.listen.ListenPreferences
import com.litapp.listen.ListenVoiceApplyOutcome
import com.litapp.listen.SpeechEngineInstall
import com.litapp.listen.SpeechEngineState
import com.litapp.listen.SpeechRoute
import com.litapp.listen.SpeechVoice
import com.litapp.listen.ensurePreferenceEntries
import com.litapp.listen.routeKey
import com.litapp.listen.toRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenVoicePickerPolicyTest {
    private val voiceA = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-x-sfg-local",
        localeTag = "en-US",
        networkRequired = false,
    )
    private val voiceB = voiceA.copy(voiceName = "en-us-x-tpf-local")
    private val onlineVoice = voiceA.copy(voiceName = "en-us-x-tpf-network", networkRequired = true)
    private val ukVoice = voiceA.copy(voiceName = "en-gb-x-gba-local", localeTag = "en-GB")
    private val frVoice = voiceA.copy(voiceName = "fr-fr-x-frf-local", localeTag = "fr-FR")
    private val externalVoice = voiceA.copy(
        enginePackage = "com.example.tts",
        engineLabel = "Example TTS",
        voiceName = "external-local",
    )
    private val localConsent = ListenConsentState(
        approvedEngines = setOf(GOOGLE_TTS_PACKAGE),
        networkApprovedEngines = emptySet(),
        localOnly = true,
    )

    private fun googleEngine(
        voices: List<SpeechVoice>,
        state: SpeechEngineState = SpeechEngineState.Ready,
        isSystemDefault: Boolean = true,
    ) = SpeechEngineInstall(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        state = state,
        voices = voices,
        isSystemDefault = isSystemDefault,
    )

    private fun externalEngine() = SpeechEngineInstall(
        enginePackage = "com.example.tts",
        engineLabel = "Example TTS",
        state = SpeechEngineState.Ready,
        voices = listOf(externalVoice),
        isSystemDefault = false,
    )

    private fun prefs(vararg entries: ListenPreferenceEntry) = ListenPreferences(
        routesByLanguage = mapOf("en-US" to entries.toList()),
    )

    @Test
    fun pickerListsOnlyEligibleInstalledLocalGoogleVoicesForCurrentLanguage() {
        val missingRoute = SpeechRoute(
            GOOGLE_TTS_PACKAGE,
            GOOGLE_ENGINE_LABEL,
            "en-us-removed-local",
            "en-US",
            false,
        )
        val engines = listOf(
            googleEngine(listOf(voiceA, voiceB, ukVoice, onlineVoice, frVoice)),
            externalEngine(),
        )
        val preferences = prefs(
            ListenPreferenceEntry(onlineVoice.toRoute()),
            ListenPreferenceEntry(voiceA.toRoute()),
            ListenPreferenceEntry(externalVoice.toRoute()),
            ListenPreferenceEntry(missingRoute),
            ListenPreferenceEntry(voiceB.toRoute(), enabled = false),
            ListenPreferenceEntry(ukVoice.toRoute()),
            ListenPreferenceEntry(frVoice.toRoute()),
        )

        val options = listenVoiceOptions(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = preferences,
            currentRouteKey = routeKey(voiceA.toRoute()),
            draftRouteKey = null,
        )

        assertEquals(
            listOf(routeKey(voiceA.toRoute()), routeKey(ukVoice.toRoute())),
            options.map { it.routeKey },
        )
        assertTrue(options.none { it.routeKey == routeKey(onlineVoice.toRoute()) })
        assertTrue(options.none { it.routeKey == routeKey(externalVoice.toRoute()) })
        assertTrue(options.none { it.routeKey == routeKey(missingRoute) })
        assertTrue(options.none { it.routeKey == routeKey(voiceB.toRoute()) })
        assertTrue(options.none { it.routeKey == routeKey(frVoice.toRoute()) })

        val us = options.first { it.routeKey == routeKey(voiceA.toRoute()) }
        assertTrue(us.label.startsWith("English (United States) · "))
        assertFalse(us.label.contains(voiceA.voiceName))
        assertTrue(us.isCurrent)
        assertFalse(us.isDraft)
        assertEquals("Google · On this device", us.detail)

        val uk = options.first { it.routeKey == routeKey(ukVoice.toRoute()) }
        assertEquals("English (United Kingdom)", uk.label)
        assertFalse(uk.label.contains(ukVoice.voiceName))
    }

    @Test
    fun displayedCurrentVoiceIgnoresDisabledOrUnauthorizedLiveRouteKey() {
        val engines = listOf(googleEngine(listOf(voiceA, voiceB)))
        val keyA = routeKey(voiceA.toRoute())
        val keyB = routeKey(voiceB.toRoute())
        val disabledB = prefs(
            ListenPreferenceEntry(voiceA.toRoute()),
            ListenPreferenceEntry(voiceB.toRoute(), enabled = false),
        )
        assertEquals(
            keyA,
            listenDisplayedNarratableRoute("en-US", engines, localConsent, disabledB, liveRouteKey = keyB)?.let(::routeKey),
        )
        val picker = listenVoicePickerState(
            "en-US",
            engines,
            localConsent,
            disabledB,
            draftRouteKey = null,
            liveRouteKey = keyB,
        )
        assertEquals(keyA, picker.currentKey)

        val unapproved = prefs(ListenPreferenceEntry(voiceA.toRoute()))
        assertNull(
            listenDisplayedNarratableRoute(
                "en-US",
                engines,
                ListenConsentState(),
                unapproved,
                liveRouteKey = keyA,
            ),
        )
    }

    @Test
    fun pickerCurrentVoiceFollowsLiveFailoverRouteOverStoredOrder() {
        val engines = listOf(googleEngine(listOf(voiceA, voiceB)))
        val preferences = prefs(
            ListenPreferenceEntry(voiceA.toRoute()),
            ListenPreferenceEntry(voiceB.toRoute()),
        )
        val keyA = routeKey(voiceA.toRoute())
        val keyB = routeKey(voiceB.toRoute())

        val collapsed = listenVoicePickerState(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = preferences,
            draftRouteKey = null,
            liveRouteKey = keyB,
        )
        assertEquals(keyB, collapsed.currentKey)
        assertTrue(collapsed.options.first { it.routeKey == keyB }.isCurrent)
        assertFalse(collapsed.options.first { it.routeKey == keyA }.isCurrent)

        val selectingA = listenVoicePickerState(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = preferences,
            draftRouteKey = keyA,
            liveRouteKey = keyB,
        )
        assertTrue(selectingA.canUseVoice)
    }

    @Test
    fun zeroVoicesShowsEmptyMessageAndNoCurrentVoice() {
        val noEntries = ListenPreferences(routesByLanguage = mapOf("en-US" to emptyList()))
        val zero = listenVoicePickerState(
            localeTag = "en-US",
            engines = listOf(googleEngine(listOf(voiceA))),
            consent = localConsent,
            preferences = noEntries,
            draftRouteKey = null,
        )
        assertTrue(zero.options.isEmpty())
        assertNull(zero.currentRoute)
        assertNull(zero.currentKey)
        assertNotNull(zero.emptyMessage)
        assertTrue(zero.emptyMessage.orEmpty().contains("No eligible downloaded Google voices"))

        val noConsent = listenVoicePickerState(
            localeTag = "en-US",
            engines = listOf(googleEngine(listOf(voiceA))),
            consent = ListenConsentState(),
            preferences = ListenPreferences.Default,
            draftRouteKey = null,
        )
        assertTrue(noConsent.options.isEmpty())
        assertNull(noConsent.currentRoute)
    }

    @Test
    fun oneVoiceUsesRegionLabelWithoutSuffix() {
        val engines = listOf(googleEngine(listOf(voiceA)))
        val preferences = prefs(ListenPreferenceEntry(voiceA.toRoute()))
        val key = routeKey(voiceA.toRoute())

        val options = listenVoiceOptions(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = preferences,
            currentRouteKey = key,
            draftRouteKey = key,
        )

        assertEquals(1, options.size)
        assertEquals("English (United States)", options.single().label)
        assertTrue(options.single().isCurrent)
        assertTrue(options.single().isDraft)
    }

    @Test
    fun defaultPreferencesExposeAllInstalledSameLocaleLocalGoogleVoices() {
        val engines = listOf(googleEngine(listOf(voiceA, voiceB)))
        val preferences = ListenPreferences.Default
        val current = requireNotNull(
            listenEffectiveNarratableRoute("en-US", engines, localConsent, preferences),
        )
        val currentKey = routeKey(current)

        val options = listenVoiceOptions(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = preferences,
            currentRouteKey = currentKey,
            draftRouteKey = null,
        )

        assertEquals(2, options.size)
        assertEquals(
            setOf(routeKey(voiceA.toRoute()), routeKey(voiceB.toRoute())),
            options.map { it.routeKey }.toSet(),
        )
        val labels = options.map { it.label }
        assertTrue(labels.all { it.startsWith("English (United States) · ") })
        assertEquals(2, labels.distinct().size)
        assertTrue(options.none { it.label.contains(voiceA.voiceName) || it.label.contains(voiceB.voiceName) })
        assertEquals(1, options.count { it.isCurrent })
        assertEquals(1, ensurePreferenceEntries(preferences, "en-US", engines, localConsent).size)

        val noDraft = listenVoicePickerState("en-US", engines, localConsent, preferences, draftRouteKey = null)
        assertEquals(currentKey, noDraft.currentKey)
        assertNull(noDraft.draftRoute)
        assertFalse(noDraft.canUseVoice)
        assertFalse(noDraft.staleDraft)

        val other = options.first { !it.isCurrent }
        val changed = listenVoicePickerState(
            "en-US",
            engines,
            localConsent,
            preferences,
            draftRouteKey = other.routeKey,
        )
        assertEquals(other.routeKey, changed.draftRouteKey)
        assertTrue(changed.canUseVoice)
        assertFalse(changed.staleDraft)
        assertTrue(listenAddableNarrativeRoutes("en-US", engines, localConsent, preferences).isEmpty())

        val reordered = prefs(
            ListenPreferenceEntry(other.route),
            ListenPreferenceEntry(current),
        )
        val afterManagement = listenVoicePickerState("en-US", engines, localConsent, reordered, draftRouteKey = null)
        assertEquals(other.routeKey, afterManagement.currentKey)
        assertNull(afterManagement.draftRoute)
        assertFalse(afterManagement.canUseVoice)
        assertFalse(afterManagement.staleDraft)
    }

    @Test
    fun duplicateLocaleVoicesGetStableRouteKeySuffixes() {
        val engines = listOf(googleEngine(listOf(voiceA, voiceB)))
        val preferences = prefs(
            ListenPreferenceEntry(voiceA.toRoute()),
            ListenPreferenceEntry(voiceB.toRoute()),
        )
        val keyA = routeKey(voiceA.toRoute())
        val keyB = routeKey(voiceB.toRoute())

        val options = listenVoiceOptions(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = preferences,
            currentRouteKey = keyA,
            draftRouteKey = keyB,
        )
        val a = options.first { it.routeKey == keyA }
        val b = options.first { it.routeKey == keyB }

        assertEquals(2, options.size)
        assertNotEquals(a.label, b.label)
        assertNotEquals(listenVoiceStableSuffix(voiceA.toRoute()), listenVoiceStableSuffix(voiceB.toRoute()))
        assertEquals("English (United States) · ${listenVoiceStableSuffix(voiceA.toRoute())}", a.label)
        assertEquals("English (United States) · ${listenVoiceStableSuffix(voiceB.toRoute())}", b.label)
        assertTrue(a.isCurrent)
        assertTrue(b.isDraft)
        assertFalse(a.label.contains(voiceA.voiceName))
        assertFalse(b.label.contains(voiceB.voiceName))
        assertEquals(a.label, listenVoiceLabel(voiceA.toRoute(), listenVoicePeers("en-US", engines, preferences)))

        val reversed = prefs(
            ListenPreferenceEntry(voiceB.toRoute()),
            ListenPreferenceEntry(voiceA.toRoute()),
        )
        val reversedOptions = listenVoiceOptions(
            localeTag = "en-US",
            engines = engines,
            consent = localConsent,
            preferences = reversed,
            currentRouteKey = null,
            draftRouteKey = null,
        )
        assertEquals(a.label, reversedOptions.first { it.routeKey == keyA }.label)
        assertEquals(b.label, reversedOptions.first { it.routeKey == keyB }.label)
    }

    @Test
    fun pickerSeparatesCurrentFromDraftAndRejectsStaleSelections() {
        val engines = listOf(googleEngine(listOf(voiceA, voiceB)))
        val preferences = prefs(
            ListenPreferenceEntry(voiceA.toRoute()),
            ListenPreferenceEntry(voiceB.toRoute()),
        )
        val keyA = routeKey(voiceA.toRoute())
        val keyB = routeKey(voiceB.toRoute())

        val changed = listenVoicePickerState("en-US", engines, localConsent, preferences, draftRouteKey = keyB)
        assertEquals(keyA, changed.currentKey)
        assertEquals(keyB, changed.draftRouteKey)
        assertTrue(changed.canUseVoice)
        assertFalse(changed.staleDraft)
        assertNotNull(changed.currentLabel)
        assertNotNull(changed.draftLabel)
        assertNotEquals(changed.currentLabel, changed.draftLabel)
        assertTrue(changed.options.first { it.routeKey == keyA }.isCurrent)
        assertTrue(changed.options.first { it.routeKey == keyB }.isDraft)

        val same = listenVoicePickerState("en-US", engines, localConsent, preferences, draftRouteKey = keyA)
        assertFalse(same.canUseVoice)

        val stale = listenVoicePickerState(
            "en-US",
            engines,
            localConsent,
            preferences,
            draftRouteKey = "com.google.android.tts|gone|en-US|local",
        )
        assertTrue(stale.staleDraft)
        assertNull(stale.draftRoute)
        assertFalse(stale.canUseVoice)
        assertEquals(keyA, stale.currentKey)

        val missingCurrent = listenVoicePickerState("en-US", emptyList(), localConsent, preferences, draftRouteKey = keyB)
        assertNull(missingCurrent.currentRoute)
        assertNull(missingCurrent.currentKey)
        assertTrue(missingCurrent.options.isEmpty())
        assertTrue(missingCurrent.staleDraft)
        assertFalse(missingCurrent.canUseVoice)

        val afterBackCancel = listenVoicePickerState("en-US", engines, localConsent, preferences, draftRouteKey = keyA)
        assertEquals(keyA, afterBackCancel.currentKey)
        assertFalse(afterBackCancel.canUseVoice)
    }

    @Test
    fun applyFeedbackHandlesInvalidUnchangedAndSaveFailure() {
        val applied = listenVoiceApplyFeedback(ListenVoiceApplyOutcome.Applied)
        assertTrue(applied.closePicker)
        assertTrue(applied.message.orEmpty().contains("Tap Play in Reader"))
        assertFalse(applied.revalidate)

        val unchanged = listenVoiceApplyFeedback(ListenVoiceApplyOutcome.Unchanged)
        assertTrue(unchanged.closePicker)
        assertEquals(LISTEN_VOICE_UNCHANGED_MESSAGE, unchanged.message)

        val invalid = listenVoiceApplyFeedback(ListenVoiceApplyOutcome.Invalid)
        assertFalse(invalid.closePicker)
        assertTrue(invalid.revalidate)
        assertEquals(LISTEN_VOICE_STALE_DETAIL, invalid.message)

        val saveFailed = listenVoiceApplyFeedback(ListenVoiceApplyOutcome.SaveFailed)
        assertFalse(saveFailed.closePicker)
        assertFalse(saveFailed.revalidate)
        assertEquals(LISTEN_VOICE_SAVE_FAILED_FALLBACK, saveFailed.message)
        assertTrue(saveFailed.message.orEmpty().contains("couldn't be saved"))

        val customFailure = "Voice selection couldn't be saved. Check storage and try again."
        val saveFailedWithMessage = listenVoiceApplyFeedback(ListenVoiceApplyOutcome.SaveFailed, customFailure)
        assertEquals(customFailure, saveFailedWithMessage.message)
    }

    @Test
    fun sampleOnlyVoicesStaySeparateAndAddableRoutesStayNarrativeEligible() {
        val engines = listOf(
            googleEngine(listOf(voiceA, voiceB, onlineVoice)),
            externalEngine(),
        )
        val preferences = prefs(ListenPreferenceEntry(voiceA.toRoute()))

        val sampleOnly = listenSampleOnlyRoutes("en-US", engines)
        assertTrue(sampleOnly.any { routeKey(it) == routeKey(onlineVoice.toRoute()) })
        assertTrue(sampleOnly.any { routeKey(it) == routeKey(externalVoice.toRoute()) })
        assertFalse(sampleOnly.any { routeKey(it) == routeKey(voiceA.toRoute()) })

        val addable = listenAddableNarrativeRoutes("en-US", engines, localConsent, preferences)
        assertEquals(listOf(routeKey(voiceB.toRoute())), addable.map(::routeKey))
        assertFalse(addable.any { routeKey(it) == routeKey(onlineVoice.toRoute()) })
        assertFalse(addable.any { routeKey(it) == routeKey(externalVoice.toRoute()) })

        val nonDefaultGoogle = googleEngine(listOf(voiceA), isSystemDefault = false)
        val nonDefaultSampleOnly = listenSampleOnlyRoutes("en-US", listOf(nonDefaultGoogle))
        assertTrue(nonDefaultSampleOnly.any { routeKey(it) == routeKey(voiceA.toRoute()) })
        assertTrue(
            listenVoiceOptions(
                "en-US",
                listOf(nonDefaultGoogle),
                localConsent,
                ListenPreferences.Default,
                null,
                null,
            ).isEmpty(),
        )
    }
}
