package com.litapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LITXDB_MAX_TAG_GROUPS
import com.litapp.core.SearchEnginePreferenceOption
import com.litapp.core.litxdbExposedRatingThresholds
import com.litapp.core.litxdbSupportedSorts
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.LitXdbSort
import com.litapp.data.LitXdbTagGroup
import com.litapp.data.LitXdbTagLogic
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.litxdb.LITXDB_DISCLOSURE_TEXT
import com.litapp.litxdb.LitXdbTermsStatus
import com.litapp.litxdb.LitxdbDisabledReason

// Pure UI policy shared by Search, Filters, Saved searches and JVM tests.

internal const val SEARCH_ENGINE_PRECEDENCE_COPY =
    "Default engine: Literotica / LitXDB / Remember last used"

internal fun searchEngineLabel(engine: SearchEngine): String = when (engine) {
    SearchEngine.Literotica -> "Literotica"
    SearchEngine.LitXdb -> "LitXDB"
}

internal fun searchEnginePreferenceChoiceLabel(option: SearchEnginePreferenceOption): String = when (option) {
    SearchEnginePreferenceOption.OfficialDefault -> "Literotica"
    SearchEnginePreferenceOption.LitxdbDefault -> "LitXDB"
    SearchEnginePreferenceOption.RememberLastUsed -> "Remember last used"
}

/** Effective official live-sort value: explicit liveSort wins, otherwise spec.sort fallback. */
internal fun effectiveOfficialLiveSortValue(filters: SearchFilters, sort: SearchSort): String =
    filters.liveSort?.trim()?.takeIf { it.isNotEmpty() }
        ?: when (sort) {
            SearchSort.Title -> "relevant"
            SearchSort.WordCount -> "vote desc"
        }

internal fun liveSortLabel(value: String?): String = when (value?.trim()?.lowercase()) {
    "date desc" -> "Newest"
    "date asc" -> "Oldest"
    "vote desc" -> "Votes (high)"
    "vote asc" -> "Votes (low)"
    "comments desc" -> "Comments"
    "comments asc" -> "Comments (low)"
    else -> "Relevance"
}

internal fun effectiveSearchSortLabel(
    filters: SearchFilters,
    sort: SearchSort,
    engine: SearchEngine = SearchEngine.Literotica,
    litxdb: LitXdbSearchOptions = LitXdbSearchOptions(),
): String = when (engine) {
    SearchEngine.Literotica -> liveSortLabel(effectiveOfficialLiveSortValue(filters, sort))
    SearchEngine.LitXdb -> litxdb.sort.label
}

internal sealed interface LitxdbWordBoundInput {
    data class Parsed(val value: Int?) : LitxdbWordBoundInput
    data object Invalid : LitxdbWordBoundInput
}

/** Empty means unset (null); zero and negatives stay numbers so policy validation rejects them. */
internal fun parseLitxdbWordBoundInput(text: String): LitxdbWordBoundInput {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return LitxdbWordBoundInput.Parsed(null)
    val parsed = trimmed.toIntOrNull() ?: return LitxdbWordBoundInput.Invalid
    return LitxdbWordBoundInput.Parsed(parsed)
}

internal data class LitxdbOptionEdit(
    val options: LitXdbSearchOptions,
    val changed: Boolean,
    val message: String? = null,
)

private fun sameTag(left: String, right: String): Boolean =
    left.trim().equals(right.trim(), ignoreCase = true)

internal fun litxdbAddCategory(options: LitXdbSearchOptions, rawCategory: String): LitxdbOptionEdit {
    val category = rawCategory.trim()
    if (category.isEmpty()) return LitxdbOptionEdit(options, changed = false, message = "Enter a category.")
    if (options.categories.any { sameTag(it, category) }) {
        return LitxdbOptionEdit(options, changed = false, message = "That category is already selected.")
    }
    return LitxdbOptionEdit(options.copy(categories = options.categories + category), changed = true)
}

internal fun litxdbToggleCategory(options: LitXdbSearchOptions, rawCategory: String): LitxdbOptionEdit {
    val category = rawCategory.trim()
    if (category.isEmpty()) return LitxdbOptionEdit(options, changed = false, message = "Enter a category.")
    val existing = options.categories.firstOrNull { sameTag(it, category) }
    return if (existing != null) {
        LitxdbOptionEdit(options.copy(categories = options.categories - existing), changed = true)
    } else {
        LitxdbOptionEdit(options.copy(categories = options.categories + category), changed = true)
    }
}

internal fun litxdbAddTagGroup(options: LitXdbSearchOptions): LitxdbOptionEdit {
    if (options.tagGroups.size >= LITXDB_MAX_TAG_GROUPS) {
        return LitxdbOptionEdit(
            options,
            changed = false,
            message = "Use at most $LITXDB_MAX_TAG_GROUPS tag groups.",
        )
    }
    return LitxdbOptionEdit(options.copy(tagGroups = options.tagGroups + LitXdbTagGroup()), changed = true)
}

internal fun litxdbRemoveTagGroup(options: LitXdbSearchOptions, groupIndex: Int): LitXdbSearchOptions =
    if (groupIndex in options.tagGroups.indices) {
        options.copy(tagGroups = options.tagGroups.filterIndexed { index, _ -> index != groupIndex })
    } else {
        options
    }

