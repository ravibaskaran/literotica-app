package com.litapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiteroticaApiClient
import com.litapp.data.ReadingStatus
import com.litapp.data.estimateReadingMinutes

/**
 * Reading Desk shared story-selector contract (docs/design/UI-NEXT.md, NX-00/NX-02/NX-12).
 *
 * Pure policy lives in the objects/data classes below so the disclosure and plain-text rules
 * are host-testable without Compose. Screen code only supplies the real work's metadata from
 * [com.litapp.core.LiveSubmission.description] or already-authorised same-work data.
 */
internal object StorySynopsisPolicy {
    const val EMPTY_MESSAGE = "No summary available."
    const val DEFAULT_PREVIEW_CHARS = 240

    private val NULL_LIKE = setOf("null", "undefined", "none", "n/a", "nil")
    private val WHITESPACE = Regex("\\s+")

    /** Plain-text synopsis for a work's own description; empty when absent, null-like or markup-only. */
    fun clean(raw: String?): String {
        if (raw == null) return ""
        val withoutTags = LiteroticaApiClient.stripHtml(raw)
        val collapsed = WHITESPACE.replace(withoutTags, " ").trim()
        if (collapsed.isEmpty()) return ""
        if (collapsed.lowercase() in NULL_LIKE) return ""
        if (collapsed.none { it.isLetterOrDigit() }) return ""
        return collapsed
    }

    fun preview(text: String, limit: Int = DEFAULT_PREVIEW_CHARS): SynopsisPreview {
        if (text.length <= limit) return SynopsisPreview(text, text, false)
        var cut = text.lastIndexOf(' ', limit)
        if (cut < limit / 2) cut = limit
        val short = text.substring(0, cut).trimEnd(' ', ',', ';', ':', '.', '-') + "\u2026"
        return SynopsisPreview(text, short, true)
    }
}

internal data class SynopsisPreview(
    val full: String,
    val short: String,
    val expandable: Boolean,
)

internal object StoryDurationPolicy {
    /** Reliable duration only: positive word counts with a non-zero estimate; null otherwise. */
    fun label(wordsCount: Int): String? {
        if (wordsCount <= 0) return null
        val minutes = estimateReadingMinutes(wordsCount.toLong(), null)?.totalMinutes ?: return null
        if (minutes <= 0) return null
        return "about $minutes min"
    }
}

internal object StoryRowDensityPolicy {
    fun usesJacket(density: LayoutDensity): Boolean = density == LayoutDensity.Spacious
    fun usesSpine(density: LayoutDensity): Boolean = density == LayoutDensity.Compact
}

internal object StorySelectorPolicy {
    fun infoLabel(title: String, expanded: Boolean): String =
        "Story info, ${title.trim()}, ${if (expanded) "expanded" else "collapsed"}"

    fun infoState(expanded: Boolean): String = if (expanded) "Expanded" else "Collapsed"

    fun openLabel(title: String, author: String, duration: String?, primary: String = "Read"): String = buildString {
        append(title.trim())
        if (author.isNotBlank()) append(" by ${author.trim()}")
        if (duration != null) append(", $duration")
        append(". $primary story.")
    }

    fun metadataLine(category: String, duration: String?): String =
        listOf(category.trim(), duration.orEmpty()).filter { it.isNotEmpty() }.joinToString(" \u00b7 ")

    /** Lead byline: true author and reliable duration only, with blanks omitted. */
    fun leadMeta(author: String, duration: String?): String = listOfNotNull(
        author.trim().takeIf { it.isNotEmpty() },
        duration?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" \u00b7 ")

    /** Compact row meta; only a duplicate reliable-duration metric is omitted. */
    fun metaText(
        author: String,
        duration: String?,
        extraMetric: String?,
        saved: Boolean = false,
        winner: Boolean = false,
    ): String {
        val cleanDuration = duration?.trim().orEmpty()
        val cleanExtra = extraMetric?.trim().orEmpty()
        return buildList {
            if (author.isNotBlank()) add(author.trim())
            if (cleanDuration.isNotEmpty()) add(cleanDuration)
            if (cleanExtra.isNotEmpty() && cleanExtra != cleanDuration) add(cleanExtra)
            if (saved) add("On this device")
            if (winner) add("Contest winner")
        }.joinToString(" \u00b7 ")
    }

