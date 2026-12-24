package com.litapp.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litapp.core.LiteroticaApiClient
import com.litapp.core.LiveAuthorProfile
import com.litapp.core.LiveSeriesInfo
import com.litapp.core.LiveSeriesItem
import com.litapp.core.LiveSubmission
import com.litapp.core.canonicalStoryUrl
import com.litapp.core.confirmedSeriesPartNumber
import com.litapp.core.effectiveSeriesInfo
import com.litapp.core.hasConfirmedSeriesOrder
import com.litapp.core.quickSheetPageLabel
import com.litapp.core.seriesNextPart
import com.litapp.core.seriesNextUnread
import com.litapp.core.seriesProgress
import com.litapp.core.seriesWorkId
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.readingStatusLabel
import com.litapp.data.wordCountLabel
import java.util.Locale

private val QUICK_SHEET_TABS = listOf("Info", "Tags", "Series", "Share")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderQuickSheet(
    submission: LiveSubmission?,
    work: Work,
    slug: String,
    pagesCount: Int,
    currentPageIndex: Int,
    partial: Boolean = false,
    pagesLoaded: Int = pagesCount,
    loadedWords: Long = work.wordCount,
    authorProfile: LiveAuthorProfile?,
    palette: Palette,
    onDismiss: () -> Unit,
    onOpenTag: (String) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onOpenSeries: (LiveSeriesInfo) -> Unit,
    onOpenNextPart: (LiveSeriesItem) -> Unit,
    onOpenAuthor: (Int, String) -> Unit,
    onOpenComments: (() -> Unit)? = null,
    seriesInfo: LiveSeriesInfo? = null,
    seriesLoading: Boolean = false,
    seriesError: String? = null,
    seriesOffline: Boolean = false,
    seriesChallengeUrl: String? = null,
    savedOfflineIds: Set<String> = emptySet(),
    statusForWorkId: (String) -> ReadingStatus = { ReadingStatus.Unread },
    onLoadSeries: (LiveSeriesInfo) -> Unit = {},
    onRetrySeries: (LiveSeriesInfo) -> Unit = {},
    onVerifySeries: (LiveSeriesInfo, String) -> Unit = { _, _ -> },
    onOpenNextUnread: (LiveSeriesItem) -> Unit = {},
) {
    val density = LocalDensityTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    val displayTitle = submission?.title?.takeIf { it.isNotBlank() } ?: work.title
    val displayAuthor = submission?.authorName?.takeIf { it.isNotBlank() } ?: work.author
    val badges = remember(submission) {
        buildList {
            val sub = submission ?: return@buildList
            if (sub.contestWinner) add("Winner")
            if (sub.isHot) add("Hot")
            if (sub.isNew) add("New")
            if (sub.writersPick) add("Editor's pick")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = density.gutter)
                .padding(bottom = 20.dp),
        ) {
            Text(
                displayTitle,
                color = palette.ink,
                style = AppType.sectionTitle,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                displayAuthor,
                color = palette.mut,
                style = AppType.supporting,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (badges.isNotEmpty()) {
                QuickSheetFlowRow(modifier = Modifier.padding(top = 6.dp)) {
                    badges.forEach { badge -> QuickBadge(badge, palette) }
                }
            }
            Spacer(Modifier.height(10.dp))
            EditorialTabRow(
                labels = QUICK_SHEET_TABS,
                selectedIndex = selectedTab,
                palette = palette,
                onSelect = { selectedTab = it },
            )
            Spacer(Modifier.height(12.dp))
            when (selectedTab) {
                0 -> QuickInfoTab(
                    submission = submission,
                    work = work,
                    authorProfile = authorProfile,
                    pagesCount = pagesCount,
                    currentPageIndex = currentPageIndex,
                    partial = partial,
                    pagesLoaded = pagesLoaded,
                    loadedWords = loadedWords,
                    palette = palette,
                    onDismiss = onDismiss,
                    onJumpToPage = onJumpToPage,
                    onOpenAuthor = onOpenAuthor,
                    onOpenComments = onOpenComments,
                )
                1 -> QuickTagsTab(submission = submission, palette = palette, onOpenTag = onOpenTag)
                2 -> QuickSeriesTab(
                    submission = submission,
                    palette = palette,
                    seriesInfo = seriesInfo,
                    seriesLoading = seriesLoading,
                    seriesError = seriesError,
                    seriesOffline = seriesOffline,
                    seriesChallengeUrl = seriesChallengeUrl,
                    savedOfflineIds = savedOfflineIds,
                    statusForWorkId = statusForWorkId,
                    onLoadSeries = onLoadSeries,
                    onRetrySeries = onRetrySeries,
                    onVerifySeries = onVerifySeries,
                    onOpenSeries = onOpenSeries,
                    onOpenNextPart = onOpenNextPart,
                    onOpenNextUnread = onOpenNextUnread,
                )
                else -> QuickShareTab(slug = slug, title = displayTitle, palette = palette)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSheetFlowRow(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.FlowRowScope.() -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun QuickBadge(label: String, palette: Palette) {
    Text(
        label,
        color = palette.acc,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .background(palette.panel, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickInfoTab(
    submission: LiveSubmission?,
    work: Work,
    authorProfile: LiveAuthorProfile?,
    pagesCount: Int,
    currentPageIndex: Int,
    partial: Boolean,
    pagesLoaded: Int,
    loadedWords: Long,
    palette: Palette,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onOpenAuthor: (Int, String) -> Unit,
    onOpenComments: (() -> Unit)?,
) {
    val sub = submission
    val stats = buildList {
        if (sub != null) {
            if (sub.viewCount > 0) add("Views" to formatQuickCount(sub.viewCount))
            if (sub.favoriteCount > 0) add("Favorites" to formatQuickCount(sub.favoriteCount))
            if (sub.commentCount > 0) add("Comments" to formatQuickCount(sub.commentCount))
            if (sub.rateAll > 0.0) {
                val base = String.format(Locale.US, "%.1f", sub.rateAll)
                val withCount = if (sub.rateCount > 0) "$base (${formatQuickCount(sub.rateCount)})" else base
                add("Rating" to withCount)
            }
            if (sub.readingListsCount > 0) add("Reading lists" to formatQuickCount(sub.readingListsCount))
        }
        val words = if (partial) {
            loadedWords
        } else {
            sub?.wordsCount?.takeIf { it > 0 }?.toLong() ?: work.wordCount
        }
        if (words > 0L) {
            add("Words" to wordCountLabel(String.format(Locale.US, "%,d", words), partial))
        }
    }
    val synopsis = sub?.description?.let { LiteroticaApiClient.stripHtml(it) }.orEmpty()
    val authorId = sub?.authorId ?: 0
    val authorName = sub?.authorName?.takeIf { it.isNotBlank() } ?: work.author
    val profile = authorProfile?.takeIf { authorId > 0 && it.userId == authorId }
    val authorStats = buildList {
        profile?.storiesCount?.takeIf { it > 0 }?.let { add("${formatQuickCount(it)} works") }
        profile?.followersCount?.takeIf { it > 0 }?.let { add("${formatQuickCount(it)} followers") }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (stats.isNotEmpty()) {
            QuickSheetFlowRow {
                stats.forEach { (label, value) -> QuickStatPanel(label, value, palette) }
            }
        } else {
            Text("No story stats available for this work.", color = palette.mut, style = AppType.supporting)
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldLabel("Synopsis", palette)
            Text(
                synopsis.ifBlank { "No synopsis provided." },
                color = if (synopsis.isBlank()) palette.mut else palette.ink,
                style = AppType.body,
            )
        }

        val authorClickable = authorId > 0
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(palette.panel, RoundedCornerShape(12.dp))
                .then(
                    if (authorClickable) {
                        Modifier
                            .clickable(role = Role.Button) { onOpenAuthor(authorId, authorName) }
                            .semantics(mergeDescendants = true) { contentDescription = "Open author $authorName" }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MonogramAvatar(name = authorName, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    authorName,
                    color = palette.ink,
                    style = AppType.control,
                )
                if (authorStats.isNotEmpty()) {
                    Text(
                        authorStats.joinToString(" · "),
                        color = palette.mut,
                        style = AppType.supporting.copy(fontFeatureSettings = TABULAR_NUMS),
                    )
                }
            }
        }

        if (onOpenComments != null) {
            QuickActionButton(
                label = "Comments (${formatQuickCount(sub?.commentCount ?: 0)})",
                palette = palette,
                primary = false,
                onClick = {
                    onDismiss()
                    onOpenComments()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val maxPage = pagesCount.coerceAtLeast(1)
        val currentPage = (currentPageIndex + 1).coerceIn(1, maxPage)
        var pageInput by rememberSaveable { mutableStateOf("") }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                quickSheetPageLabel(
                    currentPage = currentPage,
                    totalPages = maxPage,
                    pagesLoaded = pagesLoaded,
                    partial = partial,
                ),
                color = palette.ink,
                style = AppType.control.copy(fontFeatureSettings = TABULAR_NUMS),
            )
            if (maxPage > 1) {
                if (partial) {
                    Text(
                        "Pages load as you reach them.",
                        color = palette.mut,
                        style = AppType.supporting,
                    )
                }
                val parsed = LiteroticaApiClient.validatePageJump(pageInput, maxPage)
                val submit = {
                    val page = LiteroticaApiClient.validatePageJump(pageInput, maxPage)
                    if (page != null) {
                        onJumpToPage(page - 1)
                        onDismiss()
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TonalField(
                        value = pageInput,
                        onValueChange = { pageInput = it },
                        placeholder = "Page #",
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        a11yLabel = "Page number",
                        minHeight = 48.dp,
                    )
                    QuickActionButton(
                        label = "Go",
                        palette = palette,
                        enabled = parsed != null,
                        onClick = submit,
                        modifier = Modifier.widthIn(min = 64.dp),
                    )
                }
                if (pageInput.isNotBlank() && parsed == null) {
                    Text(
                        "Enter a page from 1 to $maxPage.",
                        color = palette.acc,
                        style = AppType.supporting,
                    )
                }
            }
        }

        if (sub == null) {
            Text(
                "Story details are limited offline.",
                color = palette.mut,
                style = AppType.supporting,
            )
        }
    }
}

@Composable
private fun QuickTagsTab(
    submission: LiveSubmission?,
    palette: Palette,
    onOpenTag: (String) -> Unit,
) {
    val tags = submission?.tags.orEmpty().filter { it.isNotBlank() }
    if (tags.isEmpty()) {
        Text("No tags listed for this story.", color = palette.mut, style = AppType.supporting)
    } else {
        QuickSheetFlowRow {
            tags.forEach { tag ->
                TagChip(
                    label = tag,
                    variant = TagChipVariant.Navigation,
                    palette = palette,
                    leadingHash = true,
                    role = Role.Button,
                    a11yLabel = "Search stories tagged $tag",
                    onClick = { onOpenTag(tag) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSeriesTab(
    submission: LiveSubmission?,
    palette: Palette,
    seriesInfo: LiveSeriesInfo?,
    seriesLoading: Boolean,
    seriesError: String?,
    seriesOffline: Boolean,
    seriesChallengeUrl: String?,
    savedOfflineIds: Set<String>,
    statusForWorkId: (String) -> ReadingStatus,
    onLoadSeries: (LiveSeriesInfo) -> Unit,
    onRetrySeries: (LiveSeriesInfo) -> Unit,
    onVerifySeries: (LiveSeriesInfo, String) -> Unit,
    onOpenSeries: (LiveSeriesInfo) -> Unit,
    onOpenNextPart: (LiveSeriesItem) -> Unit,
    onOpenNextUnread: (LiveSeriesItem) -> Unit,
) {
    val sub = submission
    val series = sub?.series
    if (sub == null || series == null) {
        Text("This story isn't part of a series.", color = palette.mut, style = AppType.supporting)
        return
    }
    val seriesLoaded = seriesInfo != null
    LaunchedEffect(series.id, seriesLoaded, seriesLoading, seriesError, seriesOffline, seriesChallengeUrl) {
        if (!seriesLoaded && !seriesLoading && seriesError == null && !seriesOffline &&
            seriesChallengeUrl == null
        ) {
            onLoadSeries(series)
        }
    }
    val info = effectiveSeriesInfo(series, seriesInfo)
    val confirmed = hasConfirmedSeriesOrder(info)
    val progress = seriesProgress(info, statusForWorkId, savedOfflineIds, sub.id)
    val partNumber = confirmedSeriesPartNumber(info, sub.id)
    val partLine = when {
        confirmed && partNumber != null && progress.partsTotal > 0 -> "Part $partNumber of ${progress.partsTotal}"
        confirmed && progress.partsTotal > 0 -> "${progress.partsTotal} parts"
        else -> ""
    }
    val next = seriesNextPart(info, sub.id)
    val unreadProgress = seriesNextUnread(info, sub.id, statusForWorkId, savedOfflineIds)
    val nextUnread = unreadProgress.nextUnread
    val nextUnreadNumber = unreadProgress.nextUnreadPartNumber
    val currentWorkId = seriesWorkId(LiveSeriesItem(sub.id, sub.title, sub.slug))
    val currentSaved = currentWorkId in savedOfflineIds
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            info.title.ifBlank { "Series" },
            color = palette.ink,
            style = AppType.storyTitle,
            modifier = Modifier.semantics { heading() },
        )
        if (partLine.isNotBlank()) {
            Text(
                partLine,
                color = palette.acc,
                style = AppType.control.copy(fontFeatureSettings = TABULAR_NUMS),
            )
        }
        if (seriesLoading && seriesInfo == null) {
            Text("Loading series details…", color = palette.mut, style = AppType.supporting)
        }
        if (seriesOffline && seriesInfo == null && seriesError.isNullOrBlank()) {
            Text("Series details unavailable offline.", color = palette.mut, style = AppType.supporting)
        }
        if (!seriesError.isNullOrBlank()) {
            Text(seriesError, color = palette.acc, style = AppType.supporting)
        }
        if (!seriesError.isNullOrBlank() || !seriesChallengeUrl.isNullOrBlank()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!seriesChallengeUrl.isNullOrBlank()) {
                    QuickActionButton(
                        label = "Verify in app",
                        palette = palette,
                        onClick = { onVerifySeries(series, seriesChallengeUrl) },
                    )
                }
                QuickActionButton(
                    label = "Retry",
                    palette = palette,
                    primary = false,
                    onClick = { onRetrySeries(series) },
                )
            }
        }
        if (!confirmed || progress.unknown) {
            Text(com.litapp.account.SERIES_ORDER_UNAVAILABLE_LABEL, color = palette.mut, style = AppType.supporting)
        } else {
            Text(
                "${progress.partsCompleted} of ${progress.partsTotal} parts completed",
                color = palette.ink,
                style = AppType.supporting.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = TABULAR_NUMS,
                ),
            )
            progress.missingPartNumber?.let { missing ->
                Text("Part $missing missing", color = palette.acc, style = AppType.supporting)
            }
            progress.parts.firstOrNull { it.item.id == sub.id }?.let { part ->
                Text(
                    "This part: ${readingStatusLabel(part.status)}",
                    color = palette.mut,
                    style = AppType.supporting,
                )
            }
            when {
                next != null -> Text(
                    "Next: ${next.title}",
                    color = palette.ink,
                    style = AppType.control,
                )
                progress.missingPartNumber != null -> Text(
                    "Part ${progress.missingPartNumber} missing",
                    color = palette.acc,
                    style = AppType.supporting,
                )
                else -> Text("Last part", color = palette.mut, style = AppType.supporting)
            }
        }
        Text(
            if (currentSaved) "This part is saved offline." else "This part is not saved offline.",
            color = palette.mut,
            style = AppType.supporting,
        )
        if (nextUnread != null && nextUnreadNumber != null) {
            val saved = seriesWorkId(nextUnread) in savedOfflineIds
            Text(
                if (saved) "Next unread is saved offline." else "Next unread is not saved offline.",
                color = palette.mut,
                style = AppType.supporting,
            )
        } else if (confirmed && !unreadProgress.unknown) {
            when {
                unreadProgress.missingPartNumber != null -> Text(
                    "Part ${unreadProgress.missingPartNumber} missing",
                    color = palette.acc,
                    style = AppType.supporting,
                )
                unreadProgress.complete -> Text("Series complete", color = palette.mut, style = AppType.supporting)
                else -> Text("No unread parts after this one", color = palette.mut, style = AppType.supporting)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickActionButton(
                label = "Next Part →",
                palette = palette,
                enabled = next != null,
                onClick = { next?.let(onOpenNextPart) },
            )
            if (nextUnread != null && nextUnreadNumber != null) {
                QuickActionButton(
                    label = "Next unread: Part $nextUnreadNumber",
                    palette = palette,
                    primary = false,
                    onClick = { onOpenNextUnread(nextUnread) },
                )
            }
            QuickActionButton(
                label = "Series Info",
                palette = palette,
                primary = false,
                onClick = { onOpenSeries(info) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickShareTab(
    slug: String,
    title: String,
    palette: Palette,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    var shareFailed by remember { mutableStateOf(false) }
    val cleanSlug = slug.trim().trim('/')
    val url = if (cleanSlug.isNotBlank()) canonicalStoryUrl(cleanSlug) else null
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (url == null) {
            Text("Sharing isn't available for this work.", color = palette.mut, style = AppType.supporting)
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panel, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(url, color = palette.ink, style = AppType.supporting)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickActionButton(
                label = "Copy link",
                palette = palette,
                enabled = url != null,
                onClick = {
                    if (url != null) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        copied = runCatching {
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Literotica story link", url))
                            clipboard != null
                        }.getOrDefault(false)
                        shareFailed = false
                    }
                },
            )
            QuickActionButton(
                label = "Share…",
                palette = palette,
                primary = false,
                enabled = url != null,
                onClick = {
                    if (url != null) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                            putExtra(Intent.EXTRA_SUBJECT, title)
                        }
                        shareFailed = runCatching {
                            context.startActivity(Intent.createChooser(send, "Share story"))
                            true
                        }.getOrDefault(false).not()
                        copied = false
                    }
                },
            )
        }
        if (copied) {
            Text("Link copied", color = palette.act, style = AppType.supporting.copy(fontWeight = FontWeight.SemiBold))
        }
        if (shareFailed) {
            Text("No app available to share this link.", color = palette.acc, style = AppType.supporting)
        }
    }
}

@Composable
private fun QuickStatPanel(label: String, value: String, palette: Palette) {
    Column(
        modifier = Modifier
            .widthIn(min = 108.dp)
            .background(palette.panel, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, color = palette.mut, style = AppType.supporting)
        Text(
            value,
            color = palette.ink,
            style = AppType.control.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TABULAR_NUMS,
            ),
        )
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    palette: Palette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
) {
    val shape = RoundedCornerShape(11.dp)
    val background = when {
        !enabled -> palette.rule
        primary -> palette.act
        else -> palette.panel
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(background, shape)
            .then(
                if (primary || !enabled) Modifier
                else Modifier.border(1.dp, palette.rule, shape),
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> palette.mut
                primary -> palette.on
                else -> palette.ink
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = TABULAR_NUMS),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatQuickCount(value: Int): String = String.format(Locale.US, "%,d", value)