internal fun litxdbAddTagToGroup(
    options: LitXdbSearchOptions,
    groupIndex: Int,
    rawTag: String,
): LitxdbOptionEdit {
    val group = options.tagGroups.getOrNull(groupIndex)
        ?: return LitxdbOptionEdit(options, changed = false, message = "Tag group not found.")
    val tag = rawTag.trim()
    if (tag.isEmpty()) return LitxdbOptionEdit(options, changed = false, message = "Enter a tag.")
    if (group.tags.any { sameTag(it, tag) }) {
        return LitxdbOptionEdit(options, changed = false, message = "That tag is already in this group.")
    }
    if (options.tagGroups.withIndex().any { (index, other) ->
            index != groupIndex && other.tags.any { sameTag(it, tag) }
        }
    ) {
        return LitxdbOptionEdit(options, changed = false, message = "A tag can appear in only one group.")
    }
    if (options.excludedTags.any { sameTag(it, tag) }) {
        return LitxdbOptionEdit(options, changed = false, message = "A tag cannot be both included and excluded.")
    }
    val updatedGroups = options.tagGroups.toMutableList().also { list ->
        list[groupIndex] = group.copy(tags = group.tags + tag)
    }
    return LitxdbOptionEdit(options.copy(tagGroups = updatedGroups), changed = true)
}

internal fun litxdbToggleTagInGroup(
    options: LitXdbSearchOptions,
    groupIndex: Int,
    rawTag: String,
): LitxdbOptionEdit {
    val group = options.tagGroups.getOrNull(groupIndex)
        ?: return LitxdbOptionEdit(options, changed = false, message = "Tag group not found.")
    val tag = rawTag.trim()
    if (tag.isEmpty()) return LitxdbOptionEdit(options, changed = false, message = "Enter a tag.")
    val existing = group.tags.firstOrNull { sameTag(it, tag) }
    if (existing != null) {
        val updatedGroups = options.tagGroups.toMutableList().also { list ->
            list[groupIndex] = group.copy(tags = group.tags - existing)
        }
        return LitxdbOptionEdit(options.copy(tagGroups = updatedGroups), changed = true)
    }
    return litxdbAddTagToGroup(options, groupIndex, tag)
}

internal fun litxdbAddExcludedTag(options: LitXdbSearchOptions, rawTag: String): LitxdbOptionEdit {
    val tag = rawTag.trim()
    if (tag.isEmpty()) return LitxdbOptionEdit(options, changed = false, message = "Enter a tag.")
    if (options.excludedTags.any { sameTag(it, tag) }) {
        return LitxdbOptionEdit(options, changed = false, message = "That tag is already excluded.")
    }
    if (options.tagGroups.any { group -> group.tags.any { sameTag(it, tag) } }) {
        return LitxdbOptionEdit(options, changed = false, message = "A tag cannot be both included and excluded.")
    }
    return LitxdbOptionEdit(options.copy(excludedTags = options.excludedTags + tag), changed = true)
}

internal fun litxdbToggleExcludedTag(options: LitXdbSearchOptions, rawTag: String): LitxdbOptionEdit {
    val tag = rawTag.trim()
    if (tag.isEmpty()) return LitxdbOptionEdit(options, changed = false, message = "Enter a tag.")
    val existing = options.excludedTags.firstOrNull { sameTag(it, tag) }
    if (existing != null) {
        return LitxdbOptionEdit(options.copy(excludedTags = options.excludedTags - existing), changed = true)
    }
    return litxdbAddExcludedTag(options, tag)
}

internal data class LitxdbFilterChip(
    val label: String,
    val updated: LitXdbSearchOptions,
)

internal fun litxdbActiveFilterChips(options: LitXdbSearchOptions): List<LitxdbFilterChip> = buildList {
    options.minRating?.let { rating ->
        add(LitxdbFilterChip("Rating: $rating+ stars", options.copy(minRating = null)))
    }
    options.minWords?.let { words ->
        add(LitxdbFilterChip("Min words: $words", options.copy(minWords = null)))
    }
    options.maxWords?.let { words ->
        add(LitxdbFilterChip("Max words: $words", options.copy(maxWords = null)))
    }
    if (options.includeSeries) {
        add(LitxdbFilterChip("Include series/chapter length", options.copy(includeSeries = false)))
    }
    if (options.sort != LitXdbSort.Rating) {
        add(LitxdbFilterChip("Sort: ${options.sort.label}", options.copy(sort = LitXdbSort.Rating)))
    }
    options.categories.sorted().forEach { category ->
        add(LitxdbFilterChip("Category: $category", options.copy(categories = options.categories - category)))
    }
    options.tagGroups.forEachIndexed { index, group ->
        add(
            LitxdbFilterChip(
                "Tags (${group.logic.label}): ${group.tags.sorted().joinToString(", ")}",
                options.copy(tagGroups = options.tagGroups.filterIndexed { i, _ -> i != index }),
            ),
        )
    }
    if (options.excludedTags.isNotEmpty()) {
        add(
            LitxdbFilterChip(
                "Excluded tags: ${options.excludedTags.sorted().joinToString(", ")}",
                options.copy(excludedTags = emptySet()),
            ),
        )
    }
}