    /** Extra metric chip value; omit blanks and the same reliable duration shown in meta. */
    fun extraMetric(extraMetric: String?, duration: String?): String? {
        val cleanExtra = extraMetric?.trim().orEmpty()
        val cleanDuration = duration?.trim().orEmpty()
        return cleanExtra.takeIf { it.isNotEmpty() && it != cleanDuration }
    }

    fun primaryActionLabel(isResuming: Boolean): String = if (isResuming) "Resume" else "Read"

    /** Shared production rule for lead/row primary labels: Resume only for in-progress works. */
    fun primaryActionLabel(status: ReadingStatus): String =
        primaryActionLabel(status == ReadingStatus.InProgress)
}

/**
 * One open disclosure per active list, keyed by stable work ID. The list key carries route,
 * list/section identity, query/sort/page identity and the session generation where applicable,
 * so a replaced dataset or a changed account can never keep a stale panel open.
 */
internal data class StoryDisclosureState(
    val listKey: String,
    val openWorkId: String? = null,
) {
    fun isOpen(workId: String): Boolean = openWorkId == workId

    fun toggle(workId: String): StoryDisclosureState =
        if (openWorkId == workId) copy(openWorkId = null) else copy(openWorkId = workId)

    fun collapse(): StoryDisclosureState = if (openWorkId == null) this else copy(openWorkId = null)

    fun replacedBy(newListKey: String): StoryDisclosureState =
        if (newListKey == listKey) this else StoryDisclosureState(newListKey, null)

    fun retainExisting(availableWorkIds: Set<String>): StoryDisclosureState =
        if (openWorkId != null && openWorkId !in availableWorkIds) copy(openWorkId = null) else this

    /**
     * NX-04: a different list family (route plus list identity) syncing never closes the panel
     * the reader left open, e.g. Library sections or Details similar while a Search panel is kept.
     * Same-family replacement (changed query/filter/section) still closes; paging appends keep it.
     */
    fun reconcile(listKey: String, availableWorkIds: Set<String>): StoryDisclosureState {
        if (openWorkId == null) return this
        if (familyOf(this.listKey) != familyOf(listKey)) return this
        return replacedBy(listKey).retainExisting(availableWorkIds)
    }

    /** Route and list identity without query/page/session, which differ on every replacement. */
    internal fun familyOf(key: String): String = key.split('|').take(2).joinToString("|")

    companion object {
        private const val QUERY_HASH_MOD = 1_000_003

        /** Deterministic list identity; query text is hashed so no private search text is persisted. */
        fun listKey(route: String, listIdentity: String, query: String = "", page: Int = 0, sessionGeneration: Long = 0L): String {
            val normalizedQuery = query.trim().lowercase()
            var hash = 17
            for (ch in normalizedQuery) hash = (hash * 31 + ch.code) % QUERY_HASH_MOD
            return "$route|$listIdentity|q$hash|p$page|s$sessionGeneration"
        }
    }
}

