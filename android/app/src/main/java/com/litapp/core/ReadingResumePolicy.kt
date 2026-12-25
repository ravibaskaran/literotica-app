package com.litapp.core

import com.litapp.data.Anchor
import com.litapp.data.Located
import com.litapp.data.ReadingEstimate
import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.readingStatusFromRow

/** Local resume ordering source only. Website private history is never an input. */
enum class ResumeSource { LocalQueue, LocalHistory }

/** Whether the local work can still be opened. */
enum class ResumeWorkAvailability { Available, Deleted, Unavailable }

/** Explicit fallback when the stored passage cannot be resumed verbatim. */
enum class ResumeFallback { None, ChangedRevision, Deleted, Unavailable }

/** What a one-tap Resume action should do. */
enum class ResumeDecision { OpenPassage, OpenStart, Unavailable }

/**
 * A passage in stable text coordinates (revision, paragraph ordinal, UTF-16
 * offset), so reflow and app restart never depend on screen page numbers.
 */
data class ResumePosition(
    val revisionId: Long,
    val ordinal: Long,
    val utf16Offset: Long = 0L,
    val updatedAt: Long? = null,
    /** False for auto-restored placeholders that the reader never chose or committed. */
    val intentional: Boolean = true,
    /** True when reflow/relocation mapped the original anchor to a nearby passage. */
    val relocated: Boolean = false,
    /** Revision the reader originally saved when relocated from an older copy. */
    val savedRevisionId: Long? = null,
) {
    val isUsable: Boolean get() = ordinal >= 0L && utf16Offset >= 0L
}

data class ResumePositionChoice(
    val position: ResumePosition?,
    val fallback: ResumeFallback,
    val message: String?,
)

/** One local resume model for Library and Account. */
data class ReadingResumeEntry(
    val workId: String,
    val title: String,
    val author: String,
    val status: ReadingStatus,
    val passage: ResumePosition?,
    val progressPercent: Int?,
    val remainingMinutes: Int?,
    val partialIncomplete: Boolean,
    val fallback: ResumeFallback,
    val fallbackMessage: String?,
    val decision: ResumeDecision,
    val resumeLabel: String,
    val source: ResumeSource = ResumeSource.LocalHistory,
) {
    val resumable: Boolean get() = decision != ResumeDecision.Unavailable
}

data class ResumeFallbackNotice(
    val workId: String,
    val title: String,
    val fallback: ResumeFallback,
    val message: String,
)

/** Ordered resumable entries plus explicit notices for excluded items. */
data class ReadingResumeModel(
    val entries: List<ReadingResumeEntry>,
    val excluded: List<ResumeFallbackNotice>,
)

internal const val RESUME_LABEL = "Resume"
internal const val RESUME_START_LABEL = "Start from beginning"
internal const val RESUME_UNAVAILABLE_LABEL = "Unavailable"
internal const val RESUME_REVISION_CHANGED_MESSAGE =
    "This story was updated since you saved your place."
internal const val RESUME_POSITION_UNAVAILABLE_MESSAGE =
    "Your saved passage isn't available in this copy."
internal const val RESUME_DELETED_MESSAGE = "This story was deleted and can't be resumed."
internal const val RESUME_UNAVAILABLE_MESSAGE = "This story isn't available to resume."

/**
 * Maps the persisted anchor plus any reflow/revision locate result into a
 * revision-aware passage. [currentRevisionId] is the copy the reader would open.
 */
internal fun resumePositionFromAnchor(
    anchor: Anchor?,
    located: Located? = null,
    currentRevisionId: Long,
    updatedAt: Long? = null,
): ResumePosition? {
    if (anchor == null) return null
    val mapped = located?.takeIf { candidate ->
        candidate.resolution != "not_found" &&
            candidate.ordinal >= 0L &&
            candidate.offset >= 0L
    }
    return if (mapped != null && currentRevisionId > 0L) {
        ResumePosition(
            revisionId = currentRevisionId,
            ordinal = mapped.ordinal,
            utf16Offset = mapped.offset,
            updatedAt = updatedAt,
            intentional = true,
            relocated = mapped.resolution != "exact",
            savedRevisionId = anchor.revisionId,
        )
    } else {
        ResumePosition(
            revisionId = anchor.revisionId,
            ordinal = anchor.ordinal,
            utf16Offset = anchor.utf16Offset,
            updatedAt = updatedAt,
            intentional = true,
            relocated = false,
            savedRevisionId = anchor.revisionId,
        )
    }
}

