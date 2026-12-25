package com.litapp.core

import com.litapp.data.ReadingStatus

/**
 * Reader evidence at the end of a work. A rendered display page or a loaded
 * provider page is never treated as the end of the work, and page numbers are
 * never series instalments.
 */
enum class SeriesEndBoundary {
    VerifiedWorkEnd,
    DisplayPageBoundary,
    ProviderPageBoundary,
    NotAtEnd,
}

enum class SeriesEndReason {
    OfferNextPart,
    NotAtVerifiedEnd,
    DisplayPageBoundary,
    ProviderPageBoundary,
    NotInSeries,
    SeriesOrderUnknown,
    CurrentPartNotFound,
    GapBeforeNextPart,
    LastWork,
    RemainingPartsCompleted,
}

data class SeriesEndTarget(
    val workId: String,
    val submissionId: Int,
    val title: String,
    val slug: String,
    val partNumber: Int,
    val totalParts: Int,
    val savedOffline: Boolean = false,
    /** True when the target was explicitly marked unread and is still offered. */
    val manuallyUnread: Boolean = false,
)

/**
 * Offer-only result. Callers may render an opt-in action; this model never
 * auto-advances, auto-saves or marks the next work read.
 */
data class SeriesEndContinuationResult(
    val offer: Boolean,
    val reason: SeriesEndReason,
    val target: SeriesEndTarget? = null,
    val currentPartNumber: Int? = null,
    val totalParts: Int? = null,
    val missingPartNumber: Int? = null,
    val message: String? = null,
)

internal const val SERIES_END_NOT_VERIFIED_MESSAGE = "Reach the verified end of this work to continue the series."
internal const val SERIES_END_DISPLAY_PAGE_MESSAGE = "This is the end of a display page, not the end of the work."
internal const val SERIES_END_PROVIDER_PAGE_MESSAGE = "More provider pages still need to load before the end is verified."
internal const val SERIES_END_NOT_IN_SERIES_MESSAGE = "This work isn't part of a known series."
internal const val SERIES_END_ORDER_UNKNOWN_MESSAGE = "Series order isn't available, so the next part can't be offered."
internal const val SERIES_END_CURRENT_UNKNOWN_MESSAGE = "This part isn't in the known series order."
internal const val SERIES_END_LAST_WORK_MESSAGE = "This is the last part in the series."
internal const val SERIES_END_REMAINING_COMPLETED_MESSAGE = "All later parts are already marked completed."

/**
 * Maps reader page/block evidence to an end boundary. Only the final block of a
 * complete revision (or a partial revision whose provider pages are all loaded)
 * is a verified work end. A display page edge or unloaded provider pages stop
 * short of offering the next instalment.
 */
internal fun seriesEndBoundary(
    partial: Boolean,
    pagesDone: Int,
    pagesTotal: Int,
    blockCount: Long,
    visibleOrdinal: Long?,
    atDisplayPageEnd: Boolean = false,
): SeriesEndBoundary {
    if (blockCount <= 0L || visibleOrdinal == null) {
        return if (atDisplayPageEnd) SeriesEndBoundary.DisplayPageBoundary else SeriesEndBoundary.NotAtEnd
    }
    val atFinalBlock = visibleOrdinal == blockCount - 1L
    if (!atFinalBlock) {
        return if (atDisplayPageEnd) SeriesEndBoundary.DisplayPageBoundary else SeriesEndBoundary.NotAtEnd
    }
    val partialIncomplete = isPartialPageRevision(partial, pagesDone, pagesTotal)
    return if (partialIncomplete) {
        SeriesEndBoundary.ProviderPageBoundary
    } else {
        SeriesEndBoundary.VerifiedWorkEnd
    }
}

/**
 * At a verified end, offers the next known unread instalment in confirmed order.
 * Missing parts stop the offer instead of skipping ahead; the last part and an
 * all-completed tail return explicit no-offer reasons. A manually unread target
 * is respected as unread and offered without changing any reading state.
 */
