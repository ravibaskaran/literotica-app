package com.litapp.ui

import com.litapp.core.StoryTagPreview
import com.litapp.data.Chapter

/**
 * RD67: the three inline disclosures in the reading header, above the prose.
 * They are independent, all start collapsed, and never become reading content:
 * nothing here records progress, bookmarks, history or spoken text.
 */
enum class ReaderDisclosureSection(val title: String, val flag: Int) {
    Tags("Tags", 1),
    StoryDetails("Story details", 2),
    Chapters("Chapters", 4),
}

/**
 * Which header panels are open, and for which work. [openFlags] is one bit per
 * section so the whole state survives rotation as a single saveable Int.
 */
data class ReaderDisclosureState(
    val workId: String,
    val openFlags: Int = ReaderDisclosurePolicy.COLLAPSED,
) {
    fun isExpanded(section: ReaderDisclosureSection): Boolean =
        (openFlags and section.flag) != 0

    /** Opens or closes one panel; the other two keep their current state. */
    fun toggle(section: ReaderDisclosureSection): ReaderDisclosureState =
        copy(openFlags = openFlags xor section.flag)

    fun collapseAll(): ReaderDisclosureState =
        ReaderDisclosureState(workId, ReaderDisclosurePolicy.COLLAPSED)

    /** What to keep in `rememberSaveable`; bits this build does not own are dropped. */
    val savedFlags: Int get() = openFlags and ReaderDisclosurePolicy.KNOWN_FLAGS
}

/** One available fact about the work, exactly as the reader info surface shows it. */
data class ReaderDetailFact(val label: String, val value: String)

/** Tags preview content: the chips TAG67 kept, plus the +N remainder. */
data class ReaderTagsPanel(
    val visible: List<String>,
    val moreLabel: String?,
    val unavailableMessage: String?,
)

/** Story details content: available facts, then the cleaned synopsis. */
data class ReaderDetailsPanel(
    val facts: List<ReaderDetailFact>,
    val synopsis: String,
    val unavailableMessage: String?,
)

/** Whether the manifest entries are real chapters or the provider's own pages. */
enum class ReaderChapterKind(val noun: String) {
    Chapters("Chapter"),
    ProviderPages("Page"),
    None("Chapter"),
}

/** A confirmed series position; only ever built from data the site supplied. */
data class ReaderSeriesPart(val number: Int, val count: Int)

/** One chapter row of the inline preview. */
data class ReaderChapterEntry(
    val index: Long,
    val label: String,
    val title: String,
    val state: ChapterState,
    val isCurrent: Boolean,
    val spoken: String,
)

/** Chapters preview: the window around the reading position, plus what is hidden. */
data class ReaderChaptersPanel(
    val kind: ReaderChapterKind,
    val entries: List<ReaderChapterEntry>,
    val knownCount: Int,
    val hiddenCount: Int,
    val allChaptersLabel: String?,
    val note: String?,
    val seriesLabel: String?,
    val loadLabel: String?,
    val unavailableMessage: String?,
)

object ReaderDisclosurePolicy {
    const val COLLAPSED = 0
    const val KNOWN_FLAGS = 7
    const val CHAPTER_WINDOW = 1

    const val NO_TAGS = "No tags available for this work."
    const val NO_DETAILS = "No details available for this work."
    const val NO_CHAPTERS = "No chapters are bundled for this work."
    const val CONTINUOUS_TEXT =
        "This story is one continuous text. Its provider pages are not chapters."

    /**
     * Reader header state from the values `rememberSaveable` kept. A saved state
     * from another work, or none at all, starts collapsed: a new or different
     * story never inherits an open panel.
     */
    fun restore(workId: String, savedWorkId: String?, savedFlags: Int): ReaderDisclosureState =
        if (savedWorkId == workId) ReaderDisclosureState(workId, savedFlags and KNOWN_FLAGS)
        else collapsed(workId)

    fun collapsed(workId: String): ReaderDisclosureState = ReaderDisclosureState(workId)

    /** Accessible name of a header button: which panel, and whether it is open. */
    fun headerLabel(section: ReaderDisclosureSection, expanded: Boolean): String =
        "${section.title}, ${if (expanded) "expanded" else "collapsed"}"

    /**
     * Tags content from TAG67's `storyTagPreview(tags)`. Call it at the default
     * limit of three: the chips, their order, deduplication and the remaining
     * count all come from there, so nothing is re-counted or re-ranked here.
     */
    fun tagsPanel(preview: StoryTagPreview?): ReaderTagsPanel {
        if (preview == null || preview.visible.isEmpty()) {
            return ReaderTagsPanel(visible = emptyList(), moreLabel = null, unavailableMessage = NO_TAGS)
        }
        return ReaderTagsPanel(
            visible = preview.visible,
            moreLabel = if (preview.remainingCount > 0) "+${preview.remainingCount} more" else null,
            unavailableMessage = null,
        )
    }

