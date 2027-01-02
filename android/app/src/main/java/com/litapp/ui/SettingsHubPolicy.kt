package com.litapp.ui

import com.litapp.core.LitLanguage
import com.litapp.listen.ListenPreferences
import com.litapp.listen.SpeechRoute

/**
 * SET67: the one Settings directory. Every row summarises a value another owner already
 * stores (ThemeStore, ReaderSettingsStore, ListenPreferencesStore, LanguageSheet), so this
 * file reads current values and never keeps a preference, key or copy of its own.
 * No Android imports: the screen supplies owner values, tests supply fixtures.
 */

internal enum class SettingsRowId {
    CatalogueLanguage,
    ReadingDefaults,
    ListeningDefaults,
    Appearance,
    Downloads,
    Privacy,
    About,
}

/** A row opens the catalogue language sheet when [route] is null, otherwise that route. */
internal data class SettingsRow(
    val id: SettingsRowId,
    val title: String,
    val summary: String,
    val route: Route?,
)

internal data class SettingsHubInput(
    val language: LitLanguage,
    val readerSettings: ReaderSettings,
    val listening: SettingsListeningSummary = SettingsListeningSummary(),
    val themeMode: ThemeMode,
    val density: LayoutDensity,
)

internal fun settingsHubRows(input: SettingsHubInput): List<SettingsRow> = listOf(
    SettingsRow(
        id = SettingsRowId.CatalogueLanguage,
        title = "Catalogue language",
        summary = input.language.nativeName,
        route = null,
    ),
    SettingsRow(
        id = SettingsRowId.ReadingDefaults,
        title = "Reading defaults",
        summary = settingsReadingSummary(input.readerSettings),
        route = Route.ReaderSettings,
    ),
    SettingsRow(
        id = SettingsRowId.ListeningDefaults,
        title = "Listening defaults",
        summary = settingsListeningSummary(input.listening),
        route = Route.ListeningSettings,
    ),
    SettingsRow(
        id = SettingsRowId.Appearance,
        title = "Appearance",
        summary = settingsAppearanceSummary(input.themeMode, input.density),
        route = Route.Appearance,
    ),
    SettingsRow(
        id = SettingsRowId.Downloads,
        title = "Downloads",
        summary = "Saved offline copies and offline search",
        route = Route.Offline,
    ),
    SettingsRow(
        id = SettingsRowId.Privacy,
        title = "Privacy & storage",
        summary = "Backup, saved login and LitXDB",
        route = Route.Privacy,
    ),
    SettingsRow(
        id = SettingsRowId.About,
        title = "About LitApp",
        summary = "Version, source code and licences",
        route = Route.About,
    ),
)

/** SET67: the directory and its stored choices are reachable without a saved login. */
internal fun settingsRowRequiresAccount(id: SettingsRowId): Boolean = when (id) {
    SettingsRowId.CatalogueLanguage,
    SettingsRowId.ReadingDefaults,
    SettingsRowId.ListeningDefaults,
    SettingsRowId.Appearance,
    SettingsRowId.Downloads,
    SettingsRowId.Privacy,
    SettingsRowId.About -> false
}

/**
 * The origin every hub row passes to its child editor (`openReaderSettings(from = ...)`,
 * `openListeningSettings(from = ...)`, `openAppearance`, `openPrivacy`), so AppState's Back
 * visits Settings before the tab. The Reader keeps its own Aa origin, so full settings opened
 * from Aa still returns to the same passage.
 */
internal val SETTINGS_HUB_ORIGIN: Route = Route.Settings

/** Day/Night profile, typography, size, page theme and reading mode, from the active profile. */
internal fun settingsReadingSummary(settings: ReaderSettings): String =
    "${readerProfileSummary(settings)} · ${readerModeSummary(settings)}"

internal fun settingsAppearanceSummary(themeMode: ThemeMode, density: LayoutDensity): String =
    appearanceThemeChoices(themeMode).first { it.selected }.label +
        " · " +
        appearanceDensityChoices(density).first { it.selected }.title

internal enum class SettingsVoiceStatus { Ready, Unavailable, NoVoice }

/**
 * Listening defaults for the current catalogue language. [route] is the effective narratable
 * route (`listenDisplayedNarratableRoute`), [voiceLabel] is `listenVoiceLabel(route, peers)`.
 */
internal data class SettingsListeningSummary(
    val route: SpeechRoute? = null,
    val savedVoiceCount: Int = 0,
    val voiceLabel: String? = null,
    val rate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val follow: Boolean = false,
    val headphonesOnly: Boolean = false,
) {
    val status: SettingsVoiceStatus
        get() = settingsVoiceStatus(route, savedVoiceCount)
}

