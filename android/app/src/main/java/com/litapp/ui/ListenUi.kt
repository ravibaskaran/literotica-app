package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.listen.GOOGLE_ENGINE_LABEL
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.ListenConsentChoice
import com.litapp.listen.ListenPlaybackState
import com.litapp.listen.ListenPlaybackStatus
import com.litapp.listen.ListenPreferenceEntry
import com.litapp.listen.ListenRouteCandidate
import com.litapp.listen.ListenTimerOption
import com.litapp.listen.SpeechAvailabilityIssue
import com.litapp.listen.SpeechEngineInstall
import com.litapp.listen.SpeechRoute
import com.litapp.listen.addPreference
import com.litapp.listen.ensurePreferenceEntries
import com.litapp.listen.formatTimerRemaining
import com.litapp.listen.issueLabel
import com.litapp.listen.normalizeLocaleTag
import com.litapp.listen.removePreference
import com.litapp.listen.reorderPreference
import com.litapp.listen.resolveRouteCandidates
import com.litapp.listen.routeAuthorizationIssue
import com.litapp.listen.routeKey
import com.litapp.listen.setPreferenceEnabled
import com.litapp.listen.speechLanguageMatches
import com.litapp.listen.timerLabel
import com.litapp.listen.toRoute
import kotlin.math.abs

private val SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val PITCH_PRESETS = listOf(0.85f, 1.0f, 1.15f)
private val TIMER_CYCLE = listOf(
    ListenTimerOption.Off,
    ListenTimerOption.Minutes5,
    ListenTimerOption.Minutes10,
    ListenTimerOption.Minutes15,
    ListenTimerOption.Minutes30,
    ListenTimerOption.Minutes45,
    ListenTimerOption.Minutes60,
    ListenTimerOption.EndOfParagraph,
    ListenTimerOption.EndOfPage,
    ListenTimerOption.EndOfChapter,
)

@Composable
internal fun ListenConsentDialog(
    palette: Palette,
    onGoogleOnline: () -> Unit,
    onLocalOnly: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Listen to this story?", color = palette.ink, style = AppType.storyTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "$GOOGLE_ENGINE_LABEL can read this story aloud using Android speech synthesis. " +
                        "This is the installed Android speech service, not Google Cloud Text-to-Speech.",
                    color = palette.ink,
                    style = AppType.body,
                )
                Text(
                    "An online voice sends story text off this device for synthesis. " +
                        "Local voices only keeps online voices off, but requires an installed local voice. " +
                        "No story text is sent until you choose an option.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                Text(
                    "Choosing an option saves your consent only; narration does not start until you tap Listen again. " +
                        "You can approve other installed speech engines, change voice order or revoke consent in Listening settings.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AppButton(
                    label = "Use Google online",
                    onClick = onGoogleOnline,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppButton(
                    label = "Local voices only",
                    onClick = onLocalOnly,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                    style = AppButtonStyle.Secondary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.mut, fontSize = 15.sp)
            }
        },
    )
}