    /**
     * Story details content from the facts the Info surface already holds. The
     * caller passes `StorySynopsisPolicy.clean(...)`; nothing is fetched, derived
     * or invented here, and the title is deliberately absent so it is not shown
     * twice above the prose.
     */
    fun detailsPanel(
        author: String,
        category: String,
        duration: String?,
        stats: List<ReaderDetailFact> = emptyList(),
        synopsis: String? = null,
    ): ReaderDetailsPanel {
        val facts = buildList {
            addFact("Author", author)
            addFact("Category", category)
            addFact("Reading time", duration)
            stats.forEach { addFact(it.label, it.value) }
        }
        val text = synopsis?.trim().orEmpty()
        return ReaderDetailsPanel(
            facts = facts,
            synopsis = text,
            unavailableMessage = if (facts.isEmpty() && text.isEmpty()) NO_DETAILS else null,
        )
    }

    /**
     * Chapters preview from the current manifest. Current chapter, its
     * neighbours and the number hidden follow the same rules as Contents; a
     * partial work lists only the pages it has loaded and offers the existing
     * load action instead of a whole-work chapter count.
     */
    fun chaptersPanel(
        chapters: List<Chapter>,
        anchorOrdinal: Long?,
        partial: Boolean = false,
        pagesLoaded: Int = 0,
        pagesTotal: Int = 0,
        series: ReaderSeriesPart? = null,
        window: Int = CHAPTER_WINDOW,
    ): ReaderChaptersPanel {
        val seriesLabel = seriesLabel(series)
        if (chapters.isEmpty()) {
            return ReaderChaptersPanel(
                kind = ReaderChapterKind.None,
                entries = emptyList(),
                knownCount = 0,
                hiddenCount = 0,
                allChaptersLabel = null,
                note = null,
                seriesLabel = seriesLabel,
                loadLabel = null,
                unavailableMessage = NO_CHAPTERS,
            )
        }
        if (partial && pagesTotal > 1 && chapters.size <= 1) {
            return ReaderChaptersPanel(
                kind = ReaderChapterKind.ProviderPages,
                entries = emptyList(),
                knownCount = chapters.size,
                hiddenCount = 0,
                allChaptersLabel = null,
                note = CONTINUOUS_TEXT,
                seriesLabel = seriesLabel,
                loadLabel = null,
                unavailableMessage = null,
            )
        }
        // With no position yet the header shows the first chapter, so that is
        // the current one here too rather than three unread rows.
        val position = anchorOrdinal ?: chapters.first().firstOrdinal
        val all = chapters.map { chapter ->
            val state = chapterState(position, chapter.firstOrdinal, chapter.blockCount)
            val label = "${ReaderChapterKind.Chapters.noun} ${chapter.index + 1}"
            ReaderChapterEntry(
                index = chapter.index,
                label = label,
                title = chapter.title,
                state = state,
                isCurrent = state == ChapterState.Current,
                spoken = spoken(label, chapter.title, state),
            )
        }
        val half = window.coerceAtLeast(0)
        val span = half * 2 + 1
        val currentIndex = currentOf(chapters, position)
        val current = all.indexOfFirst { it.index == currentIndex }.coerceAtLeast(0)
        val entries = if (all.size <= span) {
            all
        } else {
            val start = (current - half).coerceIn(0, all.size - span)
            all.subList(start, start + span)
        }
        val hidden = all.size - entries.size
        val stillLoading = partial && pagesTotal > pagesLoaded
        val note = buildList {
            if (partial && pagesTotal > 0) add("Loaded $pagesLoaded of $pagesTotal pages.")
        }.joinToString(" ").ifEmpty { null }
        return ReaderChaptersPanel(
            kind = ReaderChapterKind.Chapters,
            entries = entries,
            knownCount = all.size,
            hiddenCount = hidden,
            allChaptersLabel = when {
                hidden <= 0 -> null
                partial -> "All loaded chapters"
                else -> "All chapters (${all.size})"
            },
            note = note,
            seriesLabel = seriesLabel,
            loadLabel = if (stillLoading) "Load next page" else null,
            unavailableMessage = null,
        )
    }

    /** "Part 2 of 5", and only when both numbers came from a confirmed series. */
    private fun seriesLabel(series: ReaderSeriesPart?): String? {
        if (series == null) return null
        if (series.number < 1 || series.count < series.number) return null
        return "Part ${series.number} of ${series.count}"
    }

    private fun currentOf(chapters: List<Chapter>, position: Long): Long =
        (chapters.lastOrNull { it.firstOrdinal <= position } ?: chapters.first()).index

    private fun spoken(label: String, title: String, state: ChapterState): String = when (state) {
        ChapterState.Finished -> "$label, $title, finished"
        ChapterState.Current -> "$label, $title, current chapter"
        ChapterState.Unread -> "$label, $title, unread"
    }

    private fun MutableList<ReaderDetailFact>.addFact(label: String, value: String?) {
        val cleanLabel = label.trim()
        val cleanValue = value?.trim().orEmpty()
        if (cleanLabel.isEmpty() || cleanValue.isEmpty()) return
        if (any { it.label.equals(cleanLabel, ignoreCase = true) }) return
        add(ReaderDetailFact(cleanLabel, cleanValue))
    }
}
