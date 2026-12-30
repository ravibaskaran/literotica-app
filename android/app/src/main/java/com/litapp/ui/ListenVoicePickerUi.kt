package com.litapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.litapp.listen.GOOGLE_TTS_PACKAGE
import com.litapp.listen.addPreference
import com.litapp.listen.ensurePreferenceEntries
import com.litapp.listen.removePreference
import com.litapp.listen.reorderPreference
import com.litapp.listen.resolveRouteCandidates
import com.litapp.listen.routeKey
import com.litapp.listen.setPreferenceEnabled

@Composable
internal fun ListenVoicePickerScreen(
    state: AppState,
    palette: Palette,
    onClose: (String?) -> Unit,
) {
    val locale = state.listenLanguageTag()
    val engines = state.listenEngines
    val consent = state.listenConsent
    val preferences = state.listenPreferences
    val density = LocalDensityTokens.current
    // Empty string is the explicit no-draft sentinel, so Use voice stays disabled until a selection.
    var draftKey by rememberSaveable(locale) { mutableStateOf("") }
    var pickerFeedback by remember { mutableStateOf<String?>(null) }
    var consentDismissed by rememberSaveable { mutableStateOf(false) }
    var managingExpanded by rememberSaveable { mutableStateOf(false) }
    var sampleOnlyExpanded by rememberSaveable { mutableStateOf(false) }
    var enginesExpanded by rememberSaveable { mutableStateOf(false) }
    val closePicker: () -> Unit = {
        state.closeListenVoicePicker()
        onClose(null)
    }
    val clearPickerSelection: () -> Unit = {
        draftKey = ""
        pickerFeedback = null
    }

    BackHandler { closePicker() }
    LaunchedEffect(Unit) { state.refreshListenEnvironment() }
    DisposableEffect(Unit) {
        onDispose { state.cancelListenPreview() }
    }

    val draftRouteKey = draftKey.takeIf { it.isNotBlank() }
    val liveRouteKey = listenLiveRouteKey(
        workId = state.listenState.workId,
        status = state.listenState.status,
        routeKey = state.listenState.routeKey,
    )
    val picker = listenVoicePickerState(
        localeTag = locale,
        engines = engines,
        consent = consent,
        preferences = preferences,
        draftRouteKey = draftRouteKey,
        liveRouteKey = liveRouteKey,
    )
    val pickerSignature = picker.currentKey.orEmpty() + "::" +
        picker.options.joinToString("|") { it.routeKey }
    var previousPickerSignature by rememberSaveable(locale) { mutableStateOf(pickerSignature) }
    LaunchedEffect(pickerSignature) {
        if (pickerSignature != previousPickerSignature) {
            previousPickerSignature = pickerSignature
            draftKey = ""
        }
    }
    val consentMessage = listenVisiblePreviewMessage(state.listenPreviewMessage, state.listenConsentSaveError)
    val consentBlocker = listenConsentSaveBlocker(consentMessage)
    val voiceBlocker = listenVoiceBlocker(
        localeTag = locale,
        engines = engines,
        consent = consent,
        preferences = preferences,
        discovering = state.listenDiscovering,
        discoveryRequested = true,
        consentDismissed = consentDismissed,
    )?.let { blocker ->
        if (blocker.primaryAction == ListenBlockerAction.OpenVoicePicker) {
            blocker.copy(primaryLabel = "Manage saved voices")
        } else {
            blocker
        }
    }
    val primaryBlocker = consentBlocker ?: voiceBlocker
    val previewNotice = listenDisplayMessage(consentMessage)
    val pickerMessages = listOfNotNull(
        pickerFeedback,
        previewNotice?.takeIf { it != primaryBlocker?.detail },
        if (picker.staleDraft) LISTEN_VOICE_STALE_DETAIL else null,
    ).distinct()
    val entries = ensurePreferenceEntries(preferences, locale, engines, consent)
    val candidates = resolveRouteCandidates(locale, engines, consent, preferences)
    val candidateByKey = candidates.associateBy { routeKey(it.route) }
    val peers = listenVoicePeers(locale, engines, preferences)
    val addableRoutes = listenAddableNarrativeRoutes(locale, engines, consent, preferences)
    val sampleOnlyRoutes = listenSampleOnlyRoutes(locale, engines)
    val handleBlockerAction: (ListenBlockerAction) -> Unit = { action ->
        when (action) {
            ListenBlockerAction.None -> Unit
            ListenBlockerAction.RefreshEngines -> {
                clearPickerSelection()
                state.refreshListenEnvironment()
                state.discoverListenEngines(force = true)
            }
            ListenBlockerAction.OpenVoicePicker -> managingExpanded = true
            ListenBlockerAction.AllowLocalGoogle -> {
                clearPickerSelection()
                consentDismissed = false
                state.dismissListenConsentPrompt()
                state.approveListenEngine(GOOGLE_TTS_PACKAGE)
                state.refreshListenEnvironment()
            }
            ListenBlockerAction.DismissConsent -> {
                clearPickerSelection()
                consentDismissed = true
                state.dismissListenConsentPrompt()
            }
            ListenBlockerAction.RetryConsentSave -> {
                clearPickerSelection()
                state.retryPendingListenConsentSave()
            }
            ListenBlockerAction.RefreshEnvironment -> {
                clearPickerSelection()
                state.refreshListenEnvironment()
            }
            ListenBlockerAction.RetryPlayback -> {
                clearPickerSelection()
                state.retryListening()
                state.refreshListenEnvironment()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = density.gutter, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Choose a voice",
                color = palette.ink,
                style = AppType.screenTitle,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            TextButton(
                onClick = closePicker,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    "Cancel",
                    color = palette.act,
                    style = AppType.control,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = density.gutter, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(density.sectionGap),
        ) {
            Text(
                "Downloaded Google voices for ${listenLocaleDisplayName(locale)}. Samples use a short, neutral phrase.",
                color = palette.mut,
                style = AppType.supporting,
            )
            Text(
                "Current voice: ${picker.currentLabel ?: "No local Google voice is ready"}",
                color = palette.ink,
                style = AppType.control,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            picker.draftRouteKey?.takeIf { it != picker.currentKey }?.let {
                Text(
                    "Draft selection: ${picker.draftLabel}",
                    color = palette.mut,
                    style = AppType.supporting,
                )
            }
            if (pickerMessages.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    pickerMessages.forEach { message ->
                        Text(
                            message,
                            color = palette.act,
                            style = AppType.supporting,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            if (primaryBlocker != null) {
                ListenBlockerCard(
                    blocker = primaryBlocker,
                    palette = palette,
                    onAction = handleBlockerAction,
                )
            }
            if (picker.options.isEmpty()) {
                Text(
                    picker.emptyMessage ?: listenVoicePickerEmptyMessage(locale),
                    color = palette.mut,
                    style = AppType.supporting,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(density.gridGap),
                ) {
                    picker.options.forEach { option ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.soft, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ChoiceFlowRow {
                                TagChip(
                                    label = option.label,
                                    variant = TagChipVariant.Selectable,
                                    palette = palette,
                                    selected = option.isDraft,
                                    onClick = {
                                        draftKey = option.routeKey
                                        pickerFeedback = null
                                    },
                                    role = Role.RadioButton,
                                    a11yLabel = option.label,
                                )
                                FlowChip(
                                    label = "Sample",
                                    selected = false,
                                    palette = palette,
                                    onClick = {
                                        pickerFeedback = null
                                        state.previewListenVoice(option.route)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    role = Role.Button,
                                    a11yLabel = "Sample ${option.label}",
                                )
                            }
                            if (option.isCurrent) {
                                Text(
                                    "Current voice",
                                    color = palette.act,
                                    style = AppType.supporting,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(option.detail, color = palette.mut, style = AppType.supporting)
                        }
                    }
                }
            }
            Text(
                "Changing voice pauses narration. Tap Play in Reader to continue.",
                color = palette.mut,
                style = AppType.supporting,
            )

            ListenDisclosureRow(
                title = "Manage saved voices",
                summary = if (entries.isEmpty()) {
                    "No saved voices for this language"
                } else {
                    "${entries.size} saved · order, enable, remove, reset"
                },
                expanded = managingExpanded,
                palette = palette,
                onToggle = { managingExpanded = !managingExpanded },
            ) {
                Text(
                    "Saved order for ${listenLocaleDisplayName(locale)}. Changing voice settings pauses active narration; restart from Reader to apply.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                if (entries.isEmpty()) {
                    Text(
                        "No saved voices for this language.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                }
                entries.forEachIndexed { index, entry ->
                    val key = routeKey(entry.route)
                    val candidate = candidateByKey[key]
                    val eligibility = listenRouteEligibility(entry.route, candidate, consent)
                    val controls = listenVoiceOrderControls(entries, index, eligibility)
                    val headline = listenVoiceLabel(entry.route, peers)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.soft, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            headline,
                            color = palette.ink,
                            style = AppType.control,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${if (entry.route.networkRequired) "Online" else "Local"} · " +
                                "${entry.route.engineLabel} · ${entry.route.voiceName} · ${entry.route.localeTag}",
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                        Text(
                            eligibility.statusLabel,
                            color = if (eligibility.canNarrate) palette.act else palette.mut,
                            style = AppType.supporting,
                            fontWeight = FontWeight.SemiBold,
                        )
                        eligibility.detail?.let { detail ->
                            Text(detail, color = palette.mut, style = AppType.supporting)
                        }
                        ChoiceFlowRow {
                            if (controls.canMoveUp) {
                                FlowChip(
                                    label = "Up",
                                    selected = false,
                                    palette = palette,
                                    onClick = {
                                        clearPickerSelection()
                                        state.updateListenRouteEntries(
                                            locale,
                                            reorderPreference(entries, index, index - 1),
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    role = Role.Button,
                                    a11yLabel = "Move $headline up",
                                )
                            }
                            if (controls.canMoveDown) {
                                FlowChip(
                                    label = "Down",
                                    selected = false,
                                    palette = palette,
                                    onClick = {
                                        clearPickerSelection()
                                        state.updateListenRouteEntries(
                                            locale,
                                            reorderPreference(entries, index, index + 1),
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    role = Role.Button,
                                    a11yLabel = "Move $headline down",
                                )
                            }
                            if (controls.canMakePreferred) {
                                FlowChip(
                                    label = "Preferred",
                                    selected = false,
                                    palette = palette,
                                    onClick = {
                                        clearPickerSelection()
                                        state.updateListenRouteEntries(
                                            locale,
                                            reorderPreference(entries, index, 0),
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    role = Role.Button,
                                    a11yLabel = "Make $headline preferred",
                                )
                            }
                            if (controls.isPreferred) {
                                TagChip(
                                    label = "Preferred",
                                    variant = TagChipVariant.Static,
                                    palette = palette,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clearAndSetSemantics {
                                            contentDescription = "$headline preferred"
                                        },
                                )
                            }
                            if (eligibility.canToggleEnabled) {
                                FlowChip(
                                    label = if (entry.enabled) "Disable" else "Enable",
                                    selected = false,
                                    palette = palette,
                                    onClick = {
                                        clearPickerSelection()
                                        state.updateListenRouteEntries(
                                            locale,
                                            setPreferenceEnabled(entries, key, !entry.enabled),
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    role = Role.Button,
                                    a11yLabel = if (entry.enabled) {
                                        "Disable $headline"
                                    } else {
                                        "Enable $headline"
                                    },
                                )
                            }
                            FlowChip(
                                label = "Preview",
                                selected = false,
                                palette = palette,
                                onClick = { state.previewListenVoice(entry.route) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Preview neutral phrase with $headline",
                            )
                            FlowChip(
                                label = "Remove",
                                selected = false,
                                palette = palette,
                                onClick = {
                                    clearPickerSelection()
                                    state.updateListenRouteEntries(
                                        locale,
                                        removePreference(entries, key),
                                    )
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Remove $headline",
                            )
                        }
                    }
                }
                if (addableRoutes.isNotEmpty()) {
                    Text(
                        "Add downloaded voices",
                        color = palette.ink,
                        style = AppType.control,
                    )
                    ChoiceFlowRow {
                        addableRoutes.forEach { route ->
                            val label = listenVoiceLabel(route, peers)
                            FlowChip(
                                label = "Add $label",
                                selected = false,
                                palette = palette,
                                onClick = {
                                    clearPickerSelection()
                                    state.updateListenRouteEntries(locale, addPreference(entries, route))
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Add $label to saved voices",
                            )
                        }
                    }
                }
                ChoiceFlowRow {
                    FlowChip(
                        label = "Reset voice order",
                        selected = false,
                        palette = palette,
                        onClick = {
                            clearPickerSelection()
                            state.resetListenRoutePreferences(locale)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                    )
                }
                ListenDisclosureRow(
                    title = "Installed engines",
                    summary = "Approve engines and inspect discovered voices",
                    expanded = enginesExpanded,
                    palette = palette,
                    onToggle = { enginesExpanded = !enginesExpanded },
                ) {
                    if (engines.isEmpty()) {
                        Text(
                            if (state.listenDiscovering) {
                                "Checking installed speech engines."
                            } else {
                                "No installed speech engines were found."
                            },
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                    }
                    engines.forEach { engine ->
                        val approved = engine.enginePackage in consent.approvedEngines
                        val hasNetwork = engine.voices.any { it.networkRequired }
                        val engineDetail = listenEngineDetail(engine, locale, consent)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.soft, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                engine.engineLabel,
                                color = palette.ink,
                                style = AppType.control,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${engineStateLabel(engine)} · ${engine.voices.size} voices · " +
                                    if (engine.isSystemDefault) "System default" else "Not system default",
                                color = palette.mut,
                                style = AppType.supporting,
                            )
                            engineDetail?.let { detail ->
                                Text(detail, color = palette.mut, style = AppType.supporting)
                            }
                            ChoiceFlowRow {
                                FlowChip(
                                    label = if (approved) "Withdraw engine approval" else "Approve engine",
                                    selected = false,
                                    palette = palette,
                                    onClick = {
                                        clearPickerSelection()
                                        if (approved) {
                                            state.revokeListenEngine(engine.enginePackage)
                                        } else {
                                            state.approveListenEngine(engine.enginePackage)
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    role = Role.Button,
                                    a11yLabel = if (approved) {
                                        "Withdraw approval for ${engine.engineLabel}"
                                    } else {
                                        "Approve ${engine.engineLabel}"
                                    },
                                )
                                if (approved && hasNetwork) {
                                    val online = engine.enginePackage in consent.networkApprovedEngines &&
                                        !consent.localOnly
                                    FlowChip(
                                        label = if (online) {
                                            "Online samples approved"
                                        } else {
                                            "Allow online samples"
                                        },
                                        selected = online,
                                        palette = palette,
                                        onClick = {
                                            clearPickerSelection()
                                            state.setListenEngineOnline(engine.enginePackage, !online)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        role = Role.Checkbox,
                                        a11yLabel = "Allow ${engine.engineLabel} online samples",
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ListenDisclosureRow(
                title = "Sample-only voices",
                summary = "Cannot read stories · Neutral samples only",
                expanded = sampleOnlyExpanded,
                palette = palette,
                onToggle = { sampleOnlyExpanded = !sampleOnlyExpanded },
            ) {
                Text(
                    "These voices cannot read stories. Online samples send a neutral phrase off this device and require separate permission.",
                    color = palette.mut,
                    style = AppType.supporting,
                )
                if (sampleOnlyRoutes.isEmpty()) {
                    Text(
                        "No sample-only voices are installed for this language.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                }
                sampleOnlyRoutes.forEach { route ->
                    val label = listenVoiceLabel(route, peers)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.soft, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            label,
                            color = palette.ink,
                            style = AppType.control,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${listenProviderLocalityLabel(route)} · Sample only",
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                        ChoiceFlowRow {
                            FlowChip(
                                label = "Sample",
                                selected = false,
                                palette = palette,
                                onClick = { state.previewListenVoice(route) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                role = Role.Button,
                                a11yLabel = "Sample $label neutral phrase",
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = density.gutter, vertical = 8.dp),
        ) {
            AppButton(
                label = "Use voice",
                onClick = {
                    val route = picker.draftRoute
                    if (route != null) {
                        val outcome = state.applyListenVoice(locale, route)
                        val feedback = listenVoiceApplyFeedback(outcome, state.listenPreviewMessage)
                        if (feedback.closePicker) {
                            state.closeListenVoicePicker()
                            onClose(feedback.message)
                        } else {
                            if (feedback.revalidate) {
                                draftKey = ""
                                state.refreshListenEnvironment()
                                state.discoverListenEngines(force = true)
                            }
                            pickerFeedback = feedback.message
                        }
                    }
                },
                enabled = picker.canUseVoice,
                palette = palette,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
