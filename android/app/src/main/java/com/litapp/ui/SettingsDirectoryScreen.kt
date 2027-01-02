package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** SET67: one directory of existing defaults and links; it owns no store and never fetches. */
@Composable
internal fun SettingsDirectoryScreen(
    state: AppState,
    palette: Palette,
    onOpenLanguage: () -> Unit,
) {
    val density = LocalDensityTokens.current
    val locale = state.listenLanguageTag()
    val route = listenDisplayedNarratableRoute(
        localeTag = locale,
        engines = state.listenEngines,
        consent = state.listenConsent,
        preferences = state.listenPreferences,
        liveRouteKey = listenLiveRouteKey(
            state.listenState.workId,
            state.listenState.status,
            state.listenState.routeKey,
        ),
    )
    val listening = SettingsListeningSummary(
        route = route,
        savedVoiceCount = if (state.listenEngines.isEmpty()) 0 else state.listenPreferences.entriesFor(locale).size,
        voiceLabel = route?.let {
            listenVoiceLabel(it, listenVoicePeers(locale, state.listenEngines, state.listenPreferences))
        },
        rate = state.listenPreferences.rate,
        pitch = state.listenPreferences.pitch,
        follow = state.listenPreferences.follow,
        headphonesOnly = state.listenPreferences.headphonesOnly,
    )
    val rows = settingsHubRows(
        SettingsHubInput(
            language = state.language,
            readerSettings = state.readerSettings,
            listening = listening,
            themeMode = state.themeMode,
            density = state.layoutDensity,
        ),
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = density.gutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Settings",
            color = palette.ink,
            style = AppType.screenTitle,
            modifier = Modifier.semantics { heading() },
        )
        GroupedCard(palette = palette) {
            rows.forEachIndexed { index, row ->
                GroupedRow(
                    title = row.title,
                    subtitle = row.summary,
                    icon = when (row.id) {
                        SettingsRowId.CatalogueLanguage -> LitIcons.Globe
                        SettingsRowId.ReadingDefaults -> LitIcons.BookOpen
                        SettingsRowId.ListeningDefaults -> LitIcons.Listen
                        SettingsRowId.Appearance -> Icons.Filled.Settings
                        SettingsRowId.Downloads -> LitIcons.Download
                        SettingsRowId.Privacy -> LitIcons.Lock
                        SettingsRowId.About -> Icons.Filled.Info
                    },
                    palette = palette,
                    showDivider = index != rows.lastIndex,
                    onClick = {
                        if (row.id == SettingsRowId.CatalogueLanguage) {
                            onOpenLanguage()
                        } else {
                            when (row.route) {
                                Route.ReaderSettings -> state.openReaderSettings(from = SETTINGS_HUB_ORIGIN)
                                Route.ListeningSettings -> state.openListeningSettings(from = SETTINGS_HUB_ORIGIN)
                                Route.Appearance -> state.openAppearance(from = SETTINGS_HUB_ORIGIN)
                                Route.Privacy -> state.openPrivacy(from = SETTINGS_HUB_ORIGIN)
                                Route.Offline -> state.openOffline(from = SETTINGS_HUB_ORIGIN)
                                null -> Unit
                                else -> state.tab = row.route
                            }
                        }
                    },
                )
            }
        }
        Text(
            "Defaults are shared with the in-context Reader, Listen and appearance controls.",
            color = palette.mut,
            style = AppType.supporting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