@Composable
internal fun ListenCompactBar(
    state: AppState,
    palette: Palette,
    readerPalette: ReaderPalette,
    modifier: Modifier = Modifier,
    onRequestNotificationPermission: () -> Unit = {},
) {
    val listen = state.listenState
    if (listen.status == ListenPlaybackStatus.Idle &&
        listen.message == null &&
        listen.lastFallbackReason == null &&
        state.listenPreviewMessage == null
    ) return
    val readerWorkId = state.reader?.work?.id ?: return
    if (listen.workId != null && listen.workId != readerWorkId) return
    val routeLabel = listenRouteLabel(listen.routeKey, state.listenEngines)
    val statusText = listenStatusText(listen)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(readerPalette.background, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics(mergeDescendants = false) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "Listening · $statusText",
            color = readerPalette.text,
            style = AppType.control,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            routeLabel,
            color = readerPalette.muted,
            style = AppType.supporting,
            maxLines = 2,
        )
        listen.message?.let { message ->
            Text(
                message,
                color = readerPalette.muted,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        listen.lastFallbackReason?.takeIf { it.isNotBlank() && it != listen.message }?.let { reason ->
            Text(reason, color = readerPalette.muted, style = AppType.supporting)
        }
        state.listenPreviewMessage?.takeIf { it.isNotBlank() && it != listen.message }?.let { notice ->
            Text(
                notice,
                color = readerPalette.muted,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (state.listenFollowSuspended) {
            AppButton(
                label = "Return to narration",
                onClick = state::resumeListenFollow,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
                style = AppButtonStyle.Secondary,
            )
        }
        val active = listen.isActive
        val navigationEnabled = listen.status != ListenPlaybackStatus.Completed &&
            listen.status != ListenPlaybackStatus.Gap &&
            (listen.segmentIndex != null || listen.confirmedSegmentIndex != null)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            IconButton(
                onClick = { state.previousListenSentence() },
                enabled = navigationEnabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LitIcons.Previous, contentDescription = "Previous sentence", tint = readerPalette.text)
            }
            IconButton(
                onClick = {
                    when {
                        listen.status == ListenPlaybackStatus.Idle -> {
                            onRequestNotificationPermission()
                            state.requestListenAtCurrentPassage()
                        }
                        listen.status == ListenPlaybackStatus.Exhausted ||
                            listen.status == ListenPlaybackStatus.Failed ||
                            listen.status == ListenPlaybackStatus.Gap -> state.retryListening()
                        active -> state.pauseListening()
                        else -> state.resumeListening()
                    }
                },
                enabled = listen.status != ListenPlaybackStatus.Completed,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    if (active) LitIcons.Pause else LitIcons.Play,
                    contentDescription = if (active) "Pause narration" else "Play narration",
                    tint = readerPalette.accent,
                )
            }
            IconButton(
                onClick = state::stopListening,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LitIcons.Stop, contentDescription = "Stop narration", tint = readerPalette.text)
            }
            IconButton(
                onClick = { state.nextListenSentence() },
                enabled = navigationEnabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(LitIcons.Next, contentDescription = "Next sentence", tint = readerPalette.text)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = "Speed ${formatRate(state.listenPreferences.rate)}",
                selected = false,
                palette = palette,
                onClick = {
                    val current = state.listenPreferences.rate
                    val next = SPEED_PRESETS.firstOrNull { it > current + 0.01f } ?: SPEED_PRESETS.first()
                    state.setListenRate(next)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
                a11yLabel = "Change speed, current ${formatRate(state.listenPreferences.rate)} times",
            )
            FlowChip(
                label = "Voice",
                selected = false,
                palette = palette,
                onClick = { state.tab = Route.ListeningSettings },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
                a11yLabel = "Open listening voice settings",
            )
            FlowChip(
                label = timerLabel(state.listenTimer.option) + (state.listenTimerRemainingMs?.let { " ${formatTimerRemaining(it)}" } ?: ""),
                selected = state.listenTimer.option != ListenTimerOption.Off,
                palette = palette,
                onClick = {
                    val current = state.listenTimer.option
                    val index = TIMER_CYCLE.indexOf(current).coerceAtLeast(0)
                    state.setListenTimer(TIMER_CYCLE[(index + 1) % TIMER_CYCLE.size])
                },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
                a11yLabel = "Timer ${timerLabel(state.listenTimer.option)}. Change timer",
            )
            if (listen.status == ListenPlaybackStatus.Exhausted ||
                listen.status == ListenPlaybackStatus.Failed ||
                listen.status == ListenPlaybackStatus.Gap
            ) {
                FlowChip(
                    label = "Retry",
                    selected = false,
                    palette = palette,
                    onClick = { state.retryListening() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    role = Role.Button,
                    a11yLabel = "Retry narration",
                )
            }
            if (listen.status == ListenPlaybackStatus.Gap) {
                val reader = state.reader
                val partial = reader?.manifest?.let {
                    com.litapp.core.isPartialPageRevision(it.partial, it.pagesDone, it.pagesTotal)
                } == true
                if (partial) {
                    FlowChip(
                        label = "Load next page",
                        selected = false,
                        palette = palette,
                        onClick = { state.loadNextPartialPageForListening() },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Load next page for narration",
                    )
                }
            }
        }
        if (navigationEnabled) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowChip(
                    label = "Previous paragraph",
                    selected = false,
                    palette = palette,
                    onClick = { state.previousListenParagraph() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    role = Role.Button,
                )
                FlowChip(
                    label = "Next paragraph",
                    selected = false,
                    palette = palette,
                    onClick = { state.nextListenParagraph() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    role = Role.Button,
                )
            }
        }
    }
}

@Composable
internal fun ListenSettingsScreen(state: AppState, palette: Palette) {
    val locale = state.listenLanguageTag()
    val consent = state.listenConsent
    val engines = state.listenEngines
    val preferences = state.listenPreferences
    val entries = ensurePreferenceEntries(preferences, locale, engines, consent)
    val candidates = resolveRouteCandidates(locale, engines, consent, preferences)
    val candidateByKey = candidates.associateBy { routeKey(it.route) }
    val discoveredRoutes = engines
        .filter { it.state == com.litapp.listen.SpeechEngineState.Ready }
        .flatMap { engine -> engine.voices.map { it.toRoute() } }
        .filter { speechLanguageMatches(it.localeTag, locale) }
        .distinctBy(::routeKey)
    val missingRoutes = discoveredRoutes.filter { route -> entries.none { routeKey(it.route) == routeKey(route) } }

    LaunchedEffect(Unit) {
        state.discoverListenEngines()
    }
    DisposableEffect(Unit) {
        onDispose { state.cancelListenPreview() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Listening", color = palette.ink, style = AppType.screenTitle)
        Text(
            "Android speech synthesis reads the current story aloud. " +
                "$GOOGLE_ENGINE_LABEL online voice is preferred when approved; local voices and approved external engines are ordered fallbacks. " +
                "Some sources may not allow external or online speech engines; until source permission is confirmed those routes are limited to neutral voice preview. " +
                "Android does not expose which TTS engine is actually bound, so story narration is constrained to the system default speech engine; other engines can be previewed with the neutral phrase only. " +
                "No audio is saved and no cloud speech API key is used.",
            color = palette.mut,
            style = AppType.supporting,
        )

        SectionHeading("Consent and privacy", palette)
        Text(
            "Local voices only: ${if (consent.localOnly) "On" else "Off"}. " +
                "Online voices send story text off this device; only voices with both engine approval and separate online permission are allowed.",
            color = palette.mut,
            style = AppType.supporting,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = if (consent.localOnly) "Local voices only: On" else "Local voices only: Off",
                selected = consent.localOnly,
                palette = palette,
                onClick = { state.setListenLocalOnly(!consent.localOnly) },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Local voices only, ${if (consent.localOnly) "on" else "off"}",
            )
            FlowChip(
                label = "Approve Google engine",
                selected = GOOGLE_TTS_PACKAGE in consent.approvedEngines,
                palette = palette,
                onClick = {
                    if (GOOGLE_TTS_PACKAGE in consent.approvedEngines) state.revokeListenEngine(GOOGLE_TTS_PACKAGE)
                    else state.approveListenEngine(GOOGLE_TTS_PACKAGE)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Approve Google speech engine, ${if (GOOGLE_TTS_PACKAGE in consent.approvedEngines) "on" else "off"}",
            )
            FlowChip(
                label = "Allow Google online voice",
                selected = GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly,
                palette = palette,
                onClick = {
                    val allow = !(GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly)
                    state.setListenEngineOnline(GOOGLE_TTS_PACKAGE, allow)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Allow Google online voice, ${if (GOOGLE_TTS_PACKAGE in consent.networkApprovedEngines && !consent.localOnly) "on" else "off"}",
            )
        }

        SectionHeading("Installed engines", palette)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = if (state.listenDiscovering) "Refreshing engines" else "Refresh engines",
                selected = false,
                palette = palette,
                onClick = { state.discoverListenEngines(force = true) },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
            )
        }
        if (engines.isEmpty()) {
            Text(
                if (state.listenDiscovering) "Checking installed speech engines." else "No installed speech engines were found.",
                color = palette.mut,
                style = AppType.supporting,
            )
        }
        engines.forEach { engine ->
            val approved = engine.enginePackage in consent.approvedEngines
            val hasNetwork = engine.voices.any { it.networkRequired }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(engine.engineLabel, color = palette.ink, style = AppType.control, fontWeight = FontWeight.SemiBold)
                Text(
                    "${engine.enginePackage} · ${engineStateLabel(engine)} · ${engine.voices.size} voices",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FlowChip(
                        label = if (approved) "Approved" else "Approve engine",
                        selected = approved,
                        palette = palette,
                        onClick = {
                            if (approved) state.revokeListenEngine(engine.enginePackage)
                            else state.approveListenEngine(engine.enginePackage)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        a11yLabel = "Approve ${engine.engineLabel}, ${if (approved) "on" else "off"}",
                    )
                    if (approved && hasNetwork) {
                        val online = engine.enginePackage in consent.networkApprovedEngines && !consent.localOnly
                        FlowChip(
                            label = if (online) "Online approved" else "Allow online",
                            selected = online,
                            palette = palette,
                            onClick = {
                                state.setListenEngineOnline(engine.enginePackage, !online)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            a11yLabel = "Allow ${engine.engineLabel} online voices, ${if (online) "on" else "off"}",
                        )
                    }
                }
            }
        }

        SectionHeading("Voice order for ${normalizeLocaleTag(locale)}", palette)
        Text(
            "Ordered fallback list. A voice is usable only when its engine is approved, its mode is allowed and its language matches. " +
                "Changing voice settings pauses active narration; restart from Reader to apply.",
            color = palette.mut,
            style = AppType.supporting,
        )
        if (entries.isEmpty()) {
            Text("No voices are available for this language.", color = palette.mut, style = AppType.supporting)
        }
        entries.forEachIndexed { index, entry ->
            val key = routeKey(entry.route)
            val candidate = candidateByKey[key]
            val issue = listenEntryIssue(entry.route, candidate, consent)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.soft, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "${index + 1}. ${entry.route.engineLabel} · ${entry.route.voiceName} · ${entry.route.localeTag} · ${if (entry.route.networkRequired) "Online" else "Local"}",
                    color = palette.ink,
                    style = AppType.control,
                    fontWeight = FontWeight.SemiBold,
                )
                issue?.let { label ->
                    Text(label, color = palette.mut, style = AppType.supporting)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FlowChip(
                        label = "Up",
                        selected = false,
                        palette = palette,
                        onClick = { state.updateListenRouteEntries(locale, reorderPreference(entries, index, index - 1)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Move ${entry.route.voiceName} up",
                    )
                    FlowChip(
                        label = "Down",
                        selected = false,
                        palette = palette,
                        onClick = { state.updateListenRouteEntries(locale, reorderPreference(entries, index, index + 1)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Move ${entry.route.voiceName} down",
                    )
                    FlowChip(
                        label = "Preferred",
                        selected = false,
                        palette = palette,
                        onClick = { state.updateListenRouteEntries(locale, reorderPreference(entries, index, 0)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Make ${entry.route.voiceName} preferred",
                    )
                    FlowChip(
                        label = if (entry.enabled) "Disable" else "Enable",
                        selected = false,
                        palette = palette,
                        onClick = {
                            state.updateListenRouteEntries(locale, setPreferenceEnabled(entries, key, !entry.enabled))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = if (entry.enabled) "Disable ${entry.route.voiceName}" else "Enable ${entry.route.voiceName}",
                    )
                    FlowChip(
                        label = "Preview",
                        selected = false,
                        palette = palette,
                        onClick = { state.previewListenVoice(entry.route) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Preview ${entry.route.voiceName}",
                    )
                    FlowChip(
                        label = "Remove",
                        selected = false,
                        palette = palette,
                        onClick = { state.updateListenRouteEntries(locale, removePreference(entries, key)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Remove ${entry.route.voiceName}",
                    )
                }
            }
        }
        if (missingRoutes.isNotEmpty()) {
            Text("Add discovered voices", color = palette.mut, style = AppType.supporting)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                missingRoutes.forEach { route ->
                    FlowChip(
                        label = "Add ${route.engineLabel} · ${route.voiceName} (${if (route.networkRequired) "Online" else "Local"})",
                        selected = false,
                        palette = palette,
                        onClick = { state.updateListenRouteEntries(locale, addPreference(entries, route)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = "Reset voice order",
                selected = false,
                palette = palette,
                onClick = { state.resetListenRoutePreferences(locale) },
                modifier = Modifier.heightIn(min = 48.dp),
                role = Role.Button,
            )
        }
        state.listenPreviewMessage?.let { message ->
            Text(
                message,
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        SectionHeading("Playback controls", palette)
        Text(
            "Speed ${formatRate(preferences.rate)}×",
            color = palette.ink,
            style = AppType.control,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SPEED_PRESETS.forEach { preset ->
                FlowChip(
                    label = "${formatRate(preset)}×",
                    selected = abs(preferences.rate - preset) < 0.01f,
                    palette = palette,
                    onClick = { state.setListenRate(preset) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Speed ${formatRate(preset)} times",
                )
            }
        }
        Text("Pitch ${formatPitch(preferences.pitch)}", color = palette.ink, style = AppType.control)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PITCH_PRESETS.forEach { preset ->
                FlowChip(
                    label = formatPitch(preset),
                    selected = abs(preferences.pitch - preset) < 0.01f,
                    palette = palette,
                    onClick = { state.setListenPitch(preset) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Pitch ${formatPitch(preset)}",
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowChip(
                label = "Follow narration",
                selected = preferences.follow,
                palette = palette,
                onClick = { state.setListenFollow(!preferences.follow) },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Follow narration, ${if (preferences.follow) "on" else "off"}",
            )
            FlowChip(
                label = "Headphones only",
                selected = preferences.headphonesOnly,
                palette = palette,
                onClick = { state.setListenHeadphonesOnly(!preferences.headphonesOnly) },
                modifier = Modifier.heightIn(min = 48.dp),
                a11yLabel = "Headphones only, ${if (preferences.headphonesOnly) "on" else "off"}",
            )
        }
        Text(
            "Headphones only checks the active audio route before playback, during route changes and failover. " +
                "It cannot replace device-level headphone safety; Android versions below 13 report routes as uncertain, so playback pauses rather than guessing.",
            color = palette.mut,
            style = AppType.supporting,
        )
        Text("Sleep timer", color = palette.ink, style = AppType.control)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TIMER_CYCLE.forEach { option ->
                FlowChip(
                    label = timerLabel(option),
                    selected = state.listenTimer.option == option,
                    palette = palette,
                    onClick = { state.setListenTimer(option) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    a11yLabel = "Sleep timer ${timerLabel(option)}",
                )
            }
        }
        state.listenTimerRemainingMs?.let { remaining ->
            Text(
                "Timer remaining ${formatTimerRemaining(remaining)}",
                color = palette.mut,
                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
            )
        }
        state.listenState.message?.let { message ->
            Text(
                message,
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(
            "Preview uses a neutral phrase only. Story text is never stored as audio, in backups or in logs.",
            color = palette.mut,
            style = AppType.supporting,
        )
    }
}

private fun listenEntryIssue(
    route: SpeechRoute,
    candidate: ListenRouteCandidate?,
    consent: com.litapp.listen.ListenConsentState,
): String? {
    val authIssue = routeAuthorizationIssue(route, consent)
    val availability = candidate?.availability
    return when {
        authIssue != null -> issueLabel(authIssue)
        availability != null -> issueLabel(availability)
        candidate == null -> "Voice unavailable"
        else -> null
    }
}

private fun engineStateLabel(engine: SpeechEngineInstall): String = when (engine.state) {
    com.litapp.listen.SpeechEngineState.Ready -> "Ready"
    com.litapp.listen.SpeechEngineState.Absent -> "Not installed"
    com.litapp.listen.SpeechEngineState.InitFailure -> "Could not start"
    com.litapp.listen.SpeechEngineState.UnsupportedLanguage -> "Language not supported"
    com.litapp.listen.SpeechEngineState.MissingData -> "Voice data missing"
}

private fun listenRouteLabel(routeKey: String?, engines: List<SpeechEngineInstall>): String {
    if (routeKey.isNullOrBlank()) return "No voice selected"
    val parts = routeKey.split('|')
    val packageName = parts.getOrNull(0).orEmpty()
    val voiceName = parts.getOrNull(1).orEmpty()
    val locale = parts.getOrNull(2).orEmpty()
    val online = parts.getOrNull(3) == "network"
    val engineLabel = engines.firstOrNull { it.enginePackage == packageName }?.engineLabel ?: packageName
    return listOf(engineLabel, voiceName, locale, if (online) "Online voice" else "Local voice")
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

private fun listenStatusText(listen: ListenPlaybackState): String = when (listen.status) {
    ListenPlaybackStatus.Idle -> "Idle"
    ListenPlaybackStatus.Preparing -> "Preparing"
    ListenPlaybackStatus.Playing -> "Playing"
    ListenPlaybackStatus.Paused -> "Paused"
    ListenPlaybackStatus.PausedForPrivacy -> "Paused for privacy"
    ListenPlaybackStatus.PausedForFocus -> "Paused for audio focus"
    ListenPlaybackStatus.Gap -> "Paused at an unloaded passage"
    ListenPlaybackStatus.Exhausted -> "Paused. Choose a voice"
    ListenPlaybackStatus.Completed -> "Complete"
    ListenPlaybackStatus.Failed -> "Stopped"
}

private fun formatRate(rate: Float): String {
    val rounded = kotlin.math.round(rate * 100f) / 100f
    return if (abs(rounded - rounded.toInt().toFloat()) < 0.005f) "${rounded.toInt()}.0" else rounded.toString()
}

private fun formatPitch(pitch: Float): String = String.format(java.util.Locale.US, "%.2f", pitch)
