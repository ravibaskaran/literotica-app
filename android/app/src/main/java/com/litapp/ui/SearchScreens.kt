package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.data.FixtureSearch
import com.litapp.data.SearchSort
import com.litapp.data.Work
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(state: AppState, palette: Palette) {
    val scope = rememberCoroutineScope()
    val focusRequester = androidx.compose.runtime.remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(state) {
        onDispose {
            if (state.tab !in setOf(Route.Details, Route.AdvancedFilters, Route.Reader, Route.Audio)) state.cancelSearch()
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
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        state = listState,
    ) {
        item {
            Text("Story Search", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif)
            Text(
                if (state.isLiveEnabled) "Literotica stories" else "Sample stories",
                color = palette.mut,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panel, RoundedCornerShape(16.dp))
                    .border(1.dp, palette.rule, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Icon(Icons.Filled.Search, contentDescription = null, tint = palette.act)
                BasicTextField(
                    value = state.searchDraftQuery,
                    onValueChange = state::searchQuery,
                    singleLine = true,
                    keyboardActions = KeyboardActions(onSearch = {
                        state.submitSearch()
                        keyboard?.hide()
                    }),
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 17.sp),
                    cursorBrush = SolidColor(palette.act),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                    modifier = Modifier.weight(1f).padding(start = 14.dp).focusRequester(focusRequester).semantics { contentDescription = "Search stories" },
                    decorationBox = { inner ->
                        Box {
                            if (state.searchDraftQuery.isEmpty()) {
                                Text("Title, keyword or phrase", color = palette.mut, fontSize = 17.sp)
                            }
                            inner()
                        }
                    },
                )
                Button(
                    onClick = {
                        state.submitSearch()
                        keyboard?.hide()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Search", fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.semantics { contentDescription = "Search stories" }) }
            }
            androidx.compose.material3.TextButton(
                onClick = state::openSearchFilters,
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Open advanced search" },
            ) { Text("Advanced search", color = palette.act) }
        }
        item {
            LiveStoryLoadingNotice(
                loading = state.liveReaderLoading,
                error = state.liveReaderError,
                challengeUrl = state.liveReaderChallengeUrl,
                palette = palette,
                onDismiss = state::dismissLiveReaderError,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Results", color = palette.ink, fontSize = 26.sp, fontFamily = FontFamily.Serif)
            }
            val active = state.searchSpec.filters
            val labels = listOfNotNull(
                active.categories.takeIf { it.isNotEmpty() }?.let { "Categories: ${it.sorted().joinToString()}" },
                active.tags.takeIf { it.isNotEmpty() }?.let { "Tags: ${it.sorted().joinToString()}" },
                active.author?.let { "Author: $it" },
                active.liveSort?.let { "Sort: ${liveSortLabel(it)}" },
                "Popular".takeIf { active.popular },
                "Contest winner".takeIf { active.winner },
                "Editor's choice".takeIf { active.editorsChoice },
            )
            if (labels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    labels.forEach { label -> Text(label, color = palette.act, fontSize = 13.sp) }
                }
            }
        }
        if (state.searchPending) {
            item {
                Text("Searching…", color = palette.mut, modifier = Modifier.padding(vertical = 22.dp))
                androidx.compose.material3.TextButton(onClick = state::cancelSearch) { Text("Cancel search") }
            }
        } else if (state.searchCancelled) {
            item {
                Text("Search cancelled. Your previous results are unchanged.", color = palette.mut, modifier = Modifier.padding(vertical = 16.dp))
                androidx.compose.material3.TextButton(onClick = state::searchAgain) { Text("Search again") }
            }
        } else if (state.searchFailure != null || state.searchChallengeUrl != null) {
            item {
                LiveStatusBanner(
                    error = state.searchFailure,
                    challengeUrl = state.searchChallengeUrl,
                    palette = palette,
                    onRetry = state::searchAgain,
                )
            }
            if (state.searchPage.works.isNotEmpty()) items(state.searchPage.works, key = { it.id }) { work ->
                SearchResultRow(work, palette) {
                    scope.launch {
                        val sub = state.liveSubmissions[work.id]
                        if (sub != null) state.openLiveSubmission(sub) else state.openReader(work)
                    }
                }
            }
        } else if (state.searchUnsupportedConstraint != null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Tag search isn’t available here.", color = palette.ink, fontWeight = FontWeight.Medium)
                    Text(
                        if (state.searchPage.works.isEmpty())
                            "No search was run. No previous results are available to show."
                        else "No search was run. Your previous results are shown unchanged.",
                        color = palette.mut,
                    )
                }
            }
            if (state.searchPage.works.isNotEmpty()) items(state.searchPage.works, key = { it.id }) { work ->
                SearchResultRow(work, palette) {
                    scope.launch {
                        val sub = state.liveSubmissions[work.id]
                        if (sub != null) state.openLiveSubmission(sub) else state.openReader(work)
                    }
                }
            }
        } else if (!state.searchHasSubmitted) {
            item {
                Text(
                    if (state.isLiveEnabled) "Search Literotica stories" else "Search sample stories",
                    color = palette.ink,
                    fontSize = 23.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.padding(top = 14.dp),
                )
                Text(
                    "Enter a keyword, or open Advanced search to search by tags, categories, author, or sort.",
                    color = palette.mut,
                    modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
                )
            }
        } else if (state.searchPage.works.isEmpty()) {
            item {
                FixtureEmptySearch(
                    palette = palette,
                    onEdit = state::openSearchFilters,
                    onClear = state::clearSearchFilters,
                )
            }
        } else {
            items(state.searchPage.works, key = { it.id }) { work ->
                SearchResultRow(work, palette) {
                    scope.launch {
                        val sub = state.liveSubmissions[work.id]
                        if (sub != null) state.openLiveSubmission(sub) else state.openReader(work)
                    }
                }
            }
        }
        if (!state.searchPending && !state.searchCancelled && state.searchFailure == null && state.searchChallengeUrl == null && state.searchUnsupportedConstraint == null && state.searchPage.works.isNotEmpty()) item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.searchPage.previous != null) {
                    OutlinedButton(onClick = { state.searchPage(state.searchPage.previous!!) }) {
                        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null)
                        Text("Previous")
                    }
                } else Spacer(Modifier.width(1.dp))
                Text(
                    if (state.searchPage.total == 0) "${state.searchPage.works.size} results"
                    else "${state.searchPage.offset + 1}–${state.searchPage.offset + state.searchPage.works.size} of ${state.searchPage.total}",
                    color = palette.mut,
                    fontSize = 13.sp,
                )
                if (state.searchPage.next != null) {
                    OutlinedButton(onClick = { state.searchPage(state.searchPage.next!!) }) {
                        Text("Next")
                        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                } else Spacer(Modifier.width(1.dp))
            }
        }
    }
}

