package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.litapp.core.LivePeriod
import com.litapp.core.TagSort
import com.litapp.core.filterAndSortTags
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun TagsHubScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensityTokens.current
    val dark = LocalIsDarkTheme.current
    val filtered = remember(state.tagsHubTags, state.tagsHubQuery, state.tagsHubSort) {
        filterAndSortTags(state.tagsHubTags, state.tagsHubQuery, state.tagsHubSort)
    }
    val pairs = remember(filtered) { filtered.chunked(2) }
    val availablePeriods = LivePeriod.entries.filter { it in state.tagsHubAvailablePeriods }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = density.gutter),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Top Tags",
                        color = palette.ink,
                        style = AppType.screenTitle,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (filtered.isNotEmpty()) {
                        SectionKicker("${filtered.size} tags", palette)
                    }
                }
                Text(
                    "Tap a tag to search, or turn on Multi-select to combine.",
                    color = palette.mut,
                    style = AppType.supporting,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
                TonalField(
                    value = state.tagsHubQuery,
                    onValueChange = state::editTagsHubQuery,
                    placeholder = "Filter loaded tags…",
                    palette = palette,
                    leadingIcon = Icons.Filled.Search,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    a11yLabel = "Filter top tags",
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                if (availablePeriods.isNotEmpty()) {
                    SegmentedPeriodBar(
                        labels = availablePeriods.map { it.shortLabel() },
                        selectedIndex = availablePeriods.indexOf(state.tagsHubPeriod).coerceAtLeast(0),
                        palette = palette,
                        onSelect = { idx ->
                            scope.launch { state.setTagsHubPeriod(availablePeriods[idx]) }
                        },
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TagChip(
                        label = "Most used",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = state.tagsHubSort == TagSort.MostUsed,
                        role = Role.RadioButton,
                        a11yLabel = "Sort by most used",
                        onClick = { state.chooseTagsHubSort(TagSort.MostUsed) },
                    )
                    TagChip(
                        label = "A-Z",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = state.tagsHubSort == TagSort.Alphabetical,
                        role = Role.RadioButton,
                        a11yLabel = "Sort alphabetically",
                        onClick = { state.chooseTagsHubSort(TagSort.Alphabetical) },
                    )
                    TagChip(
                        label = "Multi-select",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = state.tagsHubMultiSelect,
                        role = Role.Checkbox,
                        a11yLabel = "Multi-select tags",
                        onClick = { state.toggleTagsHubMultiSelect() },
                    )
                }
                LiveStatusBanner(
                    error = state.tagsHubError,
                    challengeUrl = state.tagsHubChallengeUrl,
                    palette = palette,
                    onRetry = { scope.launch { state.loadTagsHub(state.tagsHubPeriod) } },
                    onVerifyInApp = { url -> state.openCloudflareVerify(url) { state.loadTagsHub(state.tagsHubPeriod) } },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            if (state.tagsHubLoading && filtered.isEmpty()) {
                item {
                    Text(
                        "Loading top tags…",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier
                            .padding(vertical = 18.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            } else if (filtered.isEmpty() && state.tagsHubError == null && state.tagsHubChallengeUrl == null) {
                item {
                    EmptyStateIllustration(
                        icon = LitIcons.Hash,
                        title = "No matching tags",
                        body = if (state.tagsHubQuery.isNotBlank()) {
                            "No loaded tags match \"${state.tagsHubQuery.trim()}\"."
                        } else {
                            "No tags available for this period."
                        },
                        palette = palette,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            itemsIndexed(pairs, key = { idx, pair -> pair.firstOrNull()?.tag ?: "row-$idx" }) { rowIdx, pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(density.gridGap),
                ) {
                    pair.forEachIndexed { colIdx, tag ->
                        val flatIdx = rowIdx * 2 + colIdx
                        val selected = state.tagsHubMultiSelect && tag.tag in state.tagsHubSelectedTags
                        val tone = if (selected) {
                            ChickletPalettes.selectedTag(dark)
                        } else {
                            ChickletPalettes.normalTag(dark)
                        }
                        val a11y = tagsHubTagA11yLabel(
                            tag = tag.tag,
                            count = tag.count,
                            multiSelect = state.tagsHubMultiSelect,
                        )
                        TagChicklet(
                            label = tag.tag,
                            tone = tone,
                            count = tag.count.takeIf { it > 0 },
                            countHot = !selected && state.tagsHubSort == TagSort.MostUsed && flatIdx < 2,
                            bordered = !selected,
                            fillWidth = true,
                            leadingHash = true,
                            a11yLabel = a11y,
                            onClick = {
                                if (state.tagsHubMultiSelect) {
                                    state.toggleTagSelection(tag.tag)
                                } else {
                                    state.openSearchFromTags(setOf(tag.tag), Route.TagsHub)
                                }
                            },
                            modifier = Modifier.weight(1f).then(
                                if (state.tagsHubMultiSelect) {
                                    Modifier.semantics { this.selected = selected }
                                } else {
                                    Modifier
                                },
                            ),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        if (state.tagsHubMultiSelect && state.tagsHubSelectedTags.isNotEmpty()) {
            val count = state.tagsHubSelectedTags.size
            StickyActionBar(
                palette = palette,
                secondaryLabel = "Clear",
                onSecondary = { state.clearSelectedTags() },
                primaryLabel = "Search $count ${if (count == 1) "tag" else "tags"}",
                onPrimary = { state.openSearchFromTags(state.tagsHubSelectedTags, Route.TagsHub) },
            )
        }
    }
}

/**
 * TalkBack copy for a tag tile: multi-select tiles report the label and count
 * (selection comes from semantics), single-tap tiles report the navigation action.
 */
internal fun tagsHubTagA11yLabel(tag: String, count: Int, multiSelect: Boolean): String =
    if (multiSelect) {
        "$tag${if (count > 0) ", $count stories" else ""}"
    } else {
        "Search stories tagged $tag"
    }
