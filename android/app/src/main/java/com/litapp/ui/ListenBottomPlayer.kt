package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.litapp.listen.ListenPauseReason
import com.litapp.listen.ListenPlaybackStatus

/**
 * Truthful one line status for the lower player (NX-08). Blocking reasons
 * stay named here so they remain visible even while the player is collapsed;
 * the caller passes any raw message separately and it is shown as a notice.
 */
internal fun listenBottomStatusText(
    status: ListenPlaybackStatus,
    pauseReason: ListenPauseReason?,
): String = when (status) {
    ListenPlaybackStatus.Idle -> when (pauseReason) {
        ListenPauseReason.ConsentRevoked -> "Stopped: speech consent withdrawn"
        ListenPauseReason.ContentInvalidated -> "Stopped: passage unavailable"
        else -> "Not playing"
    }
    ListenPlaybackStatus.Preparing -> "Preparing narration"
    ListenPlaybackStatus.Playing -> "Playing on this device"
    ListenPlaybackStatus.Paused -> when (pauseReason) {
        ListenPauseReason.Timer -> "Paused by timer"
        ListenPauseReason.RevisionChanged -> "Paused: story updated"
        ListenPauseReason.NetworkLost -> "Paused: network lost"
        ListenPauseReason.AccessLost -> "Paused: access no longer available"
        else -> "Paused"
    }
    ListenPlaybackStatus.PausedForPrivacy -> when (pauseReason) {
        ListenPauseReason.ConsentRevoked -> "Paused: speech consent withdrawn"
        ListenPauseReason.HeadphonesLost -> "Paused: headphones disconnected"
        ListenPauseReason.RouteUncertain -> "Paused: audio route unconfirmed"
        else -> "Paused for privacy"
    }
    ListenPlaybackStatus.PausedForFocus -> "Paused for audio focus"
    ListenPlaybackStatus.Gap -> "Waiting for the next passage to load"
    ListenPlaybackStatus.Exhausted -> "No approved local voice can play"
    ListenPlaybackStatus.Completed -> "Finished"
    ListenPlaybackStatus.Failed -> "Narration failed"
}

/** States the reader must notice at once, collapsed or expanded. */
internal fun listenBottomIsBlocking(
    status: ListenPlaybackStatus,
    pauseReason: ListenPauseReason?,
): Boolean =
    status == ListenPlaybackStatus.Gap ||
        status == ListenPlaybackStatus.Exhausted ||
        status == ListenPlaybackStatus.Failed ||
        pauseReason == ListenPauseReason.ConsentRevoked ||
        pauseReason == ListenPauseReason.HeadphonesLost ||
        pauseReason == ListenPauseReason.RouteUncertain ||
        pauseReason == ListenPauseReason.EngineExhausted

