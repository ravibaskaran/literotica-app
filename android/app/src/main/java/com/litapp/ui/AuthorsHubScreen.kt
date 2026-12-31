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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiteroticaApiClient
import com.litapp.core.LiveAuthorDirectoryItem
import kotlinx.coroutines.launch

enum class AuthorsHubTab(val label: String) {
    Top("Top"),
    New("New"),
    Random("Random"),
    Search("Find authors"),
}

@Composable
internal fun AuthorsHubScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val genders = listOf(null to "All", "f" to "Female", "m" to "Male", "c" to "Couple")
    val tabs = AuthorsHubTab.entries
    val periods = LiteroticaApiClient.supportedAuthorTopPeriods

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = density.gutter),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Authors",
                    color = palette.ink,
                    style = AppType.screenTitle,
                    modifier = Modifier.weight(1f),
                )
                if (state.authorsHubItems.isNotEmpty()) {
                    SectionKicker("${state.authorsHubItems.size} loaded", palette)
                }
            }
            EditorialTabRow(
                labels = tabs.map { it.label },
                selectedIndex = tabs.indexOf(state.authorsHubTab).coerceAtLeast(0),
                palette = palette,
                onSelect = { idx -> scope.launch { state.setAuthorsHubTab(tabs[idx]) } },
                modifier = Modifier.padding(bottom = 10.dp),
            )
            when (state.authorsHubTab) {
                AuthorsHubTab.Top -> {
                    SegmentedPeriodBar(
                        labels = periods.map { it.shortLabel() },
                        selectedIndex = periods.indexOf(state.authorsHubPeriod).coerceAtLeast(0),
                        palette = palette,
                        onSelect = { idx -> scope.launch { state.setAuthorsHubPeriod(periods[idx]) } },
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                AuthorsHubTab.Search -> {
                    TonalField(
                        value = state.authorsHubQuery,
                        onValueChange = state::editAuthorsHubQuery,
                        placeholder = "Author username",
                        palette = palette,
                        leadingIcon = Icons.Filled.Search,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { scope.launch { state.submitAuthorsHubSearch() } },
                        ),
                        trailing = {
                            IconButton(
                                onClick = { scope.launch { state.submitAuthorsHubSearch() } },
                                enabled = state.authorsHubQuery.isNotBlank() && !state.authorsHubLoading,
                            ) {
                                Icon(
                                    Icons.Filled.Search,
                                    contentDescription = "Search authors",
                                    tint = if (state.authorsHubQuery.isNotBlank()) palette.act else palette.mut,
                                )
                            }
                        },
                        a11yLabel = "Search author name",
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    state.authorsHubQueryError?.let { error ->
                        Text(
                            error,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    ChoiceFlowRow(
                        selectableGroup = true,
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        genders.forEach { (code, label) ->
                            FlowChip(
                                label = label,
                                selected = state.authorsHubGender == code,
                                palette = palette,
                                onClick = { scope.launch { state.setAuthorsHubGender(code) } },
                                role = Role.RadioButton,
                            )
                        }
                    }
                }
                AuthorsHubTab.New -> Unit
                AuthorsHubTab.Random -> Unit
            }
            if (state.authorsHubItems.isEmpty()) {
                LiveStatusBanner(
                    error = state.authorsHubError,
                    challengeUrl = state.authorsHubChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.reloadAuthorsHub() } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.reloadAuthorsHub() } },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        if (state.authorsHubLoading && state.authorsHubItems.isEmpty()) {
            item {
                Text(
                    "Loading authors…",
                    color = palette.mut,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(vertical = 18.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else if (state.authorsHubItems.isEmpty() && state.authorsHubError == null && state.authorsHubChallengeUrl == null) {
            item {
                EmptyStateIllustration(
                    icon = Icons.Filled.Person,
                    title = if (state.authorsHubTab == AuthorsHubTab.Search && state.authorsHubQuery.isBlank()) {
                        "Find an author"
                    } else {
                        "No authors found"
                    },
                    body = when {
                        state.authorsHubTab == AuthorsHubTab.Search && state.authorsHubQuery.isBlank() ->
                            "Enter an author name to search Literotica authors."
                        state.authorsHubTab == AuthorsHubTab.Search -> "Try another name or filter."
                        else -> "Try another filter or period."
                    },
                    palette = palette,
                )
            }
        }
        items(
            state.authorsHubItems,
            key = { it.userId.takeIf { id -> id > 0 } ?: it.username.lowercase().hashCode() },
        ) { author ->
            AuthorDirectoryRow(author, palette) {
                state.launchUiLoad {
                    state.openLiveAuthor(author.userId, author.username, from = Route.AuthorsHub)
                }
            }
        }
        if (state.authorsHubItems.isNotEmpty() &&
            (state.authorsHubError != null || state.authorsHubChallengeUrl != null)
        ) {
            item {
                LiveStatusBanner(
                    error = state.authorsHubError,
                    challengeUrl = state.authorsHubChallengeUrl,
                    palette = palette,
                    onRetry = {
                        scope.launch {
                            if (state.authorsHubRetryReload) {
                                state.reloadAuthorsHub()
                            } else if (state.authorsHubTab == AuthorsHubTab.Random) {
                                state.loadMoreRandomAuthors()
                            } else {
                                state.loadMoreAuthorsHub()
                            }
                        }
                    },
                    onVerifyInApp = { url ->
                        state.openCloudflareVerify(url) {
                            if (state.authorsHubRetryReload) {
                                state.reloadAuthorsHub()
                            } else if (state.authorsHubTab == AuthorsHubTab.Random) {
                                state.loadMoreRandomAuthors()
                            } else {
                                state.loadMoreAuthorsHub()
                            }
                        }
                    },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
        if (state.authorsHubTab == AuthorsHubTab.Random &&
            !state.authorsHubRetryReload &&
            state.authorsHubError == null &&
            state.authorsHubChallengeUrl == null
        ) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreRandomAuthors() } },
                    enabled = !state.authorsHubLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (state.authorsHubLoading) "Loading…" else "More Random Authors",
                        color = palette.act,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        } else if (state.authorsHubPage < state.authorsHubTotalPages &&
            !state.authorsHubRetryReload &&
            state.authorsHubError == null &&
            state.authorsHubChallengeUrl == null
        ) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreAuthorsHub() } },
                    enabled = !state.authorsHubLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (state.authorsHubLoading) "Loading…" else "More authors",
                        color = palette.act,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AuthorDirectoryRow(
    author: LiveAuthorDirectoryItem,
    palette: Palette,
    onOpen: () -> Unit,
) {
    val density = LocalDensityTokens.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Open author ${author.username}"
                }
                .padding(vertical = density.rowVerticalPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonogramAvatar(name = author.username, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    author.username,
                    color = palette.ink,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val stats = buildList {
                    if (author.storiesCount > 0) add("${author.storiesCount} stories")
                    if (author.followersCount > 0) add("${author.followersCount} followers")
                }
                if (stats.isNotEmpty()) {
                    Text(
                        stats.joinToString(" · "),
                        color = palette.act,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
                if (author.bio.isNotBlank()) {
                    Text(
                        author.bio,
                        color = palette.mut,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}