@Composable
private fun SearchResultRow(work: Work, palette: Palette, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${work.title} by ${work.author}. Open in Reader."
            }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Jacket(
            coverKey = work.coverKey,
            title = work.title,
            category = work.category,
            surface = palette.bg,
            modifier = Modifier.width(44.dp).height(60.dp),
            cornerRadius = 2.dp,
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(work.title, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
            Text(
                "${work.author} · ${work.category} · ${work.wordCount} words",
                color = palette.mut,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
}

@Composable
fun SearchFiltersScreen(state: AppState, palette: Palette) {
    val categories = if (state.liveCategories.isNotEmpty()) {
        state.liveCategories.map { it.name }.sorted()
    } else {
        FixtureSearch.categories(state.searchableStories)
    }
    val authors = FixtureSearch.authors(state.searchableStories)
    val draft = state.searchDraftFilters
    val sortChoices = listOf(
        null to "Relevance",
        "date desc" to "Date · newest first",
        "date asc" to "Date · oldest first",
        "vote desc" to "Votes · highest first",
        "vote asc" to "Votes · lowest first",
        "comments desc" to "Comments · most first",
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text("Advanced Search", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif)
            Text(
                "Keyword and filters stay as drafts until you tap Search stories.",
                color = palette.mut,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
            )
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("Keywords / phrase", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                BasicTextField(
                    value = state.searchAdvancedQuery,
                    onValueChange = state::editSearchAdvancedQuery,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(palette.act),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentDescription = "Search keywords or phrase" },
                    decorationBox = { inner ->
                        Box {
                            if (state.searchAdvancedQuery.isEmpty()) Text("Title, keyword or phrase", color = palette.mut)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.fillMaxWidth().padding(top = 10.dp).height(1.dp).background(palette.rule))
            }
        }
        item {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("Tags", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    if (state.isLiveEnabled) {
                        "Enter comma-separated tags. When tags are provided, live search runs in tag mode."
                    } else {
                        "Enter comma-separated tags. The current local source does not support tag search, so applying tags will not run a search."
                    },
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                BasicTextField(
                    value = state.searchAdvancedTagsText,
                    onValueChange = state::editSearchTags,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 16.sp),
                    cursorBrush = SolidColor(palette.act),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        .background(palette.panel, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .semantics { contentDescription = "Tags, comma-separated" },
                    decorationBox = { inner ->
                        Box {
                            if (state.searchAdvancedTagsText.isEmpty()) Text("Enter tags separated by commas", color = palette.mut)
                            inner()
                        }
                    },
                )
            }
        }
        item {
            if (state.isLiveEnabled) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text("Author", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    BasicTextField(
                        value = draft.author.orEmpty(),
                        onValueChange = { input ->
                            state.editSearchFilters(draft.copy(author = input.takeIf { it.isNotBlank() }))
                        },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = palette.ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(palette.act),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            .background(palette.panel, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .semantics { contentDescription = "Author username" },
                        decorationBox = { inner ->
                            Box {
                                if (draft.author.isNullOrEmpty()) Text("Optional author username", color = palette.mut)
                                inner()
                            }
                        },
                    )
                }
                val currentSortLabel = sortChoices.firstOrNull { it.first == draft.liveSort }?.second ?: "Relevance"
                FilterChoiceRow("Sort", currentSortLabel, palette) {
                    val idx = sortChoices.indexOfFirst { it.first == draft.liveSort }.coerceAtLeast(0)
                    val nextSort = sortChoices[(idx + 1) % sortChoices.size].first
                    state.editSearchFilters(draft.copy(liveSort = nextSort))
                }
                FilterMultiChoiceRow("Popular", draft.popular, palette) {
                    state.editSearchFilters(draft.copy(popular = !draft.popular))
                }
                FilterMultiChoiceRow("Contest winners", draft.winner, palette) {
                    state.editSearchFilters(draft.copy(winner = !draft.winner))
                }
                FilterMultiChoiceRow("Editor's choice", draft.editorsChoice, palette) {
                    state.editSearchFilters(draft.copy(editorsChoice = !draft.editorsChoice))
                }
            } else {
                FilterChoiceRow("Author", draft.author?.let { "Fictional fixture author: $it" } ?: "Any fixture author", palette) {
                    val options = listOf(null) + authors
                    val index = options.indexOf(draft.author).coerceAtLeast(0)
                    state.editSearchFilters(draft.copy(author = options[(index + 1) % options.size]))
                }
                FilterChoiceRow("Order", if (state.searchDraftSort == SearchSort.Title) "Title · A–Z" else "Word count · ascending", palette) {
                    state.editSearchSort(if (state.searchDraftSort == SearchSort.Title) SearchSort.WordCount else SearchSort.Title)
                }
            }
        }
        item {
            Text("Categories", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            Text("Choose one or more categories.", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
            categories.forEach { category ->
                FilterMultiChoiceRow(category, category in draft.categories, palette) {
                    val selected = if (category in draft.categories) draft.categories - category else draft.categories + category
                    state.editSearchFilters(draft.copy(categories = selected))
                }
            }
        }
        item {
            Button(
                onClick = state::applySearchFilters,
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Search stories", fontSize = 16.sp, fontWeight = FontWeight.Medium) }
            OutlinedButton(
                onClick = state::resetSearchFilters,
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Reset filters", color = palette.act, fontSize = 16.sp) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun liveSortLabel(value: String): String = when (value) {
    "date desc" -> "Date (newest)"
    "date asc" -> "Date (oldest)"
    "vote desc" -> "Votes (high)"
    "vote asc" -> "Votes (low)"
    "comments desc" -> "Comments (high)"
    "comments asc" -> "Comments (low)"
    else -> "Relevance"
}

@Composable
private fun FilterMultiChoiceRow(label: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = "$label${if (selected) ", selected" else ""}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = null)
        Text(label, color = palette.ink, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
    }
}

@Composable
private fun FilterChoiceRow(label: String, value: String, palette: Palette, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).semantics { contentDescription = "$label: $value. Tap to change." }.padding(vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(value, color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp))
            }
            androidx.compose.material3.Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Spacer(Modifier.fillMaxWidth().padding(top = 10.dp).height(1.dp).background(palette.rule))
    }
}
