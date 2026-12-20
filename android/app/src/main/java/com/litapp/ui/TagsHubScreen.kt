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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LivePeriod
import com.litapp.core.LiveTag
import com.litapp.core.TagSort
import com.litapp.core.filterAndSortTags
import kotlinx.coroutines.launch

@Composable
internal fun TagsHubScreen(
    state: AppState,
    palette: Palette,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val filtered = filterAndSortTags(state.tagsHubTags, state.tagsHubQuery, state.tagsHubSort)
    val availablePeriods = LivePeriod.entries.filter { it in state.tagsHubAvailablePeriods }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Text(
                    "Top Tags",
                    color = palette.ink,
                    fontSize = 36.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .background(palette.panel, RoundedCornerShape(12.dp))
                        .border(1.dp, palette.rule, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.tagsHubQuery.isEmpty()) {
                        Text("Filter loaded tags", color = palette.mut, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = state.tagsHubQuery,
                        onValueChange = state::editTagsHubQuery,
                        singleLine = true,
                        textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(palette.act),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Filter top tags" },
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                ) {
                    availablePeriods.forEach { period ->
                        SelectableChip(period.label, state.tagsHubPeriod == period, palette) {
                            scope.launch { state.setTagsHubPeriod(period) }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 8.dp),
                ) {
                    SelectableChip("Most used", state.tagsHubSort == TagSort.MostUsed, palette) {
                        state.chooseTagsHubSort(TagSort.MostUsed)
                    }
                    SelectableChip("A–Z", state.tagsHubSort == TagSort.Alphabetical, palette) {
                        state.chooseTagsHubSort(TagSort.Alphabetical)
                    }
                    SelectableChip("Select multiple", state.tagsHubMultiSelect, palette) {
                        state.toggleTagsHubMultiSelect()
                    }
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
                        fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                }
            } else if (filtered.isEmpty() && state.tagsHubError == null && state.tagsHubChallengeUrl == null) {
                item {
                    Text(
                        if (state.tagsHubQuery.isNotBlank()) {
                            "No loaded tags match \"${state.tagsHubQuery.trim()}\"."
                        } else {
                            "No tags available for this period."
                        },
                        color = palette.mut,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                }
            }
            items(filtered, key = { it.id.takeIf { id -> id > 0 } ?: it.tag.hashCode() }) { tag ->
                TagHubRow(
                    tag = tag,
                    multiSelect = state.tagsHubMultiSelect,
                    selected = tag.tag in state.tagsHubSelectedTags,
                    palette = palette,
                    onClick = {
                        if (state.tagsHubMultiSelect) {
                            state.toggleTagSelection(tag.tag)
                        } else {
                            state.openSearchFromTags(setOf(tag.tag), Route.TagsHub)
                        }
                    },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        if (state.tagsHubMultiSelect && state.tagsHubSelectedTags.isNotEmpty()) {
            Button(
                onClick = { state.openSearchFromTags(state.tagsHubSelectedTags, Route.TagsHub) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).heightIn(min = 52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
            ) {
                Text(
                    "Search ${state.tagsHubSelectedTags.size} selected ${if (state.tagsHubSelectedTags.size == 1) "tag" else "tags"}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun TagHubRow(
    tag: LiveTag,
    multiSelect: Boolean,
    selected: Boolean,
    palette: Palette,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) {
                    contentDescription = if (multiSelect) {
                        "${tag.tag}, ${if (selected) "selected" else "not selected"}"
                    } else {
                        "Search stories tagged ${tag.tag}"
                    }
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (multiSelect) {
                    Checkbox(checked = selected, onCheckedChange = null)
                }
                Column(modifier = Modifier.padding(start = if (multiSelect) 8.dp else 0.dp)) {
                    Text(tag.tag, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    if (tag.count > 0) {
                        Text("${tag.count} stories", color = palette.mut, fontSize = 13.sp)
                    }
                }
            }
            if (!multiSelect) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}