internal fun seriesEndContinuation(
    series: LiveSeriesInfo?,
    currentId: Int,
    boundary: SeriesEndBoundary,
    statusForWorkId: (String) -> ReadingStatus,
    manualUnreadWorkIds: Set<String> = emptySet(),
    savedIds: Set<String> = emptySet(),
): SeriesEndContinuationResult {
    fun noOffer(
        reason: SeriesEndReason,
        message: String,
        currentPartNumber: Int? = null,
        totalParts: Int? = null,
        missingPartNumber: Int? = null,
    ) = SeriesEndContinuationResult(
        offer = false,
        reason = reason,
        target = null,
        currentPartNumber = currentPartNumber,
        totalParts = totalParts,
        missingPartNumber = missingPartNumber,
        message = message,
    )

    when (boundary) {
        SeriesEndBoundary.NotAtEnd -> return noOffer(
            SeriesEndReason.NotAtVerifiedEnd,
            SERIES_END_NOT_VERIFIED_MESSAGE,
        )
        SeriesEndBoundary.DisplayPageBoundary -> return noOffer(
            SeriesEndReason.DisplayPageBoundary,
            SERIES_END_DISPLAY_PAGE_MESSAGE,
        )
        SeriesEndBoundary.ProviderPageBoundary -> return noOffer(
            SeriesEndReason.ProviderPageBoundary,
            SERIES_END_PROVIDER_PAGE_MESSAGE,
        )
        SeriesEndBoundary.VerifiedWorkEnd -> Unit
    }
    if (series == null) {
        return noOffer(SeriesEndReason.NotInSeries, SERIES_END_NOT_IN_SERIES_MESSAGE)
    }
    if (!hasConfirmedSeriesOrder(series)) {
        return noOffer(SeriesEndReason.SeriesOrderUnknown, SERIES_END_ORDER_UNKNOWN_MESSAGE)
    }
    val currentIndex = series.order.indexOf(currentId)
    if (currentIndex < 0) {
        return noOffer(SeriesEndReason.CurrentPartNotFound, SERIES_END_CURRENT_UNKNOWN_MESSAGE)
    }
    val currentPartNumber = currentIndex + 1
    val totalParts = series.order.size
    if (currentIndex == series.order.lastIndex) {
        return noOffer(
            SeriesEndReason.LastWork,
            SERIES_END_LAST_WORK_MESSAGE,
            currentPartNumber = currentPartNumber,
            totalParts = totalParts,
        )
    }
    val itemsById = series.items.associateBy { it.id }
    for (nextIndex in (currentIndex + 1) until series.order.size) {
        val nextId = series.order[nextIndex]
        val item = itemsById[nextId] ?: return noOffer(
            SeriesEndReason.GapBeforeNextPart,
            "Part ${nextIndex + 1} isn't available.",
            currentPartNumber = currentPartNumber,
            totalParts = totalParts,
            missingPartNumber = nextIndex + 1,
        )
        val workId = seriesWorkId(item)
        val manuallyUnread = workId in manualUnreadWorkIds
        val status = if (manuallyUnread) ReadingStatus.Unread else statusForWorkId(workId)
        if (status == ReadingStatus.Completed) continue
        val target = SeriesEndTarget(
            workId = workId,
            submissionId = item.id,
            title = item.title,
            slug = item.slug,
            partNumber = nextIndex + 1,
            totalParts = totalParts,
            savedOffline = workId in savedIds,
            manuallyUnread = manuallyUnread,
        )
        return SeriesEndContinuationResult(
            offer = true,
            reason = SeriesEndReason.OfferNextPart,
            target = target,
            currentPartNumber = currentPartNumber,
            totalParts = totalParts,
        )
    }
    return noOffer(
        SeriesEndReason.RemainingPartsCompleted,
        SERIES_END_REMAINING_COMPLETED_MESSAGE,
        currentPartNumber = currentPartNumber,
        totalParts = totalParts,
    )
}
