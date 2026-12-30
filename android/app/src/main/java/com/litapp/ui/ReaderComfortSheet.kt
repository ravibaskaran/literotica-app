package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * In-place reading comfort sheet (NX-05). Every control applies immediately
 * through [onSettingsChange], so dismissing the sheet keeps the previewed
 * changes: there is no cancel or revert. Only page appearance changes here;
 * the app theme and density are untouched, and nothing is stored to disk by
 * this sheet (persistence stays with the caller's settings owner).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderComfortSheet(
    settings: ReaderSettings,
    palette: Palette,
    onSettingsChange: (ReaderSettings) -> Unit,
    onDismiss: () -> Unit,
    onOpenFullSettings: () -> Unit,
) {
    val density = LocalDensityTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reader = readerPalette(settings.palette, palette)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = density.gutter)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Reading comfort",
                color = palette.ink,
                style = AppType.sectionTitle,
                modifier = Modifier.semantics { heading() },
            )
            ReaderSettingsPreview(settings = settings, reader = reader, palette = palette)
            ReaderStepperRow(
                field = ReaderStepField.TextSize,
                settings = settings,
                palette = palette,
                onSettingsChange = onSettingsChange,
            )
            ReaderStepperRow(
                field = ReaderStepField.LineSpacing,
                settings = settings,
                palette = palette,
                onSettingsChange = onSettingsChange,
            )
            ReaderPageThemeSection(
                settings = settings,
                palette = palette,
                onSettingsChange = onSettingsChange,
                fullSettings = false,
            )

            Spacer(Modifier.height(4.dp))
            AppButton(
                label = "Done",
                onClick = onDismiss,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Primary,
            )
            AppButton(
                label = "Full settings",
                onClick = onOpenFullSettings,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Secondary,
            )
        }
    }
}