/**
 * Compact lower transport (NX-08), placed above the progress footer and the
 * bottom inset. Collapsed it shows the truthful local status, Play/Pause,
 * a named Stop and More; expanded it reveals speed, voice entry, timer,
 * sentence navigation, retry, page loading for a gap and Return to
 * narration. Controls wrap in a FlowRow instead of clipping at large font
 * scale. There is no autoplay and no online or external engine option here:
 * every action is a caller lambda, and no playback controller is touched.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListenBottomPlayer(
    status: ListenPlaybackStatus,
    pauseReason: ListenPauseReason?,
    palette: Palette,
    readerPalette: ReaderPalette,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    routeLabel: String? = null,
    notice: String? = null,
    playPauseEnabled: Boolean = true,
    showRetry: Boolean = false,
    canLoadNextPage: Boolean = false,
    canPreviousSentence: Boolean = false,
    canNextSentence: Boolean = false,
    canPreviousParagraph: Boolean = false,
    canNextParagraph: Boolean = false,
    onPreviousParagraph: () -> Unit = {},
    onNextParagraph: () -> Unit = {},
    showReturnToNarration: Boolean = false,
    speedLabel: String? = null,
    onSpeedClick: (() -> Unit)? = null,
    timerLabel: String? = null,
    onTimerClick: (() -> Unit)? = null,
    onOpenVoiceSettings: () -> Unit = {},
    onPreviousSentence: () -> Unit = {},
    onNextSentence: () -> Unit = {},
    onRetry: () -> Unit = {},
    onLoadNextPage: () -> Unit = {},
    onReturnToNarration: () -> Unit = {},
) {
    var expandedState by rememberSaveable { mutableStateOf(false) }
    val active = status == ListenPlaybackStatus.Preparing || status == ListenPlaybackStatus.Playing
    val blocking = listenBottomIsBlocking(status, pauseReason)
    // Callers pass user-safe copy already filtered through listenDisplayMessage.
    val displayNotice = notice?.takeIf { it.isNotBlank() }
    val statusText = listenBottomStatusText(status, pauseReason)
    // Controls paint on the reader surface; derive every role from that palette.
    val playerPalette = palette.copy(
        bg = readerPalette.background,
        ink = readerPalette.text,
        mut = readerPalette.muted,
        act = readerPalette.accent,
        on = readerPalette.background,
        soft = readerPalette.background,
        rule = readerPalette.rule,
        acc = readerPalette.accent,
        panel = readerPalette.background,
    )
    val readerIsDark = luminance(readerPalette.background) < 0.5
    val playerColorScheme = MaterialTheme.colorScheme.copy(
        primary = playerPalette.act,
        onPrimary = playerPalette.on,
        primaryContainer = playerPalette.bg,
        onPrimaryContainer = playerPalette.ink,
        secondary = playerPalette.act,
        onSecondary = playerPalette.on,
        secondaryContainer = playerPalette.bg,
        onSecondaryContainer = playerPalette.ink,
        tertiary = playerPalette.acc,
        onTertiary = playerPalette.on,
        background = playerPalette.bg,
        onBackground = playerPalette.ink,
        surface = playerPalette.bg,
        onSurface = playerPalette.ink,
        surfaceVariant = playerPalette.bg,
        onSurfaceVariant = playerPalette.mut,
        outline = playerPalette.rule,
        outlineVariant = playerPalette.rule,
        error = playerPalette.acc,
        onError = playerPalette.on,
    )

    CompositionLocalProvider(LocalIsDarkTheme provides readerIsDark) {
        MaterialTheme(colorScheme = playerColorScheme) {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .background(playerPalette.bg, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Listening · $statusText",
                    color = playerPalette.ink,
                    style = AppType.control,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                routeLabel?.takeIf { it.isNotBlank() }?.let { label ->
                    Text(label, color = playerPalette.mut, style = AppType.supporting, maxLines = 2)
                }
                displayNotice?.let { message ->
                    Text(
                        message,
                        color = if (blocking) playerPalette.acc else playerPalette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (showReturnToNarration) {
                    AppButton(
                        label = "Return to narration",
                        onClick = onReturnToNarration,
                        palette = playerPalette,
                        modifier = Modifier.fillMaxWidth(),
                        style = AppButtonStyle.Secondary,
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppButton(
                        label = if (active) "Pause" else "Play",
                        onClick = onPlayPause,
                        enabled = playPauseEnabled,
                        palette = playerPalette,
                        style = AppButtonStyle.Primary,
                        modifier = Modifier.semantics {
                            contentDescription = if (active) "Pause narration" else "Play narration"
                        },
                    )
                    AppButton(
                        label = "Stop",
                        onClick = onStop,
                        palette = playerPalette,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.semantics { contentDescription = "Stop narration" },
                    )
                    TextButton(
                        onClick = { expandedState = !expandedState },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = if (expandedState) {
                                    "Less listening controls"
                                } else {
                                    "More listening controls"
                                }
                            },
                    ) {
                        Text(
                            if (expandedState) "Less" else "More",
                            color = playerPalette.act,
                            style = AppType.control,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (expandedState) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (speedLabel != null && onSpeedClick != null) {
                            FlowChip(
                                label = speedLabel,
                                selected = false,
                                palette = playerPalette,
                                onClick = onSpeedClick,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "$speedLabel. Change speed",
                            )
                        }
                        FlowChip(
                            label = "Voice",
                            selected = false,
                            palette = playerPalette,
                            onClick = onOpenVoiceSettings,
                            modifier = Modifier.heightIn(min = 48.dp),
                            role = Role.Button,
                            a11yLabel = "Open listening voice settings",
                        )
                        if (timerLabel != null && onTimerClick != null) {
                            FlowChip(
                                label = timerLabel,
                                selected = false,
                                palette = playerPalette,
                                onClick = onTimerClick,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Timer $timerLabel. Change timer",
                            )
                        }
                        if (canPreviousSentence) {
                            FlowChip(
                                label = "Previous sentence",
                                selected = false,
                                palette = playerPalette,
                                onClick = onPreviousSentence,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Previous sentence",
                            )
                        }
                        if (canNextSentence) {
                            FlowChip(
                                label = "Next sentence",
                                selected = false,
                                palette = playerPalette,
                                onClick = onNextSentence,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Next sentence",
                            )
                        }
                        if (canPreviousParagraph) {
                            FlowChip(
                                label = "Previous paragraph",
                                selected = false,
                                palette = playerPalette,
                                onClick = onPreviousParagraph,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Previous paragraph",
                            )
                        }
                        if (canNextParagraph) {
                            FlowChip(
                                label = "Next paragraph",
                                selected = false,
                                palette = playerPalette,
                                onClick = onNextParagraph,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Next paragraph",
                            )
                        }
                        if (showRetry) {
                            FlowChip(
                                label = "Retry",
                                selected = false,
                                palette = playerPalette,
                                onClick = onRetry,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Retry narration",
                            )
                        }
                        if (canLoadNextPage) {
                            FlowChip(
                                label = "Load next page",
                                selected = false,
                                palette = playerPalette,
                                onClick = onLoadNextPage,
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Load next page for narration",
                            )
                        }
                    }
                }
            }
        }
    }
}