/** Fallback when only the reading-state row is available and no anchor is loaded. */
internal fun resumePositionFromState(
    state: ReadingStateRow?,
    revisionId: Long,
): ResumePosition? {
    val ordinal = state?.positionOrdinal ?: return null
    if (ordinal < 0L) return null
    return ResumePosition(
        revisionId = revisionId,
        ordinal = ordinal,
        utf16Offset = 0L,
        updatedAt = state.positionUpdatedAt,
        intentional = true,
        relocated = false,
        savedRevisionId = revisionId,
    )
}

/**
 * Chooses the last intentional passage that is valid for the current copy.
 * Non-intentional auto-restore candidates are ignored; a relocated passage from
 * an older revision is returned with an explicit changed-revision fallback.
 */
internal fun chooseLastIntentionalPassage(
    currentRevisionId: Long,
    blockCount: Long,
    candidates: List<ResumePosition>,
): ResumePositionChoice {
    val intentional = candidates.filter { it.intentional && it.isUsable }
    if (intentional.isEmpty()) {
        return ResumePositionChoice(null, ResumeFallback.None, null)
    }
    val valid = intentional.filter { candidate ->
        val revisionMatches = currentRevisionId <= 0L ||
            candidate.revisionId <= 0L ||
            candidate.revisionId == currentRevisionId
        val ordinalValid = blockCount <= 0L || candidate.ordinal in 0 until blockCount
        revisionMatches && ordinalValid
    }
    val chosen = valid.withIndex().maxWithOrNull(
        compareBy<IndexedValue<ResumePosition>> { it.value.updatedAt ?: Long.MIN_VALUE }
            .thenBy { it.index },
    )?.value
    if (chosen != null) {
        val savedRevision = chosen.savedRevisionId ?: chosen.revisionId
        val changedRevision = currentRevisionId > 0L &&
            savedRevision > 0L &&
            savedRevision != currentRevisionId
        return if (changedRevision) {
            ResumePositionChoice(chosen, ResumeFallback.ChangedRevision, RESUME_REVISION_CHANGED_MESSAGE)
        } else {
            ResumePositionChoice(chosen, ResumeFallback.None, null)
        }
    }
    val revisionChanged = currentRevisionId > 0L && intentional.any { candidate ->
        val savedRevision = candidate.savedRevisionId ?: candidate.revisionId
        savedRevision > 0L && savedRevision != currentRevisionId
    }
    return if (revisionChanged) {
        ResumePositionChoice(null, ResumeFallback.ChangedRevision, RESUME_REVISION_CHANGED_MESSAGE)
    } else {
        ResumePositionChoice(null, ResumeFallback.Unavailable, RESUME_POSITION_UNAVAILABLE_MESSAGE)
    }
}

/**
 * Builds one resume entry from local work metadata, reading state, stored
 * position and estimate. Returns null when the work is not in progress.
 * Progress and remaining time are only reported when the passage supports them.
 */