@Composable
internal fun StoryInfoButton(
    expanded: Boolean,
    title: String,
    onClick: () -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = StorySelectorPolicy.infoLabel(title, expanded)
                stateDescription = StorySelectorPolicy.infoState(expanded)
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (expanded) Icons.Filled.Close else Icons.Filled.Info,
            contentDescription = null,
            tint = palette.act,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
internal fun StoryInfoPanel(
    category: String,
    duration: String?,
    synopsis: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onCollapse: () -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
    tags: List<String> = emptyList(),
) {
    // NX-12: clean once here so every surface rejects blank, markup-only and null-like text.
    val cleaned = remember(synopsis) { StorySynopsisPolicy.clean(synopsis) }
    val preview = remember(cleaned) { StorySynopsisPolicy.preview(cleaned) }
    var showAll by remember(cleaned) { mutableStateOf(false) }
    var showAllTags by remember(tags) { mutableStateOf(false) }
    val metadata = StorySelectorPolicy.metadataLine(category, duration)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.panel)
            .border(1.dp, palette.rule, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (metadata.isNotEmpty()) {
            Text(
                metadata,
                color = palette.mut,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
            )
        }
        StoryTagPreviewSection(
            tags = tags,
            palette = palette,
            expanded = showAllTags,
            onExpand = { showAllTags = true },
            onCollapse = { showAllTags = false },
        )
        if (cleaned.isBlank()) {
            Text(
                StorySynopsisPolicy.EMPTY_MESSAGE,
                color = palette.mut,
                style = AppType.body,
            )
        } else {
            Text(
                if (showAll || !preview.expandable) preview.full else preview.short,
                color = palette.ink,
                style = AppType.body,
            )
            if (preview.expandable) {
                TextButton(
                    onClick = { showAll = !showAll },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (showAll) "Less" else "More", color = palette.act, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onCollapse,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Collapse", color = palette.ink, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = onPrimary,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.act, contentColor = palette.on),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(primaryLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Compact story selector row: main title/author area keeps the existing direct read action and
 * the separate trailing 48dp info button toggles an inline panel without nested targets.
 * Pass [withInfo] = false only for rows that are not story selectors.
 */
@Composable
internal fun StorySelectorRow(
    title: String,
    author: String,
    category: String,
    duration: String?,
    synopsis: String?,
    primaryLabel: String,
    onRead: () -> Unit,
    palette: Palette,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    withInfo: Boolean = false,
    onToggleInfo: (() -> Unit)? = null,
    extraMetric: String? = null,
    saved: Boolean = false,
    winner: Boolean = false,
    trailingSuppressed: Boolean = false,
    coverKey: String = title,
    tags: List<String> = emptyList(),
) {
    val density = LocalDensityTokens.current
    val cleanedSynopsis = remember(synopsis) { StorySynopsisPolicy.clean(synopsis) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onRead)
                    .semantics(mergeDescendants = true) {
                        contentDescription = StorySelectorPolicy.openLabel(title, author, duration, primaryLabel)
                    }
                    .padding(vertical = density.rowVerticalPad * 0.75f, horizontal = 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (StoryRowDensityPolicy.usesJacket(density.density)) {
                    Jacket(
                        coverKey = coverKey,
                        title = title,
                        category = category,
                        surface = palette.bg,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .width(density.jacketWidth)
                            .height(density.jacketHeight),
                        cornerRadius = 3.dp,
                    )
                } else if (StoryRowDensityPolicy.usesSpine(density.density)) {
                    Box(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .width(3.dp)
                            .heightIn(min = 30.dp)
                            .background(palette.act, RoundedCornerShape(2.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = palette.ink,
                        style = AppType.storyTitle.copy(fontSize = 18.sp, lineHeight = 23.sp),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = StorySelectorPolicy.metaText(
                        author = author,
                        duration = duration,
                        extraMetric = extraMetric,
                        saved = saved,
                        winner = winner,
                    )
                    if (meta.isNotEmpty()) {
                        Text(
                            meta,
                            color = palette.mut,
                            style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            if (withInfo && onToggleInfo != null) {
                StoryInfoButton(
                    expanded = expanded,
                    title = title,
                    onClick = onToggleInfo,
                    palette = palette,
                )
            } else if (!trailingSuppressed) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.act,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (expanded && withInfo) {
            StoryInfoPanel(
                category = category,
                duration = duration,
                synopsis = cleanedSynopsis,
                primaryLabel = primaryLabel,
                onPrimary = onRead,
                onCollapse = { onToggleInfo?.invoke() },
                palette = palette,
                tags = tags,
            )
        } else {
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
        }
    }
}

