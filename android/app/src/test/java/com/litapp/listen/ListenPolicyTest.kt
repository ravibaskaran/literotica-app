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
    ) = SpeechVoice(
        enginePackage = enginePackage,
        engineLabel = engineLabel,
        voiceName = name,
        localeTag = locale,
        networkRequired = network,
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
    )

    private fun install(
        enginePackage: String,
        engineLabel: String,
        voices: List<SpeechVoice>,
        state: SpeechEngineState = SpeechEngineState.Ready,
    ) = SpeechEngineInstall(
        enginePackage = enginePackage,
        engineLabel = engineLabel,
        state = state,
        voices = voices,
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
    fun networkApprovalIsSeparateFromEngineApproval() {
        val approvedOnly = approveEngine(ListenConsentState(localOnly = false), GOOGLE_TTS_PACKAGE)
        assertEquals(
            SpeechAvailabilityIssue.NetworkNotApproved,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), approvedOnly),
        )
        assertNull(routeAuthorizationIssue(googleLocalVoice.toRoute(), approvedOnly))

        val networkApproved = setNetworkApproval(approvedOnly, GOOGLE_TTS_PACKAGE, true)
        assertTrue(isRouteAuthorized(googleOnlineVoice.toRoute(), networkApproved))

        val networkRemoved = setNetworkApproval(networkApproved, GOOGLE_TTS_PACKAGE, false)
        assertEquals(
            SpeechAvailabilityIssue.NetworkNotApproved,
            routeAuthorizationIssue(googleOnlineVoice.toRoute(), networkRemoved),
        )
        assertTrue(GOOGLE_TTS_PACKAGE in networkRemoved.approvedEngines)
        assertFalse(GOOGLE_TTS_PACKAGE in networkRemoved.networkApprovedEngines)
    }

    @Test
    fun networkApprovalDoesNotImplicitlyApproveEngine() {
        val externalPackage = "com.example.tts"
        val consent = setNetworkApproval(ListenConsentState(localOnly = false), externalPackage, true)
        assertTrue(externalPackage in consent.networkApprovedEngines)
        assertFalse(externalPackage in consent.approvedEngines)
        val externalRoute = route(
            "external-online",
            network = true,
            enginePackage = externalPackage,
            engineLabel = "Example TTS",
        )
        assertEquals(SpeechAvailabilityIssue.NotApproved, routeAuthorizationIssue(externalRoute, consent))
    }

    @Test
    fun externalEngineRequiresExplicitApprovalAndNetworkPermission() {
        val externalPackage = "com.example.tts"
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

        val networkApproved = setNetworkApproval(approved, externalPackage, true)
        assertTrue(isRouteAuthorized(externalOnline, networkApproved))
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
    fun defaultEntriesOrderGoogleOnlineThenGoogleLocalThenExternal() {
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
        assertEquals(
            listOf("zz-online", "aa-local", "voice-a", "voice-b", "voice-a"),
            entries.map { it.route.voiceName },
        )
        assertEquals(
            listOf(GOOGLE_TTS_PACKAGE, GOOGLE_TTS_PACKAGE, "com.acme.tts", "com.acme.tts", "com.beta.tts"),
            entries.map { it.route.enginePackage },
        )
        assertTrue(entries.all { it.enabled })
    }

    @Test
    fun defaultEntriesIncludeOnlyReadySameLanguageVoicesWithoutDuplicates() {
        val ready = googleInstall(
            voice("online-en", locale = "en-US", network = true),
            voice("online-en", locale = "en_us", network = true),
            voice("local-en", locale = "EN-US", network = false),
            voice("local-gb", locale = "en-GB", network = false),
            voice("local-fr", locale = "fr-FR", network = false),
        )
        val engines = listOf(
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
        val entries = defaultPreferenceEntries("en-US", engines, googleOnlineConsent())
        assertEquals(listOf("online-en", "local-en", "local-gb"), entries.map { it.route.voiceName })
        assertEquals(entries.size, entries.map { routeKey(it.route) }.distinct().size)
        assertTrue(entries.none { it.route.localeTag.startsWith("fr", ignoreCase = true) })
        assertTrue(entries.all { it.enabled })
        assertTrue(defaultPreferenceEntries("ja-JP", engines, googleOnlineConsent()).isEmpty())
        assertTrue(defaultPreferenceEntries("  ", engines, googleOnlineConsent()).isEmpty())
        assertTrue(defaultPreferenceEntries("en-US", emptyList(), googleOnlineConsent()).isEmpty())
    }

    @Test
    fun defaultEntriesKeepExternalVoicesEnabledBeforeApproval() {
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
        assertEquals(3, entries.size)
        assertTrue(entries.all { it.enabled })

        val candidates = resolveRouteCandidates("en-US", engines, ListenConsentState(), ListenPreferences.Default)
        assertEquals(3, candidates.size)
        assertTrue(candidates.all { !it.authorized })
        assertTrue(candidates.all { it.availability == SpeechAvailabilityIssue.NotApproved })
        assertTrue(usableRouteCandidates(candidates).isEmpty())
        assertNull(firstUsableRoute(candidates))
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
        assertEquals(3, defaults.size)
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
        assertEquals(3, candidates.size)
        val first = candidates.first()
        assertEquals(googleOnlineVoice.toRoute(), first.route)
        assertEquals(0, first.preferenceIndex)
        assertTrue(first.enabled)
        assertTrue(first.authorized)
        assertNull(first.availability)
        assertTrue(first.isDefaultGoogleOnline)
        assertFalse(candidates[1].isDefaultGoogleOnline)
        assertFalse(candidates[2].isDefaultGoogleOnline)
        assertEquals(candidates, usableRouteCandidates(candidates))
        assertEquals(first, firstUsableRoute(candidates))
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
        val first = firstUsableRoute(candidates)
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
        assertEquals(googleLocalVoice.toRoute(), firstUsableRoute(candidates)?.route)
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
        assertNull(firstUsableRoute(candidates))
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
        assertNull(firstUsableRoute(candidates))
        assertEquals(stored, prefs.entriesFor("en-US"))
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
        val candidates = resolveRouteCandidates("en-US", engines, consent, ListenPreferences.Default)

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
        assertEquals(googleLocalVoice.toRoute(), firstUsableRoute(candidates)?.route)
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
        assertEquals(googleLocalVoice.toRoute(), firstUsableRoute(candidates)?.route)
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
