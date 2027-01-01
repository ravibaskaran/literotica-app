package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.AvailableTimeOption
import com.litapp.core.AvailableTimeState
import com.litapp.core.availableTimeOptions
import com.litapp.core.findAvailableTimeWorks
import com.litapp.core.SearchDraftState
import com.litapp.core.SearchResultsState
import com.litapp.core.activeSearchConstraints
import com.litapp.core.broadenSearch
import com.litapp.core.classifySearchResults
import com.litapp.core.clearedQueryTerms
import com.litapp.core.describeSearchRestrictions
import com.litapp.core.exactPhraseDraft
import com.litapp.core.hasLocalResultFilters
import com.litapp.core.pluralize
import com.litapp.core.searchDraftHasConstraints
import com.litapp.core.searchEmptyMessage
import com.litapp.core.searchHiddenNote
import com.litapp.core.searchResultRangeText
import com.litapp.core.swapQueryToAuthor
import com.litapp.data.ReadingEstimate
import com.litapp.data.ReadingStatus
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.Work
import com.litapp.data.searchRowReadingText
import com.litapp.data.wordCountLabel
import com.litapp.litxdb.LitxdbDisabledReason
import com.litapp.litxdb.LitxdbProviderAvailability
import com.litapp.litxdb.LitXdbTermsStatus
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val activity = androidx.activity.compose.LocalActivity.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var showSavedSearches by remember { mutableStateOf(false) }
    LaunchedEffect(state.ready, state.searchAutoPresetPending) {
        if (state.ready && state.searchAutoPresetPending) state.applyPendingDefaultPreset()
    }
    DisposableEffect(state) {
        onDispose {
            if (activity?.isChangingConfigurations != true &&
                state.tab !in setOf(Route.Details, Route.AdvancedFilters, Route.Reader, Route.CloudflareVerify)
            ) {
                state.cancelSearch()
            }
        }
    }
    val generation = state.searchGeneration
    val listState = key(generation) {
        rememberLazyListState(
            initialFirstVisibleItemIndex = state.searchListFirstVisibleIndex,
            initialFirstVisibleItemScrollOffset = state.searchListFirstVisibleOffset,
        )
    }
    LaunchedEffect(state.searchEntryFocusRequested) {
        if (state.searchEntryFocusRequested) {
            listState.scrollToItem(0)
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboard?.show()
            state.consumeSearchEntryFocus()
        }
    }
    LaunchedEffect(listState, generation) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                if (state.searchGeneration == generation) state.saveSearchListPosition(index, offset)
            }
    }
    val resultCounts = state.searchResultCounts
    val resultsState = classifySearchResults(
        hasSubmitted = state.searchHasSubmitted,
        loading = state.searchPending,
        cancelled = state.searchCancelled,
        failure = state.searchFailure,
        challengeUrl = state.searchChallengeUrl,
        unsupportedConstraint = state.searchUnsupportedConstraint != null,
        counts = resultCounts,
    )
    val emptyMessage = searchEmptyMessage(resultsState, resultCounts)
    val isLitxdb = state.searchEngine == SearchEngine.LitXdb
    val activeLitxdbOptions = state.searchSpec.litxdb
    val showRecovery = resultsState == SearchResultsState.EmptyServerResults && !isLitxdb
    // P1: one LitXDB filter action per state, so "Edit LitXDB filters" never renders twice.
    val litxdbFilterAction = LitxdbFilterActionPolicy.forState(
        resultsState = resultsState,
        hasRows = state.searchPage.works.isNotEmpty(),
    )
    val availableTimeOption = if (isLitxdb) null else state.availableTimeOption
    val availableTimeResult = remember(
        availableTimeOption,
        state.searchPage.works,
        state.readingStates,
        state.searchSpec.filters,
        state.readingInsightsEnabled,
        state.readingInsightsState.sessions.size,
    ) {
        availableTimeOption?.let { option ->
            findAvailableTimeWorks(
                state = AvailableTimeState(
                    option = option,
                    filters = state.searchSpec.filters,
                    backContext = state.searchOriginName,
                ),
                works = state.searchPage.works,
                readingStates = state.readingStates,
                tagsByWorkId = state.liveSubmissions.mapValues { it.value.tags },
                partialIncompleteIds = state.searchPage.works
                    .filter { state.isPartialWork(it.id) }
                    .map { it.id }
                    .toSet(),
                sourceTotal = resultCounts.serverTotal,
                loadedResultsIncomplete = state.searchPage.total > state.searchPage.works.size ||
                    state.searchPage.next != null,
                estimateMinutes = { work -> state.availableTimeEstimateFor(work) },
            )
        }
    }
    val displayWorks = availableTimeResult?.let { result ->
        val matchIds = result.matches.mapTo(HashSet()) { it.workId }
        state.searchPage.works.filter { it.id in matchIds }
    } ?: state.searchPage.works
    // NX-12: stable list identity for this query/filter/sort result set (paging appends keep it).
    val searchInfoKey = StoryDisclosureState.listKey("Search", "results", query = state.searchSpec.toString())
    LaunchedEffect(searchInfoKey, displayWorks.map { it.id }) {
        state.syncStoryInfo(searchInfoKey, displayWorks.map { it.id })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        state = listState,
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(
                    "Story Search",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.semantics { heading() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            state.clearSearchPresetMessage()
                            showSavedSearches = true
                        },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Open saved searches" },
                    ) {
                        Text("Saved", color = palette.act, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    if (!isLitxdb) {
                        DiscoveryFiltersTrigger(
                            palette = palette,
                            onClick = state::openSearchFilters,
                        )
                    }
                }
            }
            // Compact tonal search input with IME submit + trailing icon button
            TonalField(
                value = state.searchDraftQuery,
                onValueChange = state::searchQuery,
                placeholder = "Title, keyword or phrase",
                palette = palette,
                leadingIcon = Icons.Filled.Search,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    state.submitSearch()
                    keyboard?.hide()
                }),
                trailing = {
                    IconButton(
                        onClick = {
                            state.submitSearch()
                            keyboard?.hide()
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Search stories",
                            tint = palette.act,
                        )
                    }
                },
                a11yLabel = "Search stories",
                minHeight = 48.dp,
                modifier = Modifier.padding(bottom = 8.dp),
                inputModifier = Modifier.focusRequester(focusRequester),
            )
            // LX67: selecting LitXDB sends the visible valid query once; new typing waits for Search.
            ChoiceFlowRow(
                selectableGroup = true,
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                listOf(SearchEngine.Literotica, SearchEngine.LitXdb).forEach { engine ->
                    val unavailable = engine == SearchEngine.LitXdb && !state.litxdbEnabledForSearch
                    val label = searchEngineLabel(engine)
                    TagChip(
                        label = label,
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = state.searchEngine == engine,
                        role = Role.RadioButton,
                        a11yLabel = if (unavailable) "Search engine $label, unavailable" else "Search engine $label",
                        onClick = { state.selectSearchEngine(engine) },
                    )
                }
            }
            state.litxdbSelectDisclosure?.let { disclosure ->
                Text(
                    disclosure,
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            val availability = state.litxdbAvailability
            val engineNotice = state.searchEngineNotice
            if (availability is LitxdbProviderAvailability.Disabled && availability.message != engineNotice) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    Text(
                        availability.message,
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (availability.reason == LitxdbDisabledReason.TermsRequired &&
                        state.litxdbTermsStatus != LitXdbTermsStatus.CONFIRMED
                    ) {
                        TextButton(
                            onClick = state::requestLitxdbTermsPrompt,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Review 18+ confirmation", color = palette.act, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            engineNotice?.let { notice ->
                AccentStatusBanner(
                    isChallenge = false,
                    title = "Search engine",
                    body = notice,
                    palette = palette,
                    modifier = Modifier
                        .padding(bottom = 6.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    if (state.searchEngine == SearchEngine.LitXdb) {
                        AppButton(
                            label = "Switch to Literotica",
                            onClick = { state.selectSearchEngine(SearchEngine.Literotica) },
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                        )
                    }
                    AppButton(
                        label = "Dismiss",
                        onClick = state::clearSearchEngineNotice,
                        palette = palette,
                        style = AppButtonStyle.Text,
                    )
                }
            }
            if (!state.litxdbTermsPromptVisible) {
                state.litxdbTermsMessage?.let { message ->
                    Text(
                        message,
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            // NX-01: compact result controls; duration presets live only inside Filters.
            val currentSortText = effectiveSearchSortLabel(
                filters = state.searchSpec.filters,
                sort = state.searchSpec.sort,
                engine = state.searchEngine,
                litxdb = activeLitxdbOptions,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Sort: $currentSortText",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.weight(1f),
                )
                if (!isLitxdb && availableTimeOption == null) {
                    FlowChip(
                        label = "Time limit +",
                        selected = false,
                        palette = palette,
                        onClick = state::openSearchFilters,
                        modifier = Modifier.heightIn(min = 48.dp),
                        role = Role.Button,
                        a11yLabel = "Add a time limit",
                    )
                }
            }
            if (isLitxdb) {
                if (litxdbFilterAction == LitxdbFilterAction.Header) {
                    AppButton(
                        label = "Edit LitXDB filters",
                        onClick = state::openSearchFilters,
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                state.litxdbDraftError?.let { error ->
                    Text(
                        error,
                        color = palette.acc,
                        style = AppType.supporting,
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        if (availableTimeOption != null && availableTimeResult != null) {
            item {
                Column(modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(
                        "${availableTimeResult.matches.size} loaded ${if (availableTimeResult.matches.size == 1) "story fits" else "stories fit"} ${availableTimeOption.label.lowercase()}." +
                            (availableTimeResult.unknownDurationCount.takeIf { it > 0 }?.let { " $it with unknown duration." } ?: ""),
                        color = palette.ink,
                        style = AppType.control,
                    )
                    availableTimeResult.partialResultNote?.let { note ->
                        Text(
                            note,
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (availableTimeResult.empty && state.searchPage.works.isEmpty().not()) {
                        Text(
                            "No loaded result fits that time. Choose Any length or load more pages.",
                            color = palette.mut,
                            style = AppType.supporting,
                        )
                    }
                }
            }
        }
        item {
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
                onRetry = { scope.launch { state.retryLastLiveSubmission() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.retryLastLiveSubmission() } },
            )
            // Removable active filter chicklets
            val active = state.searchSpec.filters
            val activeQuery = state.searchSpec.query
            val filterChips = remember(active) { activeFilterChips(active) }
            val litxdbChips = remember(state.searchEngine, activeLitxdbOptions) {
                if (isLitxdb) litxdbActiveFilterChips(activeLitxdbOptions) else emptyList()
            }
            if (activeQuery.isNotBlank() || filterChips.isNotEmpty() || litxdbChips.isNotEmpty() || availableTimeOption != null) {
                ChoiceFlowRow(
                    modifier = Modifier.padding(bottom = 6.dp),
                ) {
                    availableTimeOption?.let { option ->
                        TagChip(
                            label = "Time limit: ${option.label}",
                            variant = TagChipVariant.Removable,
                            palette = palette,
                            onRemove = { state.selectAvailableTimeOption(null) },
                            a11yLabel = "Remove time limit ${option.label}",
                        )
                    }
                    if (activeQuery.isNotBlank()) {
                        TagChip(
                            label = "Query: $activeQuery",
                            variant = TagChipVariant.Removable,
                            palette = palette,
                            onRemove = state::clearSearchQuery,
                            a11yLabel = "Remove search term $activeQuery",
                        )
                    }
                    if (!isLitxdb) {
                        filterChips.forEach { (label, removeAction) ->
                            TagChip(
                                label = label,
                                variant = TagChipVariant.Removable,
                                palette = palette,
                                onRemove = { state.removeSearchFilterChip(removeAction(active)) },
                                a11yLabel = "Remove filter $label",
                            )
                        }
                    }
                    litxdbChips.forEach { chip ->
                        TagChip(
                            label = chip.label,
                            variant = TagChipVariant.Removable,
                            palette = palette,
                            onRemove = {
                                state.editLitxdbOptions(chip.updated)
                                state.applyLitxdbOptions(state.searchSpec.query)
                            },
                            a11yLabel = "Remove filter ${chip.label}",
                        )
                    }
                    if (isLitxdb && active.hideRead) {
                        TagChip(
                            label = "Hide read",
                            variant = TagChipVariant.Removable,
                            palette = palette,
                            onRemove = {
                                state.editSearchFilters(active.copy(hideRead = false))
                                state.applyLitxdbOptions(state.searchSpec.query)
                            },
                            a11yLabel = "Remove filter Hide read",
                        )
                    }
                }
            }
            if (!isLitxdb && hasLocalResultFilters(active)) {
                Text(
                    "Excluded tags/categories and Hide read apply to loaded results only.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            if (!showRecovery) {
                state.lastRemovedSearchConstraint?.let { removed ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Removed ${removed.label}.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        TextButton(
                            onClick = { scope.launch { state.undoSearchConstraintRemoval() } },
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Undo removing ${removed.label}" },
                        ) {
                            Text("Undo", color = palette.act, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (state.searchHasSubmitted && (
                    state.searchPage.works.isNotEmpty() ||
                        resultCounts.hiddenOnPage > 0 ||
                        (isLitxdb && state.searchHiddenCount > 0)
                    )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeading("Results", palette)
                    if (resultCounts.serverTotal > 0) {
                        Text(
                            searchResultRangeText(state.searchPage.offset, resultCounts),
                            color = palette.mut,
                            style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                        )
                    }
                }
                if (isLitxdb) {
                    Text(
                        "LitXDB reports ${pluralize(resultCounts.serverTotal, "result")} total; " +
                            "${pluralize(state.searchPage.works.size, "visible row")} on this page.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    if (state.searchHiddenCount > 0) {
                        val readHidden = resultCounts.readHiddenOnPage
                        val providerHidden = (state.searchHiddenCount - readHidden).coerceAtLeast(0)
                        val reasons = buildList {
                            if (providerHidden > 0) {
                                add("invalid, unsupported, unavailable, or duplicate entries are hidden")
                            }
                            if (readHidden > 0) add("read stories are hidden by Hide read")
                        }
                        Text(
                            "${pluralize(state.searchHiddenCount, "LitXDB item")} on this page not shown: " +
                                reasons.joinToString("; ") + ".",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                if (!isLitxdb && resultCounts.hiddenOnPage > 0 && state.searchPage.works.isNotEmpty()) {
                    searchHiddenNote(resultCounts)?.let { note ->
                        Text(
                            note,
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }
        }
        if (state.searchPending) {
            item {
                Column(modifier = Modifier.padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Searching…", color = palette.mut, style = AppType.supporting)
                    TextButton(onClick = state::cancelSearch) { Text("Cancel search", color = palette.act) }
                }
            }
        } else if (state.searchCancelled) {
            item {
                Column(modifier = Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Search cancelled. Your previous results are unchanged.", color = palette.mut, style = AppType.supporting)
                    TextButton(onClick = state::searchAgain) { Text("Search again", color = palette.act) }
                }
            }
        } else if (state.searchFailure != null || state.searchChallengeUrl != null) {
            item {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    LiveStatusBanner(
                        error = state.searchFailure,
                        challengeUrl = state.searchChallengeUrl,
                        palette = palette,
                        onRetry = state::searchAgain,
                        onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.searchAgain() } },
                    )
                    if (isLitxdb) {
                        AppButton(
                            label = "Switch to Literotica",
                            onClick = { state.selectSearchEngine(SearchEngine.Literotica) },
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                        )
                    }
                }
            }
            if (displayWorks.isNotEmpty()) items(displayWorks, key = { it.id }) { work ->
                SearchResultRow(
                    work = work,
                    palette = palette,
                    saved = work.id in state.downloadedIds,
                    status = state.readingStatusFor(work.id),
                    estimate = state.readingEstimateFor(
                        work.id,
                        state.liveSubmissions[work.id]?.wordsCount?.toLong() ?: work.wordCount,
                    ),
                    partialIncomplete = state.isPartialWork(work.id),
                    loadedWords = state.loadedWordCount(work.id).takeIf { it > 0 } ?: work.wordCount,
                    synopsis = state.synopsisForWork(work),
                    expanded = state.storyInfoOpen(searchInfoKey, work.id),
                    onToggleInfo = { state.toggleStoryInfo(searchInfoKey, work.id) },
                ) {
                    scope.launch { state.openStoryFromWork(work) }
                }
            }
        } else if (state.searchUnsupportedConstraint != null) {
            item {
                AccentStatusBanner(
                    isChallenge = true,
                    title = "Tag search isn’t available here.",
                    body = if (state.searchPage.works.isEmpty()) {
                        "No search was run. No previous results are available to show."
                    } else {
                        "No search was run. Your previous results are shown unchanged."
                    },
                    palette = palette,
                    modifier = Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            if (displayWorks.isNotEmpty()) items(displayWorks, key = { it.id }) { work ->
                SearchResultRow(
                    work = work,
                    palette = palette,
                    saved = work.id in state.downloadedIds,
                    status = state.readingStatusFor(work.id),
                    estimate = state.readingEstimateFor(
                        work.id,
                        state.liveSubmissions[work.id]?.wordsCount?.toLong() ?: work.wordCount,
                    ),
                    partialIncomplete = state.isPartialWork(work.id),
                    loadedWords = state.loadedWordCount(work.id).takeIf { it > 0 } ?: work.wordCount,
                    synopsis = state.synopsisForWork(work),
                    expanded = state.storyInfoOpen(searchInfoKey, work.id),
                    onToggleInfo = { state.toggleStoryInfo(searchInfoKey, work.id) },
                ) {
                    scope.launch { state.openStoryFromWork(work) }
                }
            }
        } else if (!state.searchHasSubmitted) {
            item {
                EmptyStateIllustration(
                    icon = Icons.Filled.Search,
                    title = "Find your next story",
                    body = if (isLitxdb) {
                        "Enter a keyword, or narrow by rating, length, categories, or tags."
                    } else {
                        "Enter a keyword, or tap Filters to narrow by tags, categories, author, or sort."
                    },
                    palette = palette,
                    ctaLabel = if (isLitxdb) "Edit LitXDB filters" else "Open filters",
                    onCta = state::openSearchFilters,
                )
            }
        } else if (emptyMessage != null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        emptyMessage.title,
                        color = palette.ink,
                        style = AppType.sectionTitle,
                    )
                    Text(
                        emptyMessage.body,
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (resultsState == SearchResultsState.AllLocalHidden) {
                        OutlinedButton(
                            onClick = state::openSearchFilters,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(if (isLitxdb) "Edit LitXDB filters" else "Edit filters", color = palette.act)
                        }
                    }
                }
            }
        } else if (showRecovery) {
            item {
                SearchRecoveryBlock(state, palette, scope)
            }
        } else if (state.searchPage.works.isEmpty()) {
            item {
                EmptySearchResults(
                    palette = palette,
                    onEdit = state::openSearchFilters,
                    onClear = state::clearSearchFilters,
                    editLabel = if (isLitxdb) "Edit LitXDB filters" else "Edit filters",
                )
            }
        } else {
            items(displayWorks, key = { it.id }) { work ->
                SearchResultRow(
                    work = work,
                    palette = palette,
                    saved = work.id in state.downloadedIds,
                    status = state.readingStatusFor(work.id),
                    estimate = state.readingEstimateFor(
                        work.id,
                        state.liveSubmissions[work.id]?.wordsCount?.toLong() ?: work.wordCount,
                    ),
                    partialIncomplete = state.isPartialWork(work.id),
                    loadedWords = state.loadedWordCount(work.id).takeIf { it > 0 } ?: work.wordCount,
                    synopsis = state.synopsisForWork(work),
                    expanded = state.storyInfoOpen(searchInfoKey, work.id),
                    onToggleInfo = { state.toggleStoryInfo(searchInfoKey, work.id) },
                ) {
                    scope.launch { state.openStoryFromWork(work) }
                }
            }
        }
        if (!state.searchPending && !state.searchCancelled && state.searchFailure == null && state.searchChallengeUrl == null && state.searchUnsupportedConstraint == null && (resultCounts.shownOnPage > 0 || resultCounts.serverTotal > 0 || resultCounts.hiddenOnPage > 0)) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.searchPage.previous != null) {
                        OutlinedButton(onClick = { state.searchPage(state.searchPage.previous!!) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = palette.act)
                            Text("Prev", color = palette.act)
                        }
                    } else Spacer(Modifier.width(1.dp))
                    Text(
                        searchResultRangeText(state.searchPage.offset, resultCounts),
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    )
                    if (state.searchPage.next != null) {
                        OutlinedButton(onClick = { state.searchPage(state.searchPage.next!!) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Next", color = palette.act)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
                        }
                    } else Spacer(Modifier.width(1.dp))
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (showSavedSearches) {
        SavedSearchesSheet(state, palette) { showSavedSearches = false }
    }
}

private fun activeFilterChips(active: SearchFilters): List<Pair<String, (SearchFilters) -> SearchFilters>> = buildList {
    active.categories.sorted().forEach { cat ->
        add(cat to { f -> f.copy(categories = f.categories - cat) })
    }
    if (active.tags.isNotEmpty()) {
        add("Tags: ${active.tags.sorted().joinToString()}" to { f -> f.copy(tags = emptySet()) })
    }
    active.author?.let { author ->
        add("Author: $author" to { f -> f.copy(author = null) })
    }
    active.liveSort?.let { sort ->
        add(liveSortLabel(sort) to { f -> f.copy(liveSort = null) })
    }
    if (active.exactPhrase) add("Exact phrase" to { f -> f.copy(exactPhrase = false) })
    if (active.excludedCategories.isNotEmpty()) {
        add("Excluded categories: ${active.excludedCategories.sorted().joinToString()}" to { f -> f.copy(excludedCategories = emptySet()) })
    }
    if (active.excludedTags.isNotEmpty()) {
        add("Excluded tags: ${active.excludedTags.sorted().joinToString()}" to { f -> f.copy(excludedTags = emptySet()) })
    }
    if (active.hideRead) add("Hide read" to { f -> f.copy(hideRead = false) })
    if (active.popular) add("Popular" to { f -> f.copy(popular = false) })
    if (active.winner) add("Contest winner" to { f -> f.copy(winner = false) })
    if (active.editorsChoice) add("Editor's choice" to { f -> f.copy(editorsChoice = false) })
}

@Composable
private fun SearchResultRow(
    work: Work,
    palette: Palette,
    saved: Boolean = false,
    status: ReadingStatus = ReadingStatus.Unread,
    estimate: ReadingEstimate? = null,
    partialIncomplete: Boolean = false,
    loadedWords: Long? = null,
    synopsis: String? = null,
    expanded: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
    onOpen: () -> Unit,
) {
    // NX-02/NX-12: compact selector; duration only when reliable (partial copies have no total).
    val duration = if (partialIncomplete) {
        null
    } else {
        estimate?.takeIf { it.totalMinutes > 0 }?.let { "about ${it.totalMinutes} min" }
            ?: work.wordCount.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()?.let(StoryDurationPolicy::label)
    }
    val statusText = searchRowReadingText(status, estimate, partialIncomplete)
    StorySelectorRow(
        title = work.title,
        author = work.author,
        category = work.category,
        coverKey = work.coverKey.ifBlank { work.id },
        duration = duration,
        synopsis = synopsis,
        tags = work.tags,
        primaryLabel = StorySelectorPolicy.primaryActionLabel(status == ReadingStatus.InProgress),
        onRead = onOpen,
        palette = palette,
        expanded = expanded,
        withInfo = onToggleInfo != null,
        onToggleInfo = onToggleInfo,
        extraMetric = statusText,
        saved = saved,
    )
}
@Composable
fun SearchFiltersScreen(state: AppState, palette: Palette) {
    if (state.searchEngine == SearchEngine.LitXdb) {
        LitxdbFiltersScreen(state, palette)
    } else {
        OfficialSearchFiltersScreen(state, palette)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfficialSearchFiltersScreen(state: AppState, palette: Palette) {
    val density = LocalDensityTokens.current
    val stackedFields = LocalDensity.current.fontScale >= 1.5f
    val categories = remember(state.liveCategories) { state.liveCategories.map { it.name }.sorted() }
    val draft = state.searchDraftFilters
    var showAllCategoriesSheet by remember { mutableStateOf(false) }
    var excludeCategoryMode by remember { mutableStateOf(false) }
    var showSavedSearches by remember { mutableStateOf(false) }

    // Audit #4: explicit live-sort values override any legacy spec.sort fallback.
    val sortChoices = listOf(
        "relevant" to "Relevance",
        "date desc" to "Newest",
        "vote desc" to "Votes",
        "comments desc" to "Comments",
        "date asc" to "Oldest",
    )
    val effectiveSortChoice = draft.liveSort?.trim()?.takeIf { it.isNotEmpty() } ?: when (state.searchDraftSort) {
        SearchSort.WordCount -> "vote desc"
        SearchSort.Title -> "relevant"
    }
    val activeCount = draft.categories.size +
        draft.excludedCategories.size +
        (if (state.searchAdvancedTagsText.isNotBlank()) 1 else 0) +
        (if (state.searchAdvancedExcludedTagsText.isNotBlank()) 1 else 0) +
        (if (!draft.author.isNullOrBlank()) 1 else 0) +
        (if (draft.liveSort != null) 1 else 0) +
        (if (draft.popular) 1 else 0) +
        (if (draft.winner) 1 else 0) +
        (if (draft.editorsChoice) 1 else 0) +
        (if (draft.hideRead) 1 else 0) +
        (if (draft.exactPhrase) 1 else 0)

    val inlineLimit = 11
    val inlineCategories = categories.take(inlineLimit)
    val extraCount = (categories.size - inlineCategories.size).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = density.gutter),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Advanced Search",
                        color = palette.ink,
                        style = AppType.screenTitle,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (activeCount > 0) {
                        Text(
                            "$activeCount active",
                            color = palette.acc,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        )
                    }
                }
                if (!state.litxdbTermsPromptVisible) {
                    state.litxdbTermsMessage?.let { message ->
                        Text(
                            message,
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = {
                            state.clearSearchPresetMessage()
                            showSavedSearches = true
                        },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Open saved searches" },
                    ) {
                        Text("Saved searches", color = palette.act, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                FieldLabel("Keywords", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = state.searchAdvancedQuery,
                    onValueChange = state::editSearchAdvancedQuery,
                    placeholder = "Title, keyword or phrase",
                    palette = palette,
                    leadingIcon = Icons.Filled.Search,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                    a11yLabel = "Search keywords or phrase",
                    modifier = Modifier.padding(bottom = 12.dp),
                )

                // Paired Tags & Author when space allows; stack at large font sizes.
                if (stackedFields) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column {
                            FieldLabel("Tags", palette, modifier = Modifier.padding(bottom = 5.dp))
                            TonalField(
                                value = state.searchAdvancedTagsText,
                                onValueChange = state::editSearchTags,
                                placeholder = "slow, office",
                                palette = palette,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                                a11yLabel = "Tags, comma-separated",
                            )
                        }
                        Column {
                            FieldLabel("Author", palette, modifier = Modifier.padding(bottom = 5.dp))
                            TonalField(
                                value = draft.author.orEmpty(),
                                onValueChange = { input ->
                                    state.editSearchFilters(draft.copy(author = input.takeIf { it.isNotBlank() }))
                                },
                                placeholder = "Username",
                                palette = palette,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                                a11yLabel = "Author username",
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FieldLabel("Tags", palette, modifier = Modifier.padding(bottom = 5.dp))
                            TonalField(
                                value = state.searchAdvancedTagsText,
                                onValueChange = state::editSearchTags,
                                placeholder = "slow, office",
                                palette = palette,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                                a11yLabel = "Tags, comma-separated",
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            FieldLabel("Author", palette, modifier = Modifier.padding(bottom = 5.dp))
                            TonalField(
                                value = draft.author.orEmpty(),
                                onValueChange = { input ->
                                    state.editSearchFilters(draft.copy(author = input.takeIf { it.isNotBlank() }))
                                },
                                placeholder = "Username",
                                palette = palette,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                                a11yLabel = "Author username",
                            )
                        }
                    }
                }

                FieldLabel("Excluded tags", palette, modifier = Modifier.padding(bottom = 5.dp))
                TonalField(
                    value = state.searchAdvancedExcludedTagsText,
                    onValueChange = state::editSearchExcludedTags,
                    placeholder = "outdoor, horror",
                    palette = palette,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                    a11yLabel = "Excluded tags, comma-separated",
                    modifier = Modifier.padding(bottom = 12.dp),
                )

                FieldLabel("Sort by", palette, modifier = Modifier.padding(bottom = 4.dp))
                ChoiceFlowRow(
                    selectableGroup = true,
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    sortChoices.forEach { (value, label) ->
                        TagChip(
                            label = label,
                            variant = TagChipVariant.Selectable,
                            palette = palette,
                            selected = effectiveSortChoice == value,
                            role = Role.RadioButton,
                            a11yLabel = "Sort by $label",
                            onClick = { state.editSearchFilters(draft.copy(liveSort = value)) },
                        )
                    }
                }

                FieldLabel("Highlights", palette, modifier = Modifier.padding(bottom = 4.dp))
                ChoiceFlowRow(
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    TagChip("Popular", TagChipVariant.Selectable, palette, selected = draft.popular, role = Role.Checkbox, onClick = {
                        state.editSearchFilters(draft.copy(popular = !draft.popular))
                    })
                    TagChip("Contest winners", TagChipVariant.Selectable, palette, selected = draft.winner, role = Role.Checkbox, onClick = {
                        state.editSearchFilters(draft.copy(winner = !draft.winner))
                    })
                    TagChip("Editor's choice", TagChipVariant.Selectable, palette, selected = draft.editorsChoice, role = Role.Checkbox, onClick = {
                        state.editSearchFilters(draft.copy(editorsChoice = !draft.editorsChoice))
                    })
                    TagChip("Exact phrase", TagChipVariant.Selectable, palette, selected = draft.exactPhrase, role = Role.Checkbox, onClick = {
                        state.editSearchFilters(draft.copy(exactPhrase = !draft.exactPhrase))
                    })
                    TagChip("Hide read", TagChipVariant.Selectable, palette, selected = draft.hideRead, role = Role.Checkbox, onClick = {
                        state.editSearchFilters(draft.copy(hideRead = !draft.hideRead))
                    })
                }

                FieldLabel("Time limit", palette, modifier = Modifier.padding(bottom = 4.dp))
                ChoiceFlowRow(
                    selectableGroup = true,
                    modifier = Modifier.padding(bottom = if (state.searchDraftAvailableTimeOption != null) 2.dp else 10.dp),
                ) {
                    TagChip(
                        label = "Any length",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = state.searchDraftAvailableTimeOption == null,
                        role = Role.RadioButton,
                        a11yLabel = "Time limit any length",
                        onClick = { state.editSearchDraftAvailableTime(null) },
                    )
                    availableTimeOptions().forEach { option ->
                        TagChip(
                            label = option.label,
                            variant = TagChipVariant.Selectable,
                            palette = palette,
                            selected = state.searchDraftAvailableTimeOption == option,
                            role = Role.RadioButton,
                            a11yLabel = "Time limit ${option.label}",
                            onClick = {
                                if (state.searchDraftAvailableTimeOption != option) {
                                    state.editSearchDraftAvailableTime(option)
                                }
                            },
                        )
                    }
                }
                if (state.searchDraftAvailableTimeOption != null) {
                    Text(
                        "Time limits apply to loaded stories only.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }

                if (categories.isNotEmpty()) {
                    FieldLabel("Categories (any match)", palette, modifier = Modifier.padding(bottom = 4.dp))
                    ChoiceFlowRow(
                        modifier = Modifier.padding(bottom = 4.dp),
                    ) {
                        inlineCategories.forEach { category ->
                            TagChip(
                                label = category,
                                variant = TagChipVariant.Selectable,
                                palette = palette,
                                selected = category in draft.categories,
                                role = Role.Checkbox,
                                a11yLabel = "Category $category",
                                onClick = {
                                    val selected = if (category in draft.categories) draft.categories - category else draft.categories + category
                                    state.editSearchFilters(draft.copy(categories = selected))
                                },
                            )
                        }
                        if (extraCount > 0) {
                            TagChip(
                                label = "+ $extraCount more",
                                variant = TagChipVariant.Navigation,
                                palette = palette,
                                a11yLabel = "Show $extraCount more categories",
                                onClick = {
                                    excludeCategoryMode = false
                                    showAllCategoriesSheet = true
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                excludeCategoryMode = true
                                showAllCategoriesSheet = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Exclude categories" },
                        ) {
                            Text("Exclude categories", color = palette.act, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        if (draft.excludedCategories.isNotEmpty()) {
                            Text(
                                "${draft.excludedCategories.size} excluded",
                                color = palette.mut,
                                fontSize = 11.5.sp,
                                style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                            )
                        }
                    }
                    if (draft.excludedCategories.isNotEmpty()) {
                        Text(
                            "Excluded: ${draft.excludedCategories.sorted().joinToString(", ")}",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        state.searchDraftError?.let { error ->
            Text(
                error,
                color = palette.acc,
                fontSize = 12.5.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = density.gutter, vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        StickyActionBar(
            palette = palette,
            secondaryLabel = "Reset",
            onSecondary = state::resetSearchFilters,
            primaryLabel = "Search stories",
            onPrimary = state::applySearchFilters,
        )
    }

    if (showAllCategoriesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAllCategoriesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.bg,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (excludeCategoryMode) "Exclude categories" else "All categories",
                        color = palette.ink,
                        style = AppType.sectionTitle,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    TextButton(onClick = { showAllCategoriesSheet = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Done", color = palette.act, fontWeight = FontWeight.Bold)
                    }
                }
                ChoiceFlowRow(
                    selectableGroup = true,
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    TagChip(
                        label = "Include",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = !excludeCategoryMode,
                        role = Role.RadioButton,
                        a11yLabel = "Include categories",
                        onClick = { excludeCategoryMode = false },
                    )
                    TagChip(
                        label = "Exclude",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = excludeCategoryMode,
                        role = Role.RadioButton,
                        a11yLabel = "Exclude categories",
                        onClick = { excludeCategoryMode = true },
                    )
                }
                val categoryColumns = if (LocalDensity.current.fontScale >= 1.5f) 1 else 2
                val categoryGap = density.gridGap
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(categories.chunked(categoryColumns), key = { row -> row.joinToString("|") }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = categoryGap),
                            horizontalArrangement = Arrangement.spacedBy(categoryGap),
                            verticalAlignment = Alignment.Top,
                        ) {
                            row.forEach { category ->
                                val selectedSet = if (excludeCategoryMode) draft.excludedCategories else draft.categories
                                Box(modifier = Modifier.weight(1f)) {
                                    TagChip(
                                        label = category,
                                        variant = TagChipVariant.Selectable,
                                        palette = palette,
                                        selected = category in selectedSet,
                                        role = Role.Checkbox,
                                        a11yLabel = "Category $category",
                                        fillWidth = true,
                                        onClick = {
                                            val updated = if (category in selectedSet) selectedSet - category else selectedSet + category
                                            state.editSearchFilters(
                                                if (excludeCategoryMode) {
                                                    draft.copy(excludedCategories = updated)
                                                } else {
                                                    draft.copy(categories = updated)
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                            if (categoryColumns > 1 && row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }

    if (showSavedSearches) {
        SavedSearchesSheet(state, palette) { showSavedSearches = false }
    }
}

@Composable
private fun SearchRecoveryBlock(
    state: AppState,
    palette: Palette,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val spec = state.searchSpec
    val availableTimeOption = state.availableTimeOption
    val draft = remember(spec, availableTimeOption) {
        SearchDraftState(
            query = spec.query,
            spec = spec.copy(query = spec.query),
            availableTimeOption = availableTimeOption,
        )
    }
    val restrictions = remember(spec, state.languageId, availableTimeOption) {
        describeSearchRestrictions(spec, state.languageId, availableTimeOption)
    }
    val constraints = remember(draft) { activeSearchConstraints(draft) }
    val query = clearedQueryTerms(draft)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "No stories matched",
            color = palette.ink,
            style = AppType.sectionTitle,
        )
        Text(
            "We searched: ${restrictions.joinToString(" · ")}",
            color = palette.mut,
            style = AppType.supporting,
        )
        if (query.isNotBlank()) {
            Text(
                if (draft.filters.exactPhrase) {
                    "Exact phrase matches the whole query in titles and text. Broaden it or try the term as an author name."
                } else {
                    "Try the exact phrase, or search the term as an author name."
                },
                color = palette.mut,
                style = AppType.supporting,
            )
            ChoiceFlowRow {
                if (draft.filters.exactPhrase) {
                    TagChip(
                        label = "Search broader",
                        variant = TagChipVariant.Navigation,
                        palette = palette,
                        a11yLabel = "Search broader without exact phrase",
                        onClick = { state.applySearchRecoveryDraft(broadenSearch(draft)) },
                    )
                } else {
                    TagChip(
                        label = "Search exact phrase",
                        variant = TagChipVariant.Navigation,
                        palette = palette,
                        a11yLabel = "Search exact phrase in title and text",
                        onClick = { state.applySearchRecoveryDraft(exactPhraseDraft(draft)) },
                    )
                }
                if (draft.filters.author.isNullOrBlank()) {
                    TagChip(
                        label = "Search as author",
                        variant = TagChipVariant.Navigation,
                        palette = palette,
                        a11yLabel = "Search the term as an author name",
                        onClick = { state.applySearchRecoveryDraft(swapQueryToAuthor(draft)) },
                    )
                }
            }
        }
        if (constraints.isNotEmpty()) {
            FieldLabel("Remove one constraint", palette)
            ChoiceFlowRow {
                constraints.forEach { (kind, label) ->
                    TagChip(
                        label = "Remove $label",
                        variant = TagChipVariant.Removable,
                        palette = palette,
                        onRemove = { scope.launch { state.removeSearchConstraint(kind) } },
                        a11yLabel = "Remove $label constraint",
                    )
                }
            }
        }
        ChoiceFlowRow {
            OutlinedButton(
                onClick = state::openSearchFilters,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Edit filters", color = palette.act)
            }
            if (searchDraftHasConstraints(draft)) {
                OutlinedButton(
                    onClick = state::clearAllSearchConstraints,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Clear all", color = palette.act)
                }
            }
            if (state.lastRemovedSearchConstraint != null) {
                TextButton(
                    onClick = { scope.launch { state.undoSearchConstraintRemoval() } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Undo", color = palette.act, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EmptySearchResults(
    palette: Palette,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    editLabel: String = "Edit filters",
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyStateIllustration(
            icon = Icons.Filled.Search,
            title = "No matching stories",
            body = "Try another term or remove a filter.",
            palette = palette,
            ctaLabel = editLabel,
            onCta = onEdit,
        )
        TextButton(onClick = onClear) {
            Text("Clear filters", color = palette.mut, fontWeight = FontWeight.SemiBold)
        }
    }
}
