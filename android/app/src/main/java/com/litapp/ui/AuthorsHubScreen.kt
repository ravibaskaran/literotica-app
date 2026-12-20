package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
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
    Search("Find authors"),
}

@Composable
internal fun AuthorsHubScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val genders = listOf(null to "All", "f" to "Female", "m" to "Male", "c" to "Couple")

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text(
                "Authors",
                color = palette.ink,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            ) {
                AuthorsHubTab.entries.forEach { tab ->
                    SelectableChip(tab.label, state.authorsHubTab == tab, palette) {
                        scope.launch { state.setAuthorsHubTab(tab) }
                    }
                }
            }
            when (state.authorsHubTab) {
                AuthorsHubTab.Top -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    ) {
                        LiteroticaApiClient.supportedAuthorTopPeriods.forEach { period ->
                            SelectableChip(period.label, state.authorsHubPeriod == period, palette) {
                                scope.launch { state.setAuthorsHubPeriod(period) }
                            }
                        }
                    }
                }
                AuthorsHubTab.Search -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .background(palette.panel, RoundedCornerShape(12.dp))
                                .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (state.authorsHubQuery.isEmpty()) {
                                Text("Author name", color = palette.mut, fontSize = 15.sp)
                            }
                            BasicTextField(
                                value = state.authorsHubQuery,
                                onValueChange = state::editAuthorsHubQuery,
                                singleLine = true,
                                textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
                                cursorBrush = SolidColor(palette.act),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { scope.launch { state.submitAuthorsHubSearch() } },
                                ),
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search author name" },
                            )
                        }
                        Button(
                            onClick = { scope.launch { state.submitAuthorsHubSearch() } },
                            enabled = state.authorsHubQuery.isNotBlank() && !state.authorsHubLoading,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                            modifier = Modifier.heightIn(min = 52.dp),
                        ) { Text("Search") }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    ) {
                        genders.forEach { (code, label) ->
                            SelectableChip(label, state.authorsHubGender == code, palette) {
                                scope.launch { state.setAuthorsHubGender(code) }
                            }
                        }
                    }
                }
                AuthorsHubTab.New -> Unit
            }
            LiveStatusBanner(
                error = state.authorsHubError,
                challengeUrl = state.authorsHubChallengeUrl,
                palette = palette,
                onRetry = { scope.launch { state.reloadAuthorsHub() } },
                onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.reloadAuthorsHub() } },
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (state.authorsHubLoading && state.authorsHubItems.isEmpty()) {
            item {
                Text("Loading authors…", color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 18.dp))
            }
        } else if (state.authorsHubItems.isEmpty() && state.authorsHubError == null && state.authorsHubChallengeUrl == null) {
            item {
                Text(
                    when {
                        state.authorsHubTab == AuthorsHubTab.Search && state.authorsHubQuery.isBlank() ->
                            "Enter an author name to search Literotica authors."
                        else -> "No authors found."
                    },
                    color = palette.mut,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            }
        }
        items(
            state.authorsHubItems,
            key = { it.userId.takeIf { id -> id > 0 } ?: it.username.lowercase().hashCode() },
        ) { author ->
            AuthorDirectoryRow(author, palette) {
                scope.launch { state.openLiveAuthor(author.userId, author.username, from = Route.AuthorsHub) }
            }
        }
        if (state.authorsHubPage < state.authorsHubTotalPages) {
            item {
                OutlinedButton(
                    onClick = { scope.launch { state.loadMoreAuthorsHub() } },
                    enabled = !state.authorsHubLoading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (state.authorsHubLoading) "Loading…" else "More authors",
                        color = palette.act,
                        fontSize = 16.sp,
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Open author ${author.username}"
                }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(author.username, color = palette.ink, fontSize = 19.sp, fontFamily = FontFamily.Serif)
                val stats = buildList {
                    if (author.storiesCount > 0) add("${author.storiesCount} stories")
                    if (author.followersCount > 0) add("${author.followersCount} followers")
                }
                if (stats.isNotEmpty()) {
                    Text(stats.joinToString(" · "), color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (author.bio.isNotBlank()) {
                    Text(
                        author.bio,
                        color = palette.mut,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}