internal fun litxdbSearchSummary(options: LitXdbSearchOptions, filters: SearchFilters, query: String = ""): String = buildList {
    if (query.isNotBlank()) add("Query: $query")
    add("Sort: ${options.sort.label}")
    litxdbActiveFilterChips(options).map { it.label }
        .filterNot { it.startsWith("Sort: ") }
        .forEach(::add)
    if (filters.hideRead) add("Hide read")
}.joinToString(" · ")

internal fun litxdbTermsStatusLabel(status: LitXdbTermsStatus): String = when (status) {
    LitXdbTermsStatus.CONFIRMED -> "Confirmed on this device"
    LitXdbTermsStatus.NEEDS_RECONFIRMATION -> "Updated notice needs confirmation"
    LitXdbTermsStatus.MISSING, LitXdbTermsStatus.DECLINED, LitXdbTermsStatus.INVALID -> "Not confirmed"
}

/** Only a missing confirmation is fixed by the terms dialog; every other block needs a different fix. */
internal fun shouldOpenLitxdbTermsPrompt(reason: LitxdbDisabledReason?): Boolean =
    reason == LitxdbDisabledReason.TermsRequired

@Composable
fun LitxdbTermsDialog(state: AppState, palette: Palette) {
    if (state.litxdbTermsPromptVisible) {
        var acknowledged by remember(state.litxdbTermsPromptVisible) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = state::dismissLitxdbTermsPrompt,
            title = {
                Text("LitXDB 18+ confirmation", color = palette.ink, style = AppType.storyTitle)
            },
            text = {
                Column {
                    Text(LITXDB_DISCLOSURE_TEXT, color = palette.mut, style = AppType.body)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TagChip(
                            label = "I confirm I'm 18 or older",
                            variant = TagChipVariant.Selectable,
                            palette = palette,
                            selected = acknowledged,
                            role = Role.Checkbox,
                            onClick = { acknowledged = !acknowledged },
                        )
                    }
                    state.litxdbTermsMessage?.let { message ->
                        Text(
                            message,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        AppButton(
                            label = "Retry",
                            onClick = { if (acknowledged) state.confirmLitxdbTerms() },
                            enabled = acknowledged,
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { state.confirmLitxdbTerms() },
                    enabled = acknowledged,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Confirm I'm 18 or older",
                        color = if (acknowledged) palette.act else palette.mut,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = state::dismissLitxdbTermsPrompt,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Not now", color = palette.mut, fontSize = 14.sp)
                }
            },
            containerColor = palette.panel,
            titleContentColor = palette.ink,
            textContentColor = palette.mut,
        )
    }
}

@Composable
internal fun LitxdbWithdrawConfirmDialog(
    palette: Palette,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Withdraw 18+ confirmation?", color = palette.ink, style = AppType.storyTitle)
        },
        text = {
            Text(
                "LitXDB will be turned off and searches will use Literotica. Your saved stories and Library are not deleted.",
                color = palette.mut,
                style = AppType.body,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Withdraw", color = palette.acc, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Cancel", color = palette.act, fontSize = 14.sp)
            }
        },
        containerColor = palette.panel,
        titleContentColor = palette.ink,
        textContentColor = palette.mut,
    )
}

private enum class LitxdbLookupTarget { Categories, GroupTags, ExcludedTags, Authors }

@Composable
private fun LitxdbInputActionRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    a11yLabel: String,
    actionLabel: String,
    actionDescription: String,
    palette: Palette,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TonalField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            palette = palette,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onAction() }),
            a11yLabel = a11yLabel,
            modifier = Modifier.weight(1f),
        )
        AppButton(
            label = actionLabel,
            onClick = onAction,
            palette = palette,
            style = AppButtonStyle.Secondary,
            modifier = Modifier.semantics { contentDescription = actionDescription },
        )
    }
}

