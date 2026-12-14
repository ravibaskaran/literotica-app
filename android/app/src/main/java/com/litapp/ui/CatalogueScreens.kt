package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiveCategory
import com.litapp.core.LiveFeedOrder
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveTag
import com.litapp.data.BrowseCategory
import com.litapp.data.BrowseTag
import com.litapp.data.CategoryFeedOrder
import com.litapp.data.CategoryFeedPage
import com.litapp.data.Work

@Composable
fun CategoriesScreen(
    categories: List<BrowseCategory>,
    onSearchStories: () -> Unit,
    onOpenCategory: (BrowseCategory) -> Unit,
    palette: Palette,
    listState: LazyListState = rememberLazyListState(),
    popularTags: List<LiveTag> = emptyList(),
    onOpenPopularTag: ((String) -> Unit)? = null,
    browseError: String? = null,
    browseChallengeUrl: String? = null,
    onRetryBrowse: (() -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text("Categories", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif)
            OutlinedButton(
                onClick = onSearchStories,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
                shape = RoundedCornerShape(10.dp),
            ) { Text("Search stories", color = palette.act) }
            if (browseError != null || browseChallengeUrl != null) {
                LiveStatusBanner(
                    error = browseError,
                    challengeUrl = browseChallengeUrl,
                    palette = palette,
                    onRetry = onRetryBrowse,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (popularTags.isNotEmpty() && onOpenPopularTag != null) {
                Text(
                    "Popular tags",
                    color = palette.ink,
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    popularTags.take(20).forEach { tag ->
                        SelectedTagChip(tag.tag, palette) { onOpenPopularTag(tag.tag) }
                    }
                }
            }
            Text("Browse A–Z", color = palette.ink, fontSize = 25.sp, fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
        }
        items(categories, key = { it.id }) { category ->
            CatalogueCategoryRow(category, palette, onOpenCategory)
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
internal fun LiveCategoryFeedScreen(
    category: LiveCategory,
    items: List<LiveSubmission>,
    order: LiveFeedOrder,
    loading: Boolean,
    hasMore: Boolean,
    error: String?,
    challengeUrl: String?,
    readerLoading: Boolean,
    readerError: String?,
    readerChallengeUrl: String?,
    onOrderChange: (LiveFeedOrder) -> Unit,
    onMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenSubmission: (LiveSubmission) -> Unit,
    onDismissReaderError: () -> Unit,
    palette: Palette,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text(
                category.name,
                color = palette.ink,
                fontSize = 36.sp,
                fontFamily = FontFamily.Serif,
                modifier = Modifier.padding(top = 8.dp, bottom = 14.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            ) {
                LiveFeedOrder.entries.forEach { candidate ->
                    SelectableChip(candidate.liveLabel(), order == candidate, palette) { onOrderChange(candidate) }
                }
            }
            LiveStoryLoadingNotice(
                loading = readerLoading,
                error = readerError,
                challengeUrl = readerChallengeUrl,
                palette = palette,
                onDismiss = onDismissReaderError,
            )
            LiveStatusBanner(
                error = error,
                challengeUrl = challengeUrl,
                palette = palette,
                onRetry = onRetry,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (loading && items.isEmpty()) {
            item { Text("Loading stories…", color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 20.dp)) }
        } else if (items.isEmpty() && error == null && challengeUrl == null) {
            item { Text("No stories found in this feed.", color = palette.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 20.dp)) }
        }
        items(items, key = { it.workId }) { sub ->
            LiveSubmissionRow(sub, palette) { onOpenSubmission(sub) }
        }
        if (hasMore) {
            item {
                OutlinedButton(
                    onClick = onMore,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                    Text(
                        if (loading) "Loading…" else "More stories",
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

private fun LiveFeedOrder.liveLabel(): String = when (this) {
    LiveFeedOrder.Top -> "Top"
    LiveFeedOrder.New -> "New"
    LiveFeedOrder.Random -> "Random"
}

@Composable
fun CategoryFeedScreen(
    category: BrowseCategory,
    page: CategoryFeedPage,
    order: CategoryFeedOrder,
    onOrderChange: (CategoryFeedOrder) -> Unit,
    onMore: () -> Unit,
    onOpenWork: (Work) -> Unit,
    palette: Palette,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text(category.label, color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                CategoryFeedOrder.entries.forEach { candidate ->
                    SelectableChip(candidate.label(), order == candidate, palette) { onOrderChange(candidate) }
                }
            }
        }
        items(page.works, key = { it.id }) { work ->
            CatalogueWorkRow(work, palette, onOpenWork)
        }
        if (page.works.isEmpty()) item {
            Text(
                when (order) {
                    CategoryFeedOrder.New -> "No sample stories in this category."
                    CategoryFeedOrder.Popular -> "Popularity data unavailable."
                    CategoryFeedOrder.AwardWinners -> "Award data unavailable."
                },
                color = palette.mut,
                fontSize = 15.sp,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        }
        if (page.next != null) item {
            OutlinedButton(
                onClick = onMore,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(top = 10.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act)
                Text("More stories", color = palette.act, fontSize = 17.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
fun TagsScreen(
    tags: List<BrowseTag>,
    selectedTagIds: List<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onClear: () -> Unit,
    onCommit: () -> Unit,
    palette: Palette,
) {
    val selected = tags.filter { it.id in selectedTagIds }
    val visibleTags = tags.filter { it.label.contains(query.trim(), ignoreCase = true) || it.group.contains(query.trim(), ignoreCase = true) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Text("Browse tags", color = palette.ink, fontSize = 36.sp, fontFamily = FontFamily.Serif)
            CatalogueSearchField("Find a tag", query, onQueryChange, palette)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Selected", color = palette.ink, fontSize = 25.sp, fontFamily = FontFamily.Serif)
                Text("Clear", color = palette.act, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onClear).padding(horizontal = 8.dp, vertical = 12.dp)
                        .semantics { contentDescription = "Clear selected tags" })
            }
            if (selectedTagIds.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    selected.forEach { tag -> SelectedTagChip(tag.label, palette) { onToggleTag(tag.id) } }
                }
            } else {
                Text("No tags selected. Add one below before showing matching stories.", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
            }
            Text("Related tags", color = palette.ink, fontSize = 25.sp, fontFamily = FontFamily.Serif, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
        }
        items(visibleTags.filterNot { it.id in selectedTagIds }, key = { it.id }) { tag ->
            CatalogueTagRow(tag, palette, onToggleTag)
        }
        if (visibleTags.none { it.id !in selectedTagIds }) item {
            Text("No matching tags", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
        }
        item {
            Button(
                onClick = onCommit,
                enabled = selectedTagIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 8.dp, bottom = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null)
                Text("Show matching stories", fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 8.dp))
            }
            Text("Synthetic fixture tags · not live site tags", color = palette.mut, fontSize = 12.sp, modifier = Modifier.padding(bottom = 18.dp))
        }
    }
}

@Composable
private fun CatalogueSearchField(placeholder: String, value: String, onValueChange: (String) -> Unit, palette: Palette) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            .background(palette.panel, RoundedCornerShape(14.dp))
            .border(1.dp, palette.rule, RoundedCornerShape(14.dp))
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = palette.act)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = palette.ink, fontSize = 16.sp),
            cursorBrush = SolidColor(palette.act),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
            modifier = Modifier.weight(1f).padding(start = 12.dp).semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, color = palette.mut, fontSize = 16.sp)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun CatalogueCategoryRow(category: BrowseCategory, palette: Palette, onOpen: (BrowseCategory) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpen(category) }
                .semantics(mergeDescendants = true) { contentDescription = "Open ${category.label} category" }
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(category.label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun CatalogueWorkRow(work: Work, palette: Palette, onOpen: (Work) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp).clickable { onOpen(work) }
                .semantics(mergeDescendants = true) { contentDescription = "${work.title}, fictional fixture author ${work.author}, open work" }
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Jacket(work.coverKey, work.title, work.category, palette.bg, Modifier.width(44.dp).height(60.dp), cornerRadius = 2.dp)
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                Text(work.title, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
                Text("${work.author} · ${work.contentType}", color = palette.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp))
            }
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.act)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun CatalogueTagRow(tag: BrowseTag, palette: Palette, onToggle: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onToggle(tag.id) }
                .semantics(mergeDescendants = true) { contentDescription = "Add ${tag.label}, ${tag.group}" }
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(tag.label, color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(tag.group, color = palette.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(Icons.Filled.Add, contentDescription = null, tint = palette.act, modifier = Modifier.size(24.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
    }
}

@Composable
private fun SelectableChip(label: String, selected: Boolean, palette: Palette, onClick: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 48.dp).border(1.dp, if (selected) palette.act else palette.rule, RoundedCornerShape(24.dp))
            .background(if (selected) palette.soft else Color.Transparent, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp)
            .semantics { contentDescription = "$label${if (selected) ", selected" else ""}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = palette.act, modifier = Modifier.size(16.dp))
        Text(label, color = if (selected) palette.act else palette.ink, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(start = if (selected) 3.dp else 0.dp))
    }
}

@Composable
private fun SelectedTagChip(label: String, palette: Palette, onRemove: () -> Unit) {
    Text(
        label,
        color = palette.act,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.heightIn(min = 48.dp).border(1.dp, palette.act, RoundedCornerShape(24.dp))
            .background(palette.soft, RoundedCornerShape(24.dp)).clickable(onClick = onRemove)
            .padding(horizontal = 13.dp, vertical = 10.dp).semantics { contentDescription = "Remove selected tag $label" },
    )
}

private fun CategoryFeedOrder.label(): String = when (this) {
    CategoryFeedOrder.New -> "New"
    CategoryFeedOrder.Popular -> "Popular"
    CategoryFeedOrder.AwardWinners -> "Award winners"
}