internal fun readingResumeEntry(
    work: Work?,
    state: ReadingStateRow? = null,
    position: ResumePosition? = null,
    estimate: ReadingEstimate? = null,
    partialIncomplete: Boolean = false,
    availability: ResumeWorkAvailability = ResumeWorkAvailability.Available,
    source: ResumeSource = ResumeSource.LocalHistory,
    fallbackTitle: String = "",
    fallbackAuthor: String = "",
): ReadingResumeEntry? {
    val status = state?.let(::readingStatusFromRow) ?: ReadingStatus.Unread
    if (status != ReadingStatus.InProgress) return null
    val workId = state?.workId?.takeIf { it.isNotBlank() } ?: work?.id?.takeIf { it.isNotBlank() } ?: return null
    val title = work?.title?.takeIf { it.isNotBlank() }
        ?: fallbackTitle.trim().takeIf { it.isNotBlank() }
        ?: workId
    val author = work?.author?.takeIf { it.isNotBlank() }
        ?: fallbackAuthor.trim()

    fun fallbackEntry(fallback: ResumeFallback, message: String) = ReadingResumeEntry(
        workId = workId,
        title = title,
        author = author,
        status = status,
        passage = null,
        progressPercent = null,
        remainingMinutes = null,
        partialIncomplete = partialIncomplete,
        fallback = fallback,
        fallbackMessage = message,
        decision = ResumeDecision.Unavailable,
        resumeLabel = RESUME_UNAVAILABLE_LABEL,
        source = source,
    )

    if (availability == ResumeWorkAvailability.Deleted) {
        return fallbackEntry(ResumeFallback.Deleted, RESUME_DELETED_MESSAGE)
    }
    if (availability == ResumeWorkAvailability.Unavailable || work == null) {
        return fallbackEntry(ResumeFallback.Unavailable, RESUME_UNAVAILABLE_MESSAGE)
    }

    val choice = if (position == null) {
        ResumePositionChoice(null, ResumeFallback.Unavailable, RESUME_POSITION_UNAVAILABLE_MESSAGE)
    } else {
        chooseLastIntentionalPassage(
            currentRevisionId = work.revisionId,
            blockCount = work.blockCount,
            candidates = listOf(position),
        )
    }
    val fallback = when {
        choice.fallback != ResumeFallback.None -> choice.fallback
        choice.position == null -> ResumeFallback.Unavailable
        else -> ResumeFallback.None
    }
    val message = choice.message ?: when (fallback) {
        ResumeFallback.ChangedRevision -> RESUME_REVISION_CHANGED_MESSAGE
        ResumeFallback.Deleted -> RESUME_DELETED_MESSAGE
        ResumeFallback.Unavailable -> RESUME_POSITION_UNAVAILABLE_MESSAGE
        ResumeFallback.None -> null
    }
    val passage = choice.position
    val decision = when {
        passage != null -> ResumeDecision.OpenPassage
        fallback == ResumeFallback.ChangedRevision -> ResumeDecision.OpenStart
        else -> ResumeDecision.Unavailable
    }
    val label = when (decision) {
        ResumeDecision.OpenPassage -> RESUME_LABEL
        ResumeDecision.OpenStart -> RESUME_START_LABEL
        ResumeDecision.Unavailable -> RESUME_UNAVAILABLE_LABEL
    }

    val blockCountForProgress = work.blockCount.takeIf { it > 0L }
        ?: state?.positionBlockCount?.takeIf { it > 0L }
    val progressPercent = if (
        passage != null &&
        fallback == ResumeFallback.None &&
        !partialIncomplete &&
        blockCountForProgress != null &&
        passage.ordinal in 0 until blockCountForProgress
    ) {
        (((passage.ordinal + 1L) * 100L) / blockCountForProgress).coerceIn(0L, 100L).toInt()
    } else {
        null
    }
    val remainingMinutes = if (
        progressPercent != null &&
        fallback == ResumeFallback.None &&
        !partialIncomplete &&
        status == ReadingStatus.InProgress
    ) {
        estimate?.remainingMinutes?.takeIf { it >= 0 }
    } else {
        null
    }

    return ReadingResumeEntry(
        workId = workId,
        title = title,
        author = author,
        status = status,
        passage = passage,
        progressPercent = progressPercent,
        remainingMinutes = remainingMinutes,
        partialIncomplete = partialIncomplete,
        fallback = fallback,
        fallbackMessage = message,
        decision = decision,
        resumeLabel = label,
        source = source,
    )
}

/**
 * Orders unique resumable works queue-first then local-history order. Deleted
 * and unavailable entries are excluded with an explicit fallback notice; entries
 * outside the supplied local ids are never included (website history is not read).
 */
internal fun buildReadingResumeModel(
    localQueueIds: List<String>,
    localHistoryIds: List<String>,
    entriesByWorkId: Map<String, ReadingResumeEntry>,
): ReadingResumeModel {
    val ordered = LinkedHashSet<String>()
    localQueueIds.forEach { id -> if (id.isNotBlank()) ordered += id }
    localHistoryIds.forEach { id -> if (id.isNotBlank()) ordered += id }
    val entries = mutableListOf<ReadingResumeEntry>()
    val excluded = mutableListOf<ResumeFallbackNotice>()
    ordered.forEach { workId ->
        val entry = entriesByWorkId[workId] ?: return@forEach
        if (entry.status != ReadingStatus.InProgress) return@forEach
        if (!entry.resumable || entry.decision == ResumeDecision.Unavailable) {
            val fallback = entry.fallback.takeIf { it != ResumeFallback.None } ?: ResumeFallback.Unavailable
            excluded += ResumeFallbackNotice(
                workId = entry.workId,
                title = entry.title,
                fallback = fallback,
                message = entry.fallbackMessage ?: RESUME_UNAVAILABLE_MESSAGE,
            )
        } else {
            entries += entry
        }
    }
    return ReadingResumeModel(entries = entries, excluded = excluded)
}
