package com.litapp.ui

import com.litapp.core.LitLanguage
import com.litapp.core.ReaderFontFamily
import com.litapp.core.ReaderProfileMode
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.SpeechRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsHubPolicyTest {

    private fun localVoice(localeTag: String = "en-US"): SpeechRoute = SpeechRoute(
        enginePackage = GOOGLE_TTS_PACKAGE,
        engineLabel = "Google Speech Recognition & Synthesis",
        voiceName = "en-us-x-sfg#local",
        localeTag = localeTag,
        networkRequired = false,
    )

    private fun hubInput(
        language: LitLanguage = LitLanguage.English,
        readerSettings: ReaderSettings = ReaderSettings(),
        listening: SettingsListeningSummary = SettingsListeningSummary(),
        themeMode: ThemeMode = ThemeMode.System,
        density: LayoutDensity = LayoutDensity.Compact,
    ) = SettingsHubInput(
        language = language,
        readerSettings = readerSettings,
        listening = listening,
        themeMode = themeMode,
        density = density,
    )

    @Test
    fun reading_summary_names_the_active_profile_typography_and_mode() {
        assertEquals("Day · 21 sp · Serif · Match app · Scroll", settingsReadingSummary(ReaderSettings()))

        val night = ReaderSettings(
            palette = ReaderPaletteName.Night,
            fontScale = 24f / 21f,
            pageMode = ReaderPageMode.Paginated,
            profileMode = ReaderProfileMode.Night,
            fontFamily = ReaderFontFamily.Monospace,
        )
        assertEquals("Night · 24 sp · Mono · Night · Pages", settingsReadingSummary(night))
    }

    @Test
    fun appearance_summary_is_theme_and_density_only() {
        assertEquals("System · Compact", settingsAppearanceSummary(ThemeMode.System, LayoutDensity.Compact))
        assertEquals("Dark · Spacious", settingsAppearanceSummary(ThemeMode.Dark, LayoutDensity.Spacious))
        assertEquals("Light · Compact", settingsAppearanceSummary(ThemeMode.Light, LayoutDensity.Compact))
    }

    @Test
    fun listening_summary_distinguishes_no_voice_from_an_unavailable_voice() {
        assertEquals(SettingsVoiceStatus.NoVoice, SettingsListeningSummary().status)
        assertEquals("Choose a voice", settingsListeningSummary(SettingsListeningSummary()))

        val unavailable = SettingsListeningSummary(route = null, savedVoiceCount = 2)
        assertEquals(SettingsVoiceStatus.Unavailable, unavailable.status)
        assertEquals("Voice unavailable · Choose a voice", settingsListeningSummary(unavailable))
    }

    @Test
    fun listening_summary_reports_the_ready_voice_rate_and_safety_controls() {
        val ready = SettingsListeningSummary(
            route = localVoice(),
            savedVoiceCount = 1,
            voiceLabel = "English",
        )
        assertEquals(SettingsVoiceStatus.Ready, ready.status)
        assertEquals("English · Google · On this device · 1.0×", settingsListeningSummary(ready))

        val tuned = ready.copy(
            rate = 1.5f,
            pitch = 1.15f,
            follow = true,
            headphonesOnly = true,
        )
        assertEquals(
            "English · Google · On this device · 1.5× · Higher pitch · Follow on · Headphones only",
            settingsListeningSummary(tuned),
        )

        val online = ready.copy(route = localVoice().copy(networkRequired = true), rate = 1.25f)
        assertEquals("English · Google · Online voice · 1.25×", settingsListeningSummary(online))

        val otherEngine = ready.copy(
            route = localVoice().copy(enginePackage = "com.samsung.android.tts", engineLabel = "Samsung TTS"),
        )
        assertEquals("English · Samsung TTS · On this device · 1.0×", settingsListeningSummary(otherEngine))
    }

    @Test
    fun pitch_summary_is_silent_at_the_default() {
        assertNull(settingsPitchSummary(1.0f))
        assertEquals("Lower pitch", settingsPitchSummary(0.85f))
        assertEquals("Higher pitch", settingsPitchSummary(1.15f))
    }

    @Test
    fun speed_labels_match_the_listen_screen_presets() {
        assertEquals("0.75×", settingsSpeedLabel(0.75f))
        assertEquals("1.0×", settingsSpeedLabel(1.0f))
        assertEquals("1.25×", settingsSpeedLabel(1.25f))
        assertEquals("1.5×", settingsSpeedLabel(1.5f))
        assertEquals("2.0×", settingsSpeedLabel(2.0f))
        assertEquals("1.0×", settingsSpeedLabel(Float.NaN))
    }

    @Test
    fun directory_rows_cover_every_owner_once_with_a_destination() {
        val rows = settingsHubRows(
            hubInput(
                language = LitLanguage.Portuguese,
                listening = SettingsListeningSummary(route = localVoice("pt-BR"), savedVoiceCount = 1, voiceLabel = "Portuguese (Brazil)"),
            ),
        )

        assertEquals(
            listOf(
                SettingsRowId.CatalogueLanguage,
                SettingsRowId.ReadingDefaults,
                SettingsRowId.ListeningDefaults,
                SettingsRowId.Appearance,
                SettingsRowId.Downloads,
                SettingsRowId.Privacy,
                SettingsRowId.About,
            ),
            rows.map { it.id },
        )
        assertEquals(
            listOf(null, Route.ReaderSettings, Route.ListeningSettings, Route.Appearance, Route.Offline, Route.Privacy, Route.About),
            rows.map { it.route },
        )
        assertEquals(
            listOf(
                "Catalogue language",
                "Reading defaults",
                "Listening defaults",
                "Appearance",
                "Downloads",
                "Privacy & storage",
                "About LitApp",
            ),
            rows.map { it.title },
        )
        rows.forEach { row ->
            assertTrue("Blank summary for ${row.id}", row.summary.isNotBlank())
        }
        // Long native names are shown whole; the row reflows instead of cutting them.
        assertEquals("Português", rows.first().summary)
    }

    @Test
    fun directory_summaries_follow_the_owner_values_they_are_given() {
        val base = settingsHubRows(hubInput())
        val changed = settingsHubRows(
            hubInput(
                language = LitLanguage.Romanian,
                readerSettings = ReaderSettings(
                    palette = ReaderPaletteName.Paper,
                    fontScale = 28f / 21f,
                    profileMode = ReaderProfileMode.Day,
                ),
                listening = SettingsListeningSummary(route = localVoice(), savedVoiceCount = 1, voiceLabel = "English", rate = 2.0f),
                themeMode = ThemeMode.Dark,
                density = LayoutDensity.Spacious,
            ),
        )

        assertEquals("English", base[0].summary)
        assertEquals("Română", changed[0].summary)
        assertEquals("Day · 28 sp · Serif · Paper · Scroll", changed[1].summary)
        assertEquals("English · Google · On this device · 2.0×", changed[2].summary)
        assertEquals("Dark · Spacious", changed[3].summary)
        // Links to existing destinations never change with a preference.
        assertEquals(base[4], changed[4])
        assertEquals(base[5], changed[5])
        assertEquals(base[6], changed[6])
    }

    @Test
    fun every_row_is_open_to_a_guest() {
        SettingsRowId.entries.forEach { id ->
            assertFalse("${id} must not need a saved login", settingsRowRequiresAccount(id))
        }
    }

    @Test
    fun hub_rows_are_settings_children_so_back_visits_the_directory_first() {
        val rows = settingsHubRows(hubInput())
        // The language row opens its sheet in place; every other row is a child editor that must
        // remember Settings as its origin, or Back skips the directory and lands on a tab.
        assertEquals(SettingsRowId.CatalogueLanguage, rows.first().id)
        assertNull(rows.first().route)
        assertEquals(Route.Settings, SETTINGS_HUB_ORIGIN)
        assertEquals(
            listOf(Route.ReaderSettings, Route.ListeningSettings, Route.Appearance, Route.Offline, Route.Privacy, Route.About),
            rows.drop(1).map { it.route },
        )
    }

    @Test
    fun same_language_is_a_no_op_with_or_without_narration() {
        for (narration in listOf(true, false)) {
            val decision = languageChangeDecision(LitLanguage.English, LitLanguage.English, narration)
            assertEquals(LanguageChangeOutcome.Unchanged, decision.outcome)
            assertNull(decision.warning)
        }
    }

    @Test
    fun changing_language_while_narration_is_live_asks_first() {
        val decision = languageChangeDecision(LitLanguage.English, LitLanguage.Spanish, narrationWouldStop = true)
        assertEquals(LanguageChangeOutcome.Confirm, decision.outcome)
        val warning = decision.warning
        assertNotNull(warning)
        assertEquals("Change catalogue language?", warning!!.title)
        assertEquals("Cancel", warning.cancelLabel)
        assertEquals("Change language", warning.confirmLabel)
        // The consequence names the target and promises the saved state survives.
        assertTrue(warning.message.contains("Spanish"))
        assertTrue(warning.message.contains("stops narration"))
        assertTrue(warning.message.contains("saved voices"))
    }

    @Test
    fun every_other_language_warns_while_narration_is_live_and_none_do_otherwise() {
        for (current in LitLanguage.entries) {
            for (requested in LitLanguage.entries) {
                if (current == requested) continue
                assertEquals(
                    LanguageChangeOutcome.Confirm,
                    languageChangeDecision(current, requested, narrationWouldStop = true).outcome,
                )
                val quiet = languageChangeDecision(current, requested, narrationWouldStop = false)
                assertEquals(LanguageChangeOutcome.Apply, quiet.outcome)
                assertNull(quiet.warning)
            }
        }
    }

    @Test
    fun the_selected_marker_stays_inline_until_the_row_runs_out_of_room() {
        // Default type at 392 dp: screen width minus gutters and row padding.
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(336f, 1f))
        // Android's "Large" step still fits both names beside the marker.
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(336f, 1.15f))
        // At 150% text the same row has 224 dp of layout for two names plus the marker.
        assertEquals(LanguageMarkerPlacement.Stacked, languageMarkerPlacement(336f, 1.5f))
        assertEquals(LanguageMarkerPlacement.Stacked, languageMarkerPlacement(392f, 1.5f))
        assertEquals(LanguageMarkerPlacement.Stacked, languageMarkerPlacement(260f, 1f))
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(700f, 2f))
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(280f, 1f))
    }

    @Test
    fun a_missing_font_scale_or_width_never_stacks_the_marker() {
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(336f, 0f))
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(336f, Float.NaN))
        assertEquals(LanguageMarkerPlacement.Inline, languageMarkerPlacement(Float.POSITIVE_INFINITY, 1f))
    }
}