/** A stored voice that is currently unusable reads differently from no voice at all. */
internal fun settingsVoiceStatus(route: SpeechRoute?, savedVoiceCount: Int): SettingsVoiceStatus = when {
    route != null -> SettingsVoiceStatus.Ready
    savedVoiceCount > 0 -> SettingsVoiceStatus.Unavailable
    else -> SettingsVoiceStatus.NoVoice
}

internal fun settingsListeningSummary(input: SettingsListeningSummary): String = when (input.status) {
    SettingsVoiceStatus.NoVoice -> "Choose a voice"
    SettingsVoiceStatus.Unavailable -> "Voice unavailable · Choose a voice"
    SettingsVoiceStatus.Ready -> listOfNotNull(
        input.voiceLabel?.takeIf { it.isNotBlank() },
        input.route?.let(::listenProviderLocalityLabel),
        settingsSpeedLabel(input.rate),
        settingsPitchSummary(input.pitch),
        "Follow on".takeIf { input.follow },
        "Headphones only".takeIf { input.headphonesOnly },
    ).joinToString(" · ")
}

/** Pitch as the Listen screen shows it, or null at the stored default. */
internal fun settingsPitchSummary(pitch: Float): String? =
    listenPitchLabel(pitch)
        .takeIf { it != listenPitchLabel(ListenPreferences.Default.pitch) }
        ?.let { "$it pitch" }

// shortcut: mirrors the private ListenUi.formatRate so this file stays Android-free; make that
// function internal and delete this copy when the two are next edited together.
internal fun settingsSpeedLabel(rate: Float): String {
    if (!rate.isFinite()) return "1.0×"
    val rounded = kotlin.math.round(rate * 100f) / 100f
    return if (kotlin.math.abs(rounded - rounded.toInt().toFloat()) < 0.005f) {
        "${rounded.toInt()}.0×"
    } else {
        "$rounded×"
    }
}

internal enum class LanguageChangeOutcome { Unchanged, Apply, Confirm }

internal data class LanguageChangeWarning(
    val title: String,
    val message: String,
    val cancelLabel: String,
    val confirmLabel: String,
)

internal data class LanguageChangeDecision(
    val outcome: LanguageChangeOutcome,
    val warning: LanguageChangeWarning? = null,
)

/**
 * UX-0.6.7 finding 1: only a change that would stop narration asks first. The Confirm path must
 * still call AppState.chooseLanguage, so its existing safety stop runs unchanged; Cancel changes
 * nothing. [narrationWouldStop] is `listenFollowSessionIsLive(workId, status)`, which stays true
 * while narration is merely paused.
 */
internal fun languageChangeDecision(
    current: LitLanguage,
    requested: LitLanguage,
    narrationWouldStop: Boolean,
): LanguageChangeDecision = when {
    requested == current -> LanguageChangeDecision(LanguageChangeOutcome.Unchanged)
    narrationWouldStop -> LanguageChangeDecision(
        outcome = LanguageChangeOutcome.Confirm,
        warning = LanguageChangeWarning(
            title = "Change catalogue language?",
            message = "Changing the catalogue language to ${requested.englishName} stops narration. " +
                "Your reading place and saved voices stay as they are.",
            cancelLabel = "Cancel",
            confirmLabel = "Change language",
        ),
    )
    else -> LanguageChangeDecision(LanguageChangeOutcome.Apply)
}

internal enum class LanguageMarkerPlacement { Inline, Stacked }

/** Below this width per font-scale unit the trailing "Selected" word squeezes both names. */
internal const val LANGUAGE_MARKER_INLINE_MIN_WIDTH_DP = 280f

/**
 * UX-0.6.7 finding 3: the language row gives each name one line beside a fixed Selected row, so a
 * long native or English name loses its tail. The marker moves under the names instead.
 */
internal fun languageMarkerPlacement(availableWidthDp: Float, fontScale: Float): LanguageMarkerPlacement {
    if (!availableWidthDp.isFinite()) return LanguageMarkerPlacement.Inline
    val scale = if (fontScale.isFinite() && fontScale > 0f) fontScale else 1f
    return if (availableWidthDp / scale < LANGUAGE_MARKER_INLINE_MIN_WIDTH_DP) {
        LanguageMarkerPlacement.Stacked
    } else {
        LanguageMarkerPlacement.Inline
    }
}
