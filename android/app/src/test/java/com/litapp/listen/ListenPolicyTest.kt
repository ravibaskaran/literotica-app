package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenPolicyTest {

    private val googleOnlineVoice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-x-tpf-network",
        localeTag = "en-US",
        networkRequired = true,
    )
    private val googleLocalVoice = SpeechVoice(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        voiceName = "en-us-x-sfg-local",
        localeTag = "en-US",
        networkRequired = false,
    )

    private fun voice(
        name: String,
        locale: String = "en-US",
        network: Boolean = false,
        enginePackage: String = GOOGLE_TTS_PACKAGE,
        engineLabel: String = GOOGLE_ENGINE_LABEL,
        quality: Int = 0,
        latency: Int = 0,
    ) = SpeechVoice(
        enginePackage = enginePackage,
        engineLabel = engineLabel,
        voiceName = name,
        localeTag = locale,
        networkRequired = network,
        quality = quality,
        latency = latency,
    )

    private fun route(
        name: String,
        locale: String = "en-US",
        network: Boolean = false,
        enginePackage: String = GOOGLE_TTS_PACKAGE,
        engineLabel: String = GOOGLE_ENGINE_LABEL,
    ) = SpeechRoute(
        enginePackage = enginePackage,
        engineLabel = engineLabel,
        voiceName = name,
        localeTag = locale,
        networkRequired = network,
    )

    private fun googleInstall(vararg voices: SpeechVoice) = SpeechEngineInstall(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = GOOGLE_ENGINE_LABEL,
        state = SpeechEngineState.Ready,
        voices = voices.toList(),
        isSystemDefault = true,
    )

    private fun install(
        enginePackage: String,
        engineLabel: String,
        voices: List<SpeechVoice>,
        state: SpeechEngineState = SpeechEngineState.Ready,
        isSystemDefault: Boolean = true,
    ) = SpeechEngineInstall(
        enginePackage = enginePackage,
        engineLabel = engineLabel,
        state = state,
        voices = voices,
        isSystemDefault = isSystemDefault,
    )

    private fun googleOnlineConsent() =
        applyConsentChoice(ListenConsentState(), ListenConsentChoice.GoogleOnline)

    private fun googleLocalOnlyConsent() =
        applyConsentChoice(ListenConsentState(), ListenConsentChoice.LocalOnly)

    @Test
    fun googleOnlineChoiceApprovesGoogleEngineAndNetwork() {
        val consent = googleOnlineConsent()
        assertTrue(GOOGLE_TTS_PACKAGE in consent.approvedEngines)
        assertTrue(GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines)
        assertFalse(consent.localOnly)
        assertTrue(isRouteAuthorized(googleOnlineVoice.toRoute(), consent))
        assertTrue(isRouteAuthorized(googleLocalVoice.toRoute(), consent))
    }

    @Test
    fun localOnlyChoiceApprovesGoogleEngineWithoutNetworkApproval() {
        val consent = googleLocalOnlyConsent()
        assertTrue(GOOGLE_TTS_PACKAGE in consent.approvedEngines)
        assertFalse(GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines)
        assertTrue(consent.localOnly)
        assertNull(routeAuthorizationIssue(googleLocalVoice.toRoute(), consent))
        assertEquals(
            SpeechAvailabilityIssue.LocalOnlyExcluded,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), consent),
        )
    }

    @Test
    fun cancelChoiceLeavesConsentUnchanged() {
        val consent = ListenConsentState(
            approvedEngines = setOf("com.example.tts"),
            networkApprovedEngines = setOf("com.example.tts"),
            localOnly = false,
        )
        assertEquals(consent, applyConsentChoice(consent, ListenConsentChoice.Cancel))
    }

    @Test
    fun defaultConsentDeniesEveryRouteBeforeChoice() {
        val consent = ListenConsentState()
        assertTrue(consent.localOnly)
        assertTrue(consent.approvedEngines.isEmpty())
        assertEquals(SpeechAvailabilityIssue.NotApproved, routeAuthorizationIssue(googleOnlineVoice.toRoute(), consent))
        assertEquals(SpeechAvailabilityIssue.NotApproved, routeAuthorizationIssue(googleLocalVoice.toRoute(), consent))
        assertFalse(isRouteAuthorized(googleOnlineVoice.toRoute(), consent))
        assertFalse(isRouteAuthorized(googleLocalVoice.toRoute(), consent))
    }

    @Test
    fun revokeEngineRemovesEngineAndNetworkApproval() {
        val revoked = revokeEngine(googleOnlineConsent(), GOOGLE_TTS_PACKAGE)
        assertFalse(GOOGLE_TTS_PACKAGE in revoked.approvedEngines)
        assertFalse(GOOGLE_TTS_PACKAGE in revoked.networkApprovedEngines)
        assertFalse(isRouteAuthorized(googleOnlineVoice.toRoute(), revoked))
        assertFalse(isRouteAuthorized(googleLocalVoice.toRoute(), revoked))
        assertEquals(SpeechAvailabilityIssue.NotApproved, routeAuthorizationIssue(googleOnlineVoice.toRoute(), revoked))
    }

    @Test
    fun localOnlyExcludesNetworkRoutesAndRevokesOnlineApproval() {
        val consent = setLocalOnly(googleOnlineConsent(), true)
        assertFalse(GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines)
        assertFalse(isRouteAuthorized(googleOnlineVoice.toRoute(), consent))
        assertEquals(
            SpeechAvailabilityIssue.LocalOnlyExcluded,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), consent),
        )
        assertTrue(isRouteAuthorized(googleLocalVoice.toRoute(), consent))
    }

    @Test
    fun turningLocalOnlyOffRequiresFreshOnlineApproval() {
        val narrowed = setLocalOnly(googleOnlineConsent(), true)
        val widened = setLocalOnly(narrowed, false)
        assertEquals(
            SpeechAvailabilityIssue.NetworkNotApproved,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), widened),
        )
        assertFalse(isRouteAuthorized(googleOnlineVoice.toRoute(), widened))
        assertTrue(isRouteAuthorized(googleLocalVoice.toRoute(), widened))
    }

    @Test
    fun engineAndNetworkApprovalAreSeparateForGoogleAndExternal() {
        val approvedOnly = approveEngine(ListenConsentState(localOnly = false), GOOGLE_TTS_PACKAGE)
        assertEquals(
            SpeechAvailabilityIssue.NetworkNotApproved,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), approvedOnly),
        )
        assertNull(routeAuthorizationIssue(googleLocalVoice.toRoute(), approvedOnly))

        val googleNetworkApproved = setNetworkApproval(approvedOnly, GOOGLE_TTS_PACKAGE, true)
        assertTrue(isRouteAuthorized(googleOnlineVoice.toRoute(), googleNetworkApproved))

        val networkRemoved = setNetworkApproval(googleNetworkApproved, GOOGLE_TTS_PACKAGE, false)
        assertEquals(
            SpeechAvailabilityIssue.NetworkNotApproved,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), networkRemoved),
        )
        assertTrue(GOOGLE_TTS_PACKAGE in networkRemoved.approvedEngines)
        assertFalse(GOOGLE_TTS_PACKAGE in networkRemoved.networkApprovedEngines)

        val externalPackage = "com.example.tts"
        val networkOnlyConsent = setNetworkApproval(ListenConsentState(localOnly = false), externalPackage, true)
        assertTrue(externalPackage in networkOnlyConsent.networkApprovedEngines)
        assertFalse(externalPackage in networkOnlyConsent.approvedEngines)
        val externalRoute = route(
            "external-online",
            network = true,
            enginePackage = externalPackage,
            engineLabel = "Example TTS",
        )
        assertEquals(
            SpeechAvailabilityIssue.NotApproved,
            routeAuthorizationIssue(externalRoute, networkOnlyConsent),
        )

        val externalLocal = route(
            "external-local",
            enginePackage = externalPackage,
            engineLabel = "Example TTS",
        )
        val externalOnline = route(
            "external-online",
            network = true,
            enginePackage = externalPackage,
            engineLabel = "Example TTS",
        )
        val base = googleOnlineConsent()
        assertFalse(externalPackage in base.approvedEngines)
        assertEquals(SpeechAvailabilityIssue.NotApproved, routeAuthorizationIssue(externalLocal, base))

        val approved = approveEngine(base, externalPackage)
        assertTrue(isRouteAuthorized(externalLocal, approved))
        assertEquals(SpeechAvailabilityIssue.NetworkNotApproved, routeAuthorizationIssue(externalOnline, approved))

        val externalNetworkApproved = setNetworkApproval(approved, externalPackage, true)
        assertTrue(isRouteAuthorized(externalOnline, externalNetworkApproved))
    }

    @Test
    fun normalizeLocaleTagCanonicalizesInput() {
        assertEquals("en-US", normalizeLocaleTag("  EN_us  "))
        assertEquals("en-US", normalizeLocaleTag("en-US"))
        assertEquals("zh-Hans-CN", normalizeLocaleTag("ZH_hans_cn"))
        assertEquals("fr", normalizeLocaleTag("fr"))
        assertEquals("", normalizeLocaleTag("   "))
        assertEquals("", normalizeLocaleTag("-"))
    }

    @Test
    fun speechLanguageMatchesUsesLanguagePrefixAndRejectsEmpty() {
        assertTrue(speechLanguageMatches("en-US", "en"))
        assertTrue(speechLanguageMatches("en_GB", "EN-us"))
        assertTrue(speechLanguageMatches("en-US", "en-GB"))
        assertTrue(speechLanguageMatches("en", "en-US"))
        assertTrue(speechLanguageMatches("fr-FR", "fr"))
        assertFalse(speechLanguageMatches("fr-FR", "en-US"))
        assertFalse(speechLanguageMatches("", "en"))
        assertFalse(speechLanguageMatches("en", "  "))
        assertFalse(speechLanguageMatches("   ", ""))
    }

    @Test
    fun speechVoiceToRouteNormalizesLocaleAndRouteKeyIsStable() {
        val route = voice("voice-a", locale = "en_us", network = true).toRoute()
        assertEquals("en-US", route.localeTag)
        val expected = "com.google.android.tts|voice-a|en-US|network"
        assertEquals(expected, routeKey(route))
        assertEquals(expected, routeKey(route.copy(localeTag = "EN_us")))
        val localKey = routeKey(route.copy(networkRequired = false))
        assertEquals("com.google.android.tts|voice-a|en-US|local", localKey)
        assertTrue(routeKey(route) != localKey)
        assertEquals(
            "com.example.tts|v|en-GB|network",
            routeKey(SpeechRoute("com.example.tts", "Example", "v", "en-gb", true)),
        )
    }

    @Test
    fun defaultEntriesIncludeOnlyGoogleOrderedOnlineThenLocal() {
        val google = googleInstall(
            voice("aa-local", network = false),
            voice("zz-online", network = true),
        )
        val acme = install(
            "com.acme.tts",
            "Acme TTS",
            listOf(
                voice("voice-b", enginePackage = "com.acme.tts", engineLabel = "Acme TTS"),
                voice("voice-a", enginePackage = "com.acme.tts", engineLabel = "Acme TTS"),
            ),
        )
        val beta = install(
            "com.beta.tts",
            "Beta TTS",
            listOf(voice("voice-a", enginePackage = "com.beta.tts", engineLabel = "Beta TTS")),
        )
        val entries = defaultPreferenceEntries("en-US", listOf(google, beta, acme), googleOnlineConsent())
        assertEquals(listOf("zz-online", "aa-local"), entries.map { it.route.voiceName })
        assertEquals(
            listOf(GOOGLE_TTS_PACKAGE, GOOGLE_TTS_PACKAGE),
            entries.map { it.route.enginePackage },
        )
        assertTrue(entries.all { it.enabled })
    }

    @Test
    fun defaultEntriesOrderExactLocaleBeforeSameLanguageVariant() {
        val engines = listOf(
            googleInstall(
                voice("gb-online", locale = "en-GB", network = true),
                voice("gb-local", locale = "en-GB", network = false),
                voice("us-local", locale = "en-US", network = false),
                voice("us-online", locale = "en-US", network = true),
            ),
        )
        val entries = defaultPreferenceEntries("en-US", engines, googleOnlineConsent())
        assertEquals(
            listOf("us-online", "us-local", "gb-online", "gb-local"),
            entries.map { it.route.voiceName },
        )
        assertEquals(
            listOf("en-US", "en-US", "en-GB", "en-GB"),
            entries.map { it.route.localeTag },
        )
    }

    @Test
    fun defaultEntriesPickOneBestVoicePerLocaleAndMode() {
        val engines = listOf(
            googleInstall(
                voice("local-low", quality = 1, latency = 5),
                voice("local-high-slow", quality = 5, latency = 20),
                voice("local-high-fast", quality = 5, latency = 10),
                voice("local-high-fast-b", quality = 5, latency = 10),
                voice("online-low", network = true, quality = 5, latency = 1),
                voice("online-high-slow", network = true, quality = 9, latency = 50),
                voice("online-high-slower", network = true, quality = 9, latency = 80),
                voice("online-high-slow-a", network = true, quality = 9, latency = 50),
            ),
        )
        val entries = defaultPreferenceEntries("en-US", engines, googleOnlineConsent())
        assertEquals(listOf("online-high-slow", "local-high-fast"), entries.map { it.route.voiceName })
        assertEquals(listOf(true, false), entries.map { it.route.networkRequired })
        assertEquals(2, entries.size)
    }

    @Test
    fun defaultEntriesExcludeExternalAndNonReadyVoices() {
        val externalPackage = "com.example.tts"
        val external = install(
            externalPackage,
            "Example TTS",
            listOf(voice("ext-local", enginePackage = externalPackage, engineLabel = "Example TTS")),
        )
        val externalEngines = listOf(googleInstall(googleLocalVoice), external)
        assertEquals(
            listOf(googleLocalVoice.voiceName),
            defaultPreferenceEntries("en-US", externalEngines, googleOnlineConsent()).map { it.route.voiceName },
        )
        assertTrue(defaultPreferenceEntries("en-US", listOf(external), googleOnlineConsent()).isEmpty())
        assertTrue(
            resolveRouteCandidates(
                "en-US",
                listOf(external),
                googleOnlineConsent(),
                ListenPreferences.Default,
            ).isEmpty(),
        )

        val ready = googleInstall(
            voice("online-en", locale = "en-US", network = true),
            voice("online-en", locale = "en_us", network = true),
            voice("local-en", locale = "EN-US", network = false),
            voice("local-gb", locale = "en-GB", network = false),
            voice("local-fr", locale = "fr-FR", network = false),
        )
        val readyEngines = listOf(
            ready,
            install(
                "com.failing.tts",
                "Failing TTS",
                listOf(voice("v", enginePackage = "com.failing.tts", engineLabel = "Failing TTS")),
                SpeechEngineState.InitFailure,
            ),
            install(
                "com.absent.tts",
                "Absent TTS",
                listOf(voice("v", enginePackage = "com.absent.tts", engineLabel = "Absent TTS")),
                SpeechEngineState.Absent,
            ),
            install(
                "com.unsupported.tts",
                "Unsupported TTS",
                listOf(voice("v", enginePackage = "com.unsupported.tts", engineLabel = "Unsupported TTS")),
                SpeechEngineState.UnsupportedLanguage,
            ),
            install(
                "com.missingdata.tts",
                "Missing Data TTS",
                listOf(voice("v", enginePackage = "com.missingdata.tts", engineLabel = "Missing Data TTS")),
                SpeechEngineState.MissingData,
            ),
        )
        val entries = defaultPreferenceEntries("en-US", readyEngines, googleOnlineConsent())
        assertEquals(listOf("online-en", "local-en", "local-gb"), entries.map { it.route.voiceName })
        assertEquals(entries.size, entries.map { routeKey(it.route) }.distinct().size)
        assertTrue(entries.none { it.route.localeTag.startsWith("fr", ignoreCase = true) })
        assertTrue(entries.all { it.enabled })
        assertTrue(defaultPreferenceEntries("ja-JP", readyEngines, googleOnlineConsent()).isEmpty())
        assertTrue(defaultPreferenceEntries("  ", readyEngines, googleOnlineConsent()).isEmpty())
        assertTrue(defaultPreferenceEntries("en-US", emptyList(), googleOnlineConsent()).isEmpty())
    }

    @Test
    fun defaultEntriesStayGoogleOnlyAndUnauthorizedBeforeConsent() {
        val engines = listOf(
            googleInstall(googleLocalVoice, googleOnlineVoice),
            install(
                "com.example.tts",
                "Example TTS",
                listOf(
                    voice("ext", enginePackage = "com.example.tts", engineLabel = "Example TTS"),
                ),
            ),
        )
        val entries = defaultPreferenceEntries("en-US", engines, ListenConsentState())
        assertEquals(listOf(googleOnlineVoice.voiceName, googleLocalVoice.voiceName), entries.map { it.route.voiceName })
        assertEquals(2, entries.size)
        assertTrue(entries.all { it.enabled })
        assertTrue(entries.none { it.route.enginePackage == "com.example.tts" })

        val candidates = resolveRouteCandidates("en-US", engines, ListenConsentState(), ListenPreferences.Default)
        assertEquals(2, candidates.size)
        assertTrue(candidates.all { !it.authorized })
        assertTrue(candidates.all { it.availability == SpeechAvailabilityIssue.NotApproved })
        assertTrue(usableRouteCandidates(candidates).isEmpty())
        assertNull(usableRouteCandidates(candidates).firstOrNull())
    }

    @Test
    fun entriesForNormalizesLocaleAndDefaultPreferencesAreEmpty() {
        val entry = ListenPreferenceEntry(googleLocalVoice.toRoute(), enabled = false)
        val entries = listOf(entry)
        val prefs = ListenPreferences(routesByLanguage = mapOf("en-US" to entries))
        assertEquals(entries, prefs.entriesFor(" en_us "))
        assertEquals(entries, prefs.entriesFor("EN-us"))
        val unnormalizedKey = ListenPreferences(routesByLanguage = mapOf("tr_TR" to entries))
        assertEquals(entries, unnormalizedKey.entriesFor("tr-TR"))

        assertTrue(ListenPreferences.Default.entriesFor("en-US").isEmpty())
        assertTrue(ListenPreferences.Default.routesByLanguage.isEmpty())
        assertEquals(1.0f, ListenPreferences.Default.rate, 0.0001f)
        assertEquals(1.0f, ListenPreferences.Default.pitch, 0.0001f)
        assertFalse(ListenPreferences.Default.follow)
        assertFalse(ListenPreferences.Default.headphonesOnly)
    }

    @Test
    fun reorderPreferenceMovesEntriesAndKeepsOutOfRangeUnchanged() {
        val a = ListenPreferenceEntry(route("a"))
        val b = ListenPreferenceEntry(route("b"))
        val c = ListenPreferenceEntry(route("c"))
        val entries = listOf(a, b, c)
        assertEquals(listOf(b, c, a), reorderPreference(entries, 0, 2))
        assertEquals(listOf(c, a, b), reorderPreference(entries, 2, 0))
        assertEquals(listOf(a, c, b), reorderPreference(entries, 1, 2))
        assertEquals(entries, reorderPreference(entries, 0, 0))
        assertEquals(entries, reorderPreference(entries, -1, 1))
        assertEquals(entries, reorderPreference(entries, 0, 3))
    }

    @Test
    fun setPreferenceEnabledTogglesMatchingKeyOnly() {
        val a = ListenPreferenceEntry(route("a"))
        val b = ListenPreferenceEntry(route("b"))
        val entries = listOf(a, b)
        val keyA = routeKey(a.route)
        val disabled = setPreferenceEnabled(entries, keyA, false)
        assertEquals(listOf(a.copy(enabled = false), b), disabled)
        assertEquals(entries, setPreferenceEnabled(disabled, keyA, true))
        assertEquals(entries, setPreferenceEnabled(entries, "missing", false))
        assertTrue(entries.first().enabled)
    }

    @Test
    fun removePreferenceRemovesMatchingKeyAndAddPreferenceAppendsWithoutDuplicates() {
        val a = ListenPreferenceEntry(route("a"))
        val b = ListenPreferenceEntry(route("b"), enabled = false)
        val entries = listOf(a, b)
        assertEquals(listOf(b), removePreference(entries, routeKey(a.route)))
        assertEquals(entries, removePreference(entries, "missing"))
        val newRoute = route("c")
        assertEquals(listOf(a, b, ListenPreferenceEntry(newRoute)), addPreference(entries, newRoute))
        assertEquals(entries, addPreference(entries, a.route))
        assertEquals(entries, addPreference(entries, b.route))
    }

    @Test
    fun ensurePreferenceEntriesPreservesSavedEntriesAndFallsBackToDefaults() {
        val engines = listOf(
            googleInstall(googleLocalVoice, googleOnlineVoice),
            install(
                "com.example.tts",
                "Example TTS",
                listOf(
                    voice("ext", enginePackage = "com.example.tts", engineLabel = "Example TTS"),
                ),
            ),
        )
        val saved = listOf(ListenPreferenceEntry(googleLocalVoice.toRoute(), enabled = false))
        val prefs = ListenPreferences(routesByLanguage = mapOf("en-US" to saved))
        val ensured = ensurePreferenceEntries(prefs, "en-US", engines, googleOnlineConsent())
        assertEquals(saved, ensured)
        assertEquals(1, ensured.size)
        assertFalse(ensured.any { routeKey(it.route) == routeKey(googleOnlineVoice.toRoute()) })

        val defaults = ensurePreferenceEntries(ListenPreferences.Default, "en-US", engines, googleOnlineConsent())
        assertEquals(defaultPreferenceEntries("en-US", engines, googleOnlineConsent()), defaults)
        assertEquals(2, defaults.size)
    }

    @Test
    fun explicitEmptyStoredPreferenceListIsRespectedInsteadOfDefaults() {
        val engines = listOf(googleInstall(googleLocalVoice, googleOnlineVoice))
        val prefs = ListenPreferences(routesByLanguage = mapOf("en-US" to emptyList()))
        assertTrue(ensurePreferenceEntries(prefs, "en-US", engines, googleOnlineConsent()).isEmpty())
        assertTrue(resolveRouteCandidates("en-US", engines, googleOnlineConsent(), prefs).isEmpty())

        val unnormalizedEmpty = ListenPreferences(routesByLanguage = mapOf("en_us" to emptyList()))
        assertTrue(ensurePreferenceEntries(unnormalizedEmpty, "en-US", engines, googleOnlineConsent()).isEmpty())
        assertTrue(resolveRouteCandidates("en-US", engines, googleOnlineConsent(), unnormalizedEmpty).isEmpty())
    }

    @Test
    fun hasStoredPreferenceEntriesMatchesNormalizedLocaleKeys() {
        val entry = ListenPreferenceEntry(googleLocalVoice.toRoute())
        val storedEmpty = ListenPreferences(routesByLanguage = mapOf("en_us" to emptyList()))
        assertTrue(hasStoredPreferenceEntries(storedEmpty, "en-US"))
        assertTrue(hasStoredPreferenceEntries(storedEmpty, " EN-US "))
        assertFalse(hasStoredPreferenceEntries(storedEmpty, "fr-FR"))
        assertFalse(hasStoredPreferenceEntries(storedEmpty, "  "))

        val storedNonEmpty = ListenPreferences(routesByLanguage = mapOf("en-US" to listOf(entry)))
        assertTrue(hasStoredPreferenceEntries(storedNonEmpty, "en_us"))
        assertFalse(hasStoredPreferenceEntries(ListenPreferences.Default, "en-US"))
    }

    @Test
    fun externalStoredEntriesRemainEligibleAndKeepUserOrder() {
        val externalPackage = "com.example.tts"
        val externalLabel = "Example TTS"
        val externalOnline = route("ext-online", network = true, enginePackage = externalPackage, engineLabel = externalLabel)
        val externalLocal = route("ext-local", enginePackage = externalPackage, engineLabel = externalLabel)
        val engines = listOf(
            googleInstall(googleLocalVoice, googleOnlineVoice),
            install(
                externalPackage,
                externalLabel,
                listOf(
                    voice("ext-online", network = true, enginePackage = externalPackage, engineLabel = externalLabel),
                    voice("ext-local", enginePackage = externalPackage, engineLabel = externalLabel),
                ),
            ),
        )
        val consent = setNetworkApproval(
            approveEngine(googleOnlineConsent(), externalPackage),
            externalPackage,
            true,
        )
        val stored = listOf(
            ListenPreferenceEntry(externalOnline),
            ListenPreferenceEntry(googleLocalVoice.toRoute()),
            ListenPreferenceEntry(externalLocal),
        )
        val prefs = ListenPreferences(routesByLanguage = mapOf("en-US" to stored))
        val candidates = resolveRouteCandidates("en-US", engines, consent, prefs)
        assertEquals(stored.map { it.route }, candidates.map { it.route })
        assertEquals(listOf(0, 1, 2), candidates.map { it.preferenceIndex })
        assertTrue(candidates.all { it.authorized && it.availability == null })
        assertEquals(candidates, usableRouteCandidates(candidates))
        assertEquals(stored, prefs.entriesFor("en-US"))
    }

    @Test
    fun resolveDefaultChoosesGoogleOnlineWhenAuthorizedOnline() {
        val engines = listOf(
            googleInstall(googleLocalVoice, googleOnlineVoice),
            install(
                "com.example.tts",
                "Example TTS",
                listOf(
                    voice("ext", enginePackage = "com.example.tts", engineLabel = "Example TTS"),
                ),
            ),
        )
        val consent = approveEngine(googleOnlineConsent(), "com.example.tts")
        val candidates = resolveRouteCandidates("en-US", engines, consent, ListenPreferences.Default)
        assertEquals(2, candidates.size)
        val first = candidates.first()
        assertEquals(googleOnlineVoice.toRoute(), first.route)
        assertEquals(0, first.preferenceIndex)
        assertTrue(first.enabled)
        assertTrue(first.authorized)
        assertNull(first.availability)
        assertTrue(first.isDefaultGoogleOnline)
        assertFalse(candidates[1].isDefaultGoogleOnline)
        assertTrue(candidates.none { it.route.enginePackage == "com.example.tts" })
        assertEquals(candidates, usableRouteCandidates(candidates))
        assertEquals(first, usableRouteCandidates(candidates).firstOrNull())
    }

    @Test
    fun resolveOfflineFallsBackToGoogleLocal() {
        val engines = listOf(googleInstall(googleLocalVoice, googleOnlineVoice))
        val candidates = resolveRouteCandidates(
            "en-US",
            engines,
            googleOnlineConsent(),
            ListenPreferences.Default,
            offline = true,
        )
        val online = candidates.first { routeKey(it.route) == routeKey(googleOnlineVoice.toRoute()) }
        assertEquals(SpeechAvailabilityIssue.Offline, online.availability)
        assertTrue(online.authorized)
        assertFalse(usableRouteCandidates(candidates).contains(online))
        val first = usableRouteCandidates(candidates).firstOrNull()
        assertEquals(googleLocalVoice.toRoute(), first?.route)
        assertNull(first?.availability)
    }

    @Test
    fun resolveLocalOnlyExcludesGoogleOnlineAndSelectsLocal() {
        val engines = listOf(googleInstall(googleLocalVoice, googleOnlineVoice))
        val candidates = resolveRouteCandidates(
            "en-US",
            engines,
            googleLocalOnlyConsent(),
            ListenPreferences.Default,
        )
        val online = candidates.first { routeKey(it.route) == routeKey(googleOnlineVoice.toRoute()) }
        assertEquals(SpeechAvailabilityIssue.LocalOnlyExcluded, online.availability)
        assertFalse(online.authorized)
        assertTrue(online.isDefaultGoogleOnline)
        assertFalse(usableRouteCandidates(candidates).contains(online))
        assertEquals(googleLocalVoice.toRoute(), usableRouteCandidates(candidates).firstOrNull()?.route)
    }

    @Test
    fun resolveMapsEngineStatesAndMissingEngineToIssues() {
        val routes = listOf(
            route("v", enginePackage = "com.missing.tts", engineLabel = "Missing TTS"),
            route("v", enginePackage = "com.absent.tts", engineLabel = "Absent TTS"),
            route("v", enginePackage = "com.failing.tts", engineLabel = "Failing TTS"),
            route("v", enginePackage = "com.unsupported.tts", engineLabel = "Unsupported TTS"),
            route("v", enginePackage = "com.missingdata.tts", engineLabel = "Missing Data TTS"),
        )
        val engines = listOf(
            install(
                "com.absent.tts",
                "Absent TTS",
                listOf(voice("v", enginePackage = "com.absent.tts", engineLabel = "Absent TTS")),
                SpeechEngineState.Absent,
            ),
            install(
                "com.failing.tts",
                "Failing TTS",
                listOf(voice("v", enginePackage = "com.failing.tts", engineLabel = "Failing TTS")),
                SpeechEngineState.InitFailure,
            ),
            install(
                "com.unsupported.tts",
                "Unsupported TTS",
                listOf(voice("v", enginePackage = "com.unsupported.tts", engineLabel = "Unsupported TTS")),
                SpeechEngineState.UnsupportedLanguage,
            ),
            install(
                "com.missingdata.tts",
                "Missing Data TTS",
                listOf(voice("v", enginePackage = "com.missingdata.tts", engineLabel = "Missing Data TTS")),
                SpeechEngineState.MissingData,
            ),
        )
        val prefs = ListenPreferences(
            routesByLanguage = mapOf("en-US" to routes.map { ListenPreferenceEntry(it) }),
        )
        val candidates = resolveRouteCandidates("en-US", engines, googleOnlineConsent(), prefs)
        assertEquals(
            listOf(
                SpeechAvailabilityIssue.EngineAbsent,
                SpeechAvailabilityIssue.EngineAbsent,
                SpeechAvailabilityIssue.InitFailure,
                SpeechAvailabilityIssue.UnsupportedLanguage,
                SpeechAvailabilityIssue.MissingData,
            ),
            candidates.map { it.availability },
        )
        assertTrue(candidates.none { it.authorized })
    }

    @Test
    fun resolveStoredRouteNotDiscoveredIsMissingVoice() {
        val readyEngine = install(
            "com.ready.tts",
            "Ready TTS",
            listOf(voice("present", enginePackage = "com.ready.tts", engineLabel = "Ready TTS")),
        )
        val routes = listOf(
            route("gone", enginePackage = "com.ready.tts", engineLabel = "Ready TTS"),
            route("present", locale = "fr-FR", enginePackage = "com.ready.tts", engineLabel = "Ready TTS"),
            route(
                "present",
                network = true,
                enginePackage = "com.ready.tts",
                engineLabel = "Ready TTS",
            ),
        )
        val prefs = ListenPreferences(
            routesByLanguage = mapOf("en-US" to routes.map { ListenPreferenceEntry(it) }),
        )
        val candidates = resolveRouteCandidates("en-US", listOf(readyEngine), googleOnlineConsent(), prefs)
        assertEquals(3, candidates.size)
        assertTrue(candidates.all { it.availability == SpeechAvailabilityIssue.MissingVoice })
    }

    @Test
    fun resolveDisabledEntryIncludedButNotUsable() {
        val disabledRoute = googleLocalVoice.toRoute()
        val prefs = ListenPreferences(
            routesByLanguage = mapOf(
                "en-US" to listOf(ListenPreferenceEntry(disabledRoute, enabled = false)),
            ),
        )
        val candidates = resolveRouteCandidates(
            "en-US",
            listOf(googleInstall(googleLocalVoice, googleOnlineVoice)),
            googleOnlineConsent(),
            prefs,
        )
        assertEquals(1, candidates.size)
        val candidate = candidates.single()
        assertFalse(candidate.enabled)
        assertTrue(candidate.authorized)
        assertEquals(SpeechAvailabilityIssue.Disabled, candidate.availability)
        assertTrue(usableRouteCandidates(candidates).isEmpty())
        assertNull(usableRouteCandidates(candidates).firstOrNull())
    }

    @Test
    fun resolveRevokedConsentNeverLeaksStoredRoute() {
        val engines = listOf(googleInstall(googleLocalVoice, googleOnlineVoice))
        val stored = defaultPreferenceEntries("en-US", engines, googleOnlineConsent())
        val prefs = ListenPreferences(routesByLanguage = mapOf("en-US" to stored))
        val candidates = resolveRouteCandidates(
            "en-US",
            engines,
            revokeEngine(googleOnlineConsent(), GOOGLE_TTS_PACKAGE),
            prefs,
        )
        assertEquals(stored.map { it.route }, candidates.map { it.route })
        candidates.forEach { candidate ->
            assertFalse(candidate.authorized)
            assertEquals(SpeechAvailabilityIssue.NotApproved, candidate.availability)
        }
        assertTrue(usableRouteCandidates(candidates).isEmpty())
        assertNull(usableRouteCandidates(candidates).firstOrNull())
        assertEquals(stored, prefs.entriesFor("en-US"))
    }

    @Test
    fun nonSystemDefaultEngineVoiceIsProviderNotDefaultForNarration() {
        val externalPackage = "com.ext.tts"
        val externalVoice = voice("ext", enginePackage = externalPackage, engineLabel = "Ext TTS")
        val engines = listOf(
            install(
                externalPackage,
                "Ext TTS",
                listOf(externalVoice),
                isSystemDefault = false,
            ),
        )
        val consent = setNetworkApproval(approveEngine(ListenConsentState(), externalPackage), externalPackage, true)
        val prefs = ListenPreferences(
            routesByLanguage = mapOf("en-US" to listOf(ListenPreferenceEntry(externalVoice.toRoute()))),
        )
        val candidates = resolveRouteCandidates("en-US", engines, consent, prefs)
        val candidate = candidates.single()
        assertEquals(SpeechAvailabilityIssue.ProviderNotDefault, candidate.availability)
        assertTrue(usableRouteCandidates(candidates).isEmpty())
    }

    @Test
    fun resolveNetworkUnapprovedAndExternalUnapprovedStatuses() {
        val externalPackage = "com.ext.tts"
        val engines = listOf(
            googleInstall(googleLocalVoice, googleOnlineVoice),
            install(
                externalPackage,
                "Ext TTS",
                listOf(voice("ext", enginePackage = externalPackage, engineLabel = "Ext TTS")),
            ),
        )
        val consent = approveEngine(ListenConsentState(localOnly = false), GOOGLE_TTS_PACKAGE)
        val externalRoute = route("ext", enginePackage = externalPackage, engineLabel = "Ext TTS")
        val prefs = ListenPreferences(
            routesByLanguage = mapOf(
                "en-US" to listOf(
                    ListenPreferenceEntry(googleOnlineVoice.toRoute()),
                    ListenPreferenceEntry(googleLocalVoice.toRoute()),
                    ListenPreferenceEntry(externalRoute),
                ),
            ),
        )
        val candidates = resolveRouteCandidates("en-US", engines, consent, prefs)

        val online = candidates.first { routeKey(it.route) == routeKey(googleOnlineVoice.toRoute()) }
        assertEquals(SpeechAvailabilityIssue.NetworkNotApproved, online.availability)
        assertFalse(online.authorized)

        val local = candidates.first { routeKey(it.route) == routeKey(googleLocalVoice.toRoute()) }
        assertNull(local.availability)
        assertTrue(local.authorized)

        val external = candidates.first { it.route.enginePackage == externalPackage }
        assertEquals(SpeechAvailabilityIssue.NotApproved, external.availability)
        assertFalse(external.authorized)

        assertEquals(listOf(local), usableRouteCandidates(candidates))
        assertEquals(googleLocalVoice.toRoute(), usableRouteCandidates(candidates).firstOrNull()?.route)
    }

    @Test
    fun resolvePreservesStoredOrderAndDeduplicatesWithoutMutatingPreferences() {
        val stored = listOf(
            ListenPreferenceEntry(googleLocalVoice.toRoute()),
            ListenPreferenceEntry(googleOnlineVoice.toRoute()),
            ListenPreferenceEntry(googleLocalVoice.toRoute()),
        )
        val prefs = ListenPreferences(
            routesByLanguage = mapOf("en-US" to stored),
            rate = 1.25f,
            pitch = 0.9f,
            follow = true,
            headphonesOnly = true,
        )
        val candidates = resolveRouteCandidates(
            "en-US",
            listOf(googleInstall(googleLocalVoice, googleOnlineVoice)),
            googleOnlineConsent(),
            prefs,
        )
        assertEquals(listOf(0, 1), candidates.map { it.preferenceIndex })
        assertEquals(listOf(googleLocalVoice.toRoute(), googleOnlineVoice.toRoute()), candidates.map { it.route })
        assertEquals(googleLocalVoice.toRoute(), usableRouteCandidates(candidates).firstOrNull()?.route)
        assertTrue(candidates[1].isDefaultGoogleOnline)
        assertEquals(stored, prefs.entriesFor("en-US"))
        assertEquals(1.25f, prefs.rate, 0.0001f)
        assertEquals(0.9f, prefs.pitch, 0.0001f)
        assertTrue(prefs.follow)
        assertTrue(prefs.headphonesOnly)
    }

    @Test
    fun issueLabelsAreSafeAndConstantsMatchContract() {
        assertNull(issueLabel(null))
        SpeechAvailabilityIssue.values().forEach { issue ->
            val label = issueLabel(issue) ?: error("Missing label for $issue")
            assertTrue(label.isNotBlank())
            assertFalse(label.contains("http", ignoreCase = true))
            assertFalse(label.contains("\n"))
            assertFalse(label.contains("."))
        }
        assertEquals("Offline", issueLabel(SpeechAvailabilityIssue.Offline))
        assertEquals("LitApp voice preview.", NEUTRAL_PREVIEW_PHRASE)
        assertEquals("com.google.android.tts", GOOGLE_TTS_PACKAGE)
        assertEquals("Google Speech Recognition & Synthesis", GOOGLE_ENGINE_LABEL)
    }
}