@Composable
private fun LitxdbLookupFeedback(
    loading: Boolean,
    message: String?,
    palette: Palette,
    onRetry: (() -> Unit)?,
) {
    if (loading) {
        Text(
            "Loading…",
            color = palette.mut,
            style = AppType.supporting,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (!message.isNullOrBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                message,
                color = palette.acc,
                style = AppType.supporting,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (onRetry != null) {
                AppButton(
                    label = "Retry",
                    onClick = onRetry,
                    palette = palette,
                    style = AppButtonStyle.Text,
                )
            }
        }
    }
}

@Composable
fun LitxdbFiltersScreen(state: AppState, palette: Palette) {
    val density = LocalDensityTokens.current
    val draft = state.litxdbDraftOptions
    val ratingThreshold = litxdbExposedRatingThresholds.firstOrNull() ?: 4

    var showSavedSearches by remember { mutableStateOf(false) }
    var showWithdrawDialog by remember { mutableStateOf(false) }

    var categoryInput by remember { mutableStateOf("") }
    var categoryError by remember { mutableStateOf<String?>(null) }

    var minWordsInput by remember(draft.minWords) { mutableStateOf(draft.minWords?.toString().orEmpty()) }
    var maxWordsInput by remember(draft.maxWords) { mutableStateOf(draft.maxWords?.toString().orEmpty()) }
    var minWordsError by remember { mutableStateOf<String?>(null) }
    var maxWordsError by remember { mutableStateOf<String?>(null) }
    var localApplyError by remember { mutableStateOf<String?>(null) }

    val groupTagInputs = remember { mutableStateMapOf<Int, String>() }
    val groupPrefixInputs = remember { mutableStateMapOf<Int, String>() }
    val groupErrors = remember { mutableStateMapOf<Int, String>() }

    var excludedInput by remember { mutableStateOf("") }
    var excludedPrefixInput by remember { mutableStateOf("") }
    var excludedError by remember { mutableStateOf<String?>(null) }

    var authorPrefixInput by remember { mutableStateOf("") }

    var activeLookup by remember { mutableStateOf<LitxdbLookupTarget?>(null) }
    var tagLookupGroup by remember { mutableStateOf<Int?>(null) }
    var lastGroupTagPrefix by remember { mutableStateOf("") }
    var lastExcludedTagPrefix by remember { mutableStateOf("") }
    var lastAuthorPrefix by remember { mutableStateOf("") }

    LaunchedEffect(draft.tagGroups.size) {
        val size = draft.tagGroups.size
        groupTagInputs.keys.filter { it >= size }.forEach { groupTagInputs.remove(it) }
        groupPrefixInputs.keys.filter { it >= size }.forEach { groupPrefixInputs.remove(it) }
        groupErrors.keys.filter { it >= size }.forEach { groupErrors.remove(it) }
        val group = tagLookupGroup
        if (group != null && group >= size) {
            tagLookupGroup = null
            if (activeLookup == LitxdbLookupTarget.GroupTags) activeLookup = null
        }
    }

    fun edit(transform: (LitXdbSearchOptions) -> LitXdbSearchOptions) {
        localApplyError = null
        state.editLitxdbOptions(transform(state.litxdbDraftOptions))
    }

    fun shiftIndexed(map: MutableMap<Int, String>, removedIndex: Int, oldSize: Int) {
        val shifted = map.entries
            .filter { it.key != removedIndex && it.key < oldSize }
            .associate { (key, value) -> (if (key > removedIndex) key - 1 else key) to value }
        map.clear()
        map.putAll(shifted)
    }

    fun removeGroup(index: Int) {
        val oldOptions = state.litxdbDraftOptions
        val oldSize = oldOptions.tagGroups.size
        edit { it.copy(tagGroups = it.tagGroups.filterIndexed { i, _ -> i != index }) }
        shiftIndexed(groupTagInputs, index, oldSize)
        shiftIndexed(groupPrefixInputs, index, oldSize)
        shiftIndexed(groupErrors, index, oldSize)
        val group = tagLookupGroup
        if (group == index) {
            tagLookupGroup = null
            if (activeLookup == LitxdbLookupTarget.GroupTags) activeLookup = null
        } else if (group != null && group > index) {
            tagLookupGroup = group - 1
        }
    }

    fun resetDraft() {
        state.resetSearchFilters()
        categoryInput = ""
        categoryError = null
        minWordsInput = ""
        maxWordsInput = ""
        minWordsError = null
        maxWordsError = null
        localApplyError = null
        groupTagInputs.clear()
        groupPrefixInputs.clear()
        groupErrors.clear()
        excludedInput = ""
        excludedPrefixInput = ""
        excludedError = null
        authorPrefixInput = ""
        activeLookup = null
        tagLookupGroup = null
        lastGroupTagPrefix = ""
        lastExcludedTagPrefix = ""
        lastAuthorPrefix = ""
    }

    fun applyDraft() {
        val minParsed = parseLitxdbWordBoundInput(minWordsInput)
        val maxParsed = parseLitxdbWordBoundInput(maxWordsInput)
        minWordsError = (minParsed as? LitxdbWordBoundInput.Invalid)?.let { "Enter a whole number or leave blank." }
        maxWordsError = (maxParsed as? LitxdbWordBoundInput.Invalid)?.let { "Enter a whole number or leave blank." }
        if (minWordsError != null || maxWordsError != null) {
            localApplyError = minWordsError ?: maxWordsError
            return
        }
        val minValue = (minParsed as LitxdbWordBoundInput.Parsed).value
        val maxValue = (maxParsed as LitxdbWordBoundInput.Parsed).value
        if (minValue != null && maxValue != null && minValue > maxValue) {
            maxWordsError = "Maximum words must be at least the minimum."
            localApplyError = maxWordsError
            return
        }
        localApplyError = null
        state.editLitxdbOptions(state.litxdbDraftOptions.copy(minWords = minValue, maxWords = maxValue))
        state.applyLitxdbOptions()
    }

    val topError = state.litxdbDraftError ?: localApplyError

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = density.gutter),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Advanced Search",
                            color = palette.ink,
                            style = AppType.screenTitle,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        Text(
                            searchEngineLabel(state.searchEngine),
                            color = palette.acc,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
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
                    topError?.let { error ->
                        Text(
                            error,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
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
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    TagChip(
                        label = "Hide read",
                        variant = TagChipVariant.Selectable,
                        palette = palette,
                        selected = state.searchDraftFilters.hideRead,
                        role = Role.Checkbox,
                        a11yLabel = "Hide read stories from loaded results",
                        onClick = {
                            state.editSearchFilters(
                                state.searchDraftFilters.copy(hideRead = !state.searchDraftFilters.hideRead),
                            )
                        },
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    Text(
                        "Hide read applies to loaded results only.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )

                    SectionHeading("Sort", palette, modifier = Modifier.padding(bottom = 4.dp))
                    ChoiceFlowRow(
                        selectableGroup = true,
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        litxdbSupportedSorts.forEach { sort ->
                            TagChip(
                                label = sort.label,
                                variant = TagChipVariant.Selectable,
                                palette = palette,
                                selected = draft.sort == sort,
                                role = Role.RadioButton,
                                a11yLabel = "Sort by ${sort.label}",
                                onClick = { edit { it.copy(sort = sort) } },
                            )
                        }
                    }

                    SectionHeading("Minimum rating", palette, modifier = Modifier.padding(bottom = 4.dp))
                    ChoiceFlowRow(
                        selectableGroup = true,
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        TagChip(
                            label = "Any",
                            variant = TagChipVariant.Selectable,
                            palette = palette,
                            selected = draft.minRating == null,
                            role = Role.RadioButton,
                            a11yLabel = "Any rating",
                            onClick = { edit { it.copy(minRating = null) } },
                        )
                        TagChip(
                            label = "$ratingThreshold+ stars",
                            variant = TagChipVariant.Selectable,
                            palette = palette,
                            selected = draft.minRating == ratingThreshold,
                            role = Role.RadioButton,
                            a11yLabel = "Minimum rating $ratingThreshold stars",
                            onClick = { edit { it.copy(minRating = ratingThreshold) } },
                        )
                    }
                    draft.minRating?.takeIf { it != ratingThreshold }?.let { unlisted ->
                        Text(
                            "This search uses a rating threshold ($unlisted) that isn't offered here. Choose Any or $ratingThreshold+ stars.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }

                    SectionHeading("Word count", palette, modifier = Modifier.padding(bottom = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FieldLabel("Minimum words", palette, modifier = Modifier.padding(bottom = 4.dp))
                            TonalField(
                                value = minWordsInput,
                                onValueChange = { input ->
                                    minWordsInput = input
                                    when (val parsed = parseLitxdbWordBoundInput(input)) {
                                        is LitxdbWordBoundInput.Parsed -> {
                                            minWordsError = null
                                            edit { it.copy(minWords = parsed.value) }
                                        }
                                        LitxdbWordBoundInput.Invalid -> {
                                            minWordsError = "Enter a whole number or leave blank."
                                            localApplyError = null
                                        }
                                    }
                                },
                                placeholder = "No minimum",
                                palette = palette,
                                a11yLabel = "Minimum words",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            FieldLabel("Maximum words", palette, modifier = Modifier.padding(bottom = 4.dp))
                            TonalField(
                                value = maxWordsInput,
                                onValueChange = { input ->
                                    maxWordsInput = input
                                    when (val parsed = parseLitxdbWordBoundInput(input)) {
                                        is LitxdbWordBoundInput.Parsed -> {
                                            maxWordsError = null
                                            edit { it.copy(maxWords = parsed.value) }
                                        }
                                        LitxdbWordBoundInput.Invalid -> {
                                            maxWordsError = "Enter a whole number or leave blank."
                                            localApplyError = null
                                        }
                                    }
                                },
                                placeholder = "No maximum",
                                palette = palette,
                                a11yLabel = "Maximum words",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            )
                        }
                    }
                    minWordsError?.let { error ->
                        Text(
                            error,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    maxWordsError?.let { error ->
                        Text(
                            error,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                        TagChip(
                            label = "Include combined series/chapter length",
                            variant = TagChipVariant.Selectable,
                            palette = palette,
                            selected = draft.includeSeries,
                            role = Role.Checkbox,
                            a11yLabel = "Include combined series or chapter length",
                            onClick = { edit { it.copy(includeSeries = !it.includeSeries) } },
                        )
                    }
                    Text(
                        "Empty word fields are unset. Zero or negative values are rejected when you apply.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )

                    SectionHeading("Categories", palette, modifier = Modifier.padding(bottom = 4.dp))
                    LitxdbInputActionRow(
                        value = categoryInput,
                        onValueChange = {
                            categoryInput = it
                            categoryError = null
                        },
                        placeholder = "Add category",
                        a11yLabel = "Add a category",
                        actionLabel = "Add",
                        actionDescription = "Add category",
                        palette = palette,
                        onAction = {
                            val result = litxdbAddCategory(state.litxdbDraftOptions, categoryInput)
                            if (result.changed) {
                                state.editLitxdbOptions(result.options)
                                categoryInput = ""
                                categoryError = null
                                localApplyError = null
                            } else {
                                categoryError = result.message
                            }
                        },
                    )
                    categoryError?.let { error ->
                        Text(
                            error,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    if (draft.categories.isNotEmpty()) {
                        FieldLabel(
                            "Selected categories",
                            palette,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                        ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                            draft.categories.sorted().forEach { category ->
                                TagChip(
                                    label = category,
                                    variant = TagChipVariant.Removable,
                                    palette = palette,
                                    onRemove = {
                                        edit { it.copy(categories = it.categories - category) }
                                    },
                                    a11yLabel = "Remove category $category",
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppButton(
                            label = "Load categories",
                            onClick = {
                                activeLookup = LitxdbLookupTarget.Categories
                                state.loadLitxdbCategories()
                            },
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                            modifier = Modifier.semantics {
                                contentDescription = "Load categories from LitXDB. No prefix is sent."
                            },
                        )
                        Text(
                            "Loads LitXDB's category list. No prefix is sent.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (activeLookup == LitxdbLookupTarget.Categories) {
                        LitxdbLookupFeedback(
                            loading = state.litxdbLookupLoading,
                            message = state.litxdbLookupMessage,
                            palette = palette,
                            onRetry = { state.loadLitxdbCategories() },
                        )
                        if (!state.litxdbLookupLoading &&
                            state.litxdbLookupMessage == null &&
                            state.litxdbCategories.isEmpty()
                        ) {
                            Text(
                                "No categories returned.",
                                color = palette.mut,
                                style = AppType.supporting,
                            )
                        }
                    }
                    if (state.litxdbCategories.isNotEmpty()) {
                        FieldLabel(
                            "Categories from LitXDB (counts are hints)",
                            palette,
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                        )
                        ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                            state.litxdbCategories.forEach { suggestion ->
                                val selected = draft.categories.any { sameTag(it, suggestion.name) }
                                TagChip(
                                    label = suggestion.name,
                                    variant = TagChipVariant.Selectable,
                                    palette = palette,
                                    selected = selected,
                                    count = suggestion.count,
                                    role = Role.Checkbox,
                                    a11yLabel = "Category ${suggestion.name}",
                                    onClick = {
                                        val result = litxdbToggleCategory(state.litxdbDraftOptions, suggestion.name)
                                        if (result.changed) {
                                            state.editLitxdbOptions(result.options)
                                            categoryError = null
                                            localApplyError = null
                                        } else {
                                            categoryError = result.message
                                        }
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    SectionHeading("Tag groups", palette, modifier = Modifier.padding(bottom = 2.dp))
                    Text(
                        "Each group needs at least one tag. Tags must be unique across groups and exclusions.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    if (draft.tagGroups.isEmpty()) {
                        Text(
                            "No tag groups yet.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    draft.tagGroups.forEachIndexed { index, group ->
                        GroupedCard(
                            palette = palette,
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                FieldLabel("Tag group ${index + 1}", palette)
                                AppButton(
                                    label = "Remove group",
                                    onClick = { removeGroup(index) },
                                    palette = palette,
                                    style = AppButtonStyle.Text,
                                    modifier = Modifier.semantics {
                                        contentDescription = "Remove tag group ${index + 1}"
                                    },
                                )
                            }
                            ChoiceFlowRow(
                                selectableGroup = true,
                                modifier = Modifier.padding(bottom = 4.dp),
                            ) {
                                listOf(LitXdbTagLogic.Any, LitXdbTagLogic.All).forEach { logic ->
                                    TagChip(
                                        label = logic.label,
                                        variant = TagChipVariant.Selectable,
                                        palette = palette,
                                        selected = group.logic == logic,
                                        role = Role.RadioButton,
                                        a11yLabel = "Group ${index + 1} match ${logic.label.lowercase()}",
                                        onClick = {
                                            edit { options ->
                                                options.copy(
                                                    tagGroups = options.tagGroups.mapIndexed { i, current ->
                                                        if (i == index) current.copy(logic = logic) else current
                                                    },
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                            if (group.tags.isEmpty()) {
                                Text(
                                    "Add at least one tag to this group.",
                                    color = palette.mut,
                                    style = AppType.supporting,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            } else {
                                ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                                    group.tags.sorted().forEach { tag ->
                                        TagChip(
                                            label = tag,
                                            variant = TagChipVariant.Removable,
                                            palette = palette,
                                            leadingHash = true,
                                            onRemove = {
                                                edit { options ->
                                                    options.copy(
                                                        tagGroups = options.tagGroups.mapIndexed { i, current ->
                                                            if (i == index) current.copy(tags = current.tags - tag) else current
                                                        },
                                                    )
                                                }
                                                groupErrors.remove(index)
                                            },
                                            a11yLabel = "Remove tag $tag from group ${index + 1}",
                                        )
                                    }
                                }
                            }
                            LitxdbInputActionRow(
                                value = groupTagInputs[index].orEmpty(),
                                onValueChange = {
                                    groupTagInputs[index] = it
                                    groupErrors.remove(index)
                                },
                                placeholder = "Add tag",
                                a11yLabel = "Add tag to group ${index + 1}",
                                actionLabel = "Add",
                                actionDescription = "Add tag to group ${index + 1}",
                                palette = palette,
                                onAction = {
                                    val result = litxdbAddTagToGroup(
                                        state.litxdbDraftOptions,
                                        index,
                                        groupTagInputs[index].orEmpty(),
                                    )
                                    if (result.changed) {
                                        state.editLitxdbOptions(result.options)
                                        groupTagInputs.remove(index)
                                        groupErrors.remove(index)
                                        localApplyError = null
                                    } else {
                                        result.message?.let { groupErrors[index] = it }
                                    }
                                },
                            )
                            groupErrors[index]?.let { error ->
                                Text(
                                    error,
                                    color = palette.acc,
                                    style = AppType.supporting,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            FieldLabel("Find tags", palette, modifier = Modifier.padding(bottom = 4.dp))
                            LitxdbInputActionRow(
                                value = groupPrefixInputs[index].orEmpty(),
                                onValueChange = { groupPrefixInputs[index] = it },
                                placeholder = "Tag prefix",
                                a11yLabel = "Tag prefix for group ${index + 1}",
                                actionLabel = "Find tags",
                                actionDescription = "Find tags in group ${index + 1}. Sends the entered prefix to LitXDB.",
                                palette = palette,
                                onAction = {
                                    val prefix = groupPrefixInputs[index].orEmpty()
                                    tagLookupGroup = index
                                    lastGroupTagPrefix = prefix
                                    activeLookup = LitxdbLookupTarget.GroupTags
                                    state.lookupLitxdbTags(prefix)
                                },
                            )
                            Text(
                                "Sends the entered prefix to LitXDB.",
                                color = palette.mut,
                                style = AppType.supporting,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            if (activeLookup == LitxdbLookupTarget.GroupTags && tagLookupGroup == index) {
                                LitxdbLookupFeedback(
                                    loading = state.litxdbLookupLoading,
                                    message = state.litxdbLookupMessage,
                                    palette = palette,
                                    onRetry = { state.lookupLitxdbTags(lastGroupTagPrefix) },
                                )
                                if (!state.litxdbLookupLoading && state.litxdbLookupMessage == null) {
                                    if (state.litxdbTagSuggestions.isEmpty()) {
                                        Text(
                                            "No tag suggestions returned.",
                                            color = palette.mut,
                                            style = AppType.supporting,
                                        )
                                    } else {
                                        FieldLabel(
                                            "Tag suggestions (counts are hints)",
                                            palette,
                                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                                        )
                                        ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                                            state.litxdbTagSuggestions.forEach { suggestion ->
                                                val selected = group.tags.any { sameTag(it, suggestion.name) }
                                                TagChip(
                                                    label = suggestion.name,
                                                    variant = TagChipVariant.Selectable,
                                                    palette = palette,
                                                    selected = selected,
                                                    count = suggestion.count,
                                                    leadingHash = true,
                                                    role = Role.Checkbox,
                                                    a11yLabel = "Tag ${suggestion.name}",
                                                    onClick = {
                                                        val result = litxdbToggleTagInGroup(
                                                            state.litxdbDraftOptions,
                                                            index,
                                                            suggestion.name,
                                                        )
                                                        if (result.changed) {
                                                            state.editLitxdbOptions(result.options)
                                                            groupErrors.remove(index)
                                                            localApplyError = null
                                                        } else {
                                                            result.message?.let { groupErrors[index] = it }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    AppButton(
                        label = "Add group",
                        onClick = {
                            val result = litxdbAddTagGroup(state.litxdbDraftOptions)
                            if (result.changed) state.editLitxdbOptions(result.options)
                        },
                        palette = palette,
                        style = AppButtonStyle.Secondary,
                        enabled = draft.tagGroups.size < LITXDB_MAX_TAG_GROUPS,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )

                    SectionHeading("Excluded tags", palette, modifier = Modifier.padding(bottom = 4.dp))
                    if (draft.excludedTags.isNotEmpty()) {
                        ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                            draft.excludedTags.sorted().forEach { tag ->
                                TagChip(
                                    label = tag,
                                    variant = TagChipVariant.Removable,
                                    palette = palette,
                                    leadingHash = true,
                                    onRemove = {
                                        edit { it.copy(excludedTags = it.excludedTags - tag) }
                                        excludedError = null
                                    },
                                    a11yLabel = "Remove excluded tag $tag",
                                )
                            }
                        }
                    }
                    LitxdbInputActionRow(
                        value = excludedInput,
                        onValueChange = {
                            excludedInput = it
                            excludedError = null
                        },
                        placeholder = "Exclude tag",
                        a11yLabel = "Exclude a tag",
                        actionLabel = "Add",
                        actionDescription = "Add excluded tag",
                        palette = palette,
                        onAction = {
                            val result = litxdbAddExcludedTag(state.litxdbDraftOptions, excludedInput)
                            if (result.changed) {
                                state.editLitxdbOptions(result.options)
                                excludedInput = ""
                                excludedError = null
                                localApplyError = null
                            } else {
                                excludedError = result.message
                            }
                        },
                    )
                    excludedError?.let { error ->
                        Text(
                            error,
                            color = palette.acc,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    FieldLabel("Find tags to exclude", palette, modifier = Modifier.padding(bottom = 4.dp))
                    LitxdbInputActionRow(
                        value = excludedPrefixInput,
                        onValueChange = { excludedPrefixInput = it },
                        placeholder = "Tag prefix",
                        a11yLabel = "Excluded tag prefix",
                        actionLabel = "Find tags",
                        actionDescription = "Find tags to exclude. Sends the entered prefix to LitXDB.",
                        palette = palette,
                        onAction = {
                            lastExcludedTagPrefix = excludedPrefixInput
                            activeLookup = LitxdbLookupTarget.ExcludedTags
                            state.lookupLitxdbTags(excludedPrefixInput)
                        },
                    )
                    Text(
                        "Sends the entered prefix to LitXDB.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (activeLookup == LitxdbLookupTarget.ExcludedTags) {
                        LitxdbLookupFeedback(
                            loading = state.litxdbLookupLoading,
                            message = state.litxdbLookupMessage,
                            palette = palette,
                            onRetry = { state.lookupLitxdbTags(lastExcludedTagPrefix) },
                        )
                        if (!state.litxdbLookupLoading && state.litxdbLookupMessage == null) {
                            if (state.litxdbTagSuggestions.isEmpty()) {
                                Text(
                                    "No tag suggestions returned.",
                                    color = palette.mut,
                                    style = AppType.supporting,
                                )
                            } else {
                                FieldLabel(
                                    "Tag suggestions (counts are hints)",
                                    palette,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                                )
                                ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                                    state.litxdbTagSuggestions.forEach { suggestion ->
                                        val selected = draft.excludedTags.any { sameTag(it, suggestion.name) }
                                        TagChip(
                                            label = suggestion.name,
                                            variant = TagChipVariant.Selectable,
                                            palette = palette,
                                            selected = selected,
                                            count = suggestion.count,
                                            leadingHash = true,
                                            role = Role.Checkbox,
                                            a11yLabel = "Excluded tag ${suggestion.name}",
                                            onClick = {
                                                val result = litxdbToggleExcludedTag(state.litxdbDraftOptions, suggestion.name)
                                                if (result.changed) {
                                                    state.editLitxdbOptions(result.options)
                                                    excludedError = null
                                                    localApplyError = null
                                                } else {
                                                    excludedError = result.message
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    SectionHeading("Authors", palette, modifier = Modifier.padding(bottom = 2.dp))
                    Text(
                        "Author filtering is not enabled yet.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    FieldLabel("Find authors", palette, modifier = Modifier.padding(bottom = 4.dp))
                    LitxdbInputActionRow(
                        value = authorPrefixInput,
                        onValueChange = { authorPrefixInput = it },
                        placeholder = "Author prefix",
                        a11yLabel = "Author prefix",
                        actionLabel = "Find authors",
                        actionDescription = "Find authors. Sends the entered prefix to LitXDB.",
                        palette = palette,
                        onAction = {
                            lastAuthorPrefix = authorPrefixInput
                            activeLookup = LitxdbLookupTarget.Authors
                            state.lookupLitxdbAuthors(authorPrefixInput)
                        },
                    )
                    Text(
                        "Sends the entered prefix to LitXDB. Suggestions are shown for reference only; author filtering is not enabled yet.",
                        color = palette.mut,
                        style = AppType.supporting,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (activeLookup == LitxdbLookupTarget.Authors) {
                        LitxdbLookupFeedback(
                            loading = state.litxdbLookupLoading,
                            message = state.litxdbLookupMessage,
                            palette = palette,
                            onRetry = { state.lookupLitxdbAuthors(lastAuthorPrefix) },
                        )
                        if (!state.litxdbLookupLoading && state.litxdbLookupMessage == null) {
                            if (state.litxdbAuthorSuggestions.isEmpty()) {
                                Text(
                                    "No author suggestions returned.",
                                    color = palette.mut,
                                    style = AppType.supporting,
                                )
                            } else {
                                FieldLabel(
                                    "Author suggestions (counts are hints)",
                                    palette,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                                )
                                ChoiceFlowRow(modifier = Modifier.padding(bottom = 4.dp)) {
                                    state.litxdbAuthorSuggestions.forEach { suggestion ->
                                        TagChip(
                                            label = suggestion.name,
                                            variant = TagChipVariant.Static,
                                            palette = palette,
                                            count = suggestion.count,
                                            a11yLabel = "Author ${suggestion.name}",
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    SectionHeading("LitXDB 18+ confirmation", palette, modifier = Modifier.padding(bottom = 2.dp))
                    Text(
                        if (state.litxdbWithdrawalFailed) {
                            LITXDB_WITHDRAWAL_NOT_SAVED_LABEL
                        } else {
                            litxdbTermsStatusLabel(state.litxdbTermsStatus)
                        },
                        color = palette.ink,
                        style = AppType.control,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    if (state.litxdbWithdrawalFailed) {
                        AppButton(
                            label = "Retry withdrawal",
                            onClick = { state.withdrawLitxdbTerms() },
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                        )
                    } else if (state.litxdbTermsStatus == LitXdbTermsStatus.CONFIRMED) {
                        Text(
                            "Withdrawing turns off LitXDB and returns to Literotica without deleting your Library.",
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                        AppButton(
                            label = "Withdraw 18+ confirmation",
                            onClick = { showWithdrawDialog = true },
                            palette = palette,
                            style = AppButtonStyle.Destructive,
                        )
                    } else {
                        AppButton(
                            label = "Review 18+ confirmation",
                            onClick = state::requestLitxdbTermsPrompt,
                            palette = palette,
                            style = AppButtonStyle.Secondary,
                        )
                    }
                    state.litxdbTermsMessage?.let { message ->
                        Text(
                            message,
                            color = palette.mut,
                            style = AppType.supporting,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
        val bottomError = state.litxdbDraftError ?: localApplyError
        bottomError?.let { error ->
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
            onSecondary = { resetDraft() },
            primaryLabel = "Search stories",
            onPrimary = { applyDraft() },
        )
    }

    if (showSavedSearches) {
        SavedSearchesSheet(state, palette) { showSavedSearches = false }
    }

    if (showWithdrawDialog) {
        LitxdbWithdrawConfirmDialog(
            palette = palette,
            onDismiss = { showWithdrawDialog = false },
            onConfirm = {
                showWithdrawDialog = false
                state.withdrawLitxdbTerms()
            },
        )
    }
}
