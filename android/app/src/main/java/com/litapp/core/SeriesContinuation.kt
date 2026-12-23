package com.litapp.core

import com.litapp.data.ReadingStatus

data class SeriesPartState(
    val item: LiveSeriesItem,
    val partNumber: Int?,
    val status: ReadingStatus,
    val savedOffline: Boolean,
)

data class SeriesProgress(
    val confirmedOrder: Boolean,
    val partsTotal: Int,
    val partsCompleted: Int,
    val partsStarted: Int,
    val nextUnread: LiveSeriesItem?,
    val nextUnreadPartNumber: Int?,
    val missingPartNumber: Int?,
    val complete: Boolean,
    val unknown: Boolean,
    val parts: List<SeriesPartState> = emptyList(),
)

internal fun seriesWorkId(item: LiveSeriesItem): String = "lit:${item.slug}"

/** Confirmed order needs an explicit non-empty order with at least one resolvable item. */
internal fun hasConfirmedSeriesOrder(series: LiveSeriesInfo): Boolean =
    series.order.isNotEmpty() &&
        series.items.isNotEmpty() &&
        series.order.any { id -> series.items.any { it.id == id } }

internal fun confirmedSeriesPartNumber(series: LiveSeriesInfo, currentId: Int): Int? {
    if (!hasConfirmedSeriesOrder(series)) return null
    val index = series.order.indexOf(currentId)
    return if (index >= 0) index + 1 else null
}

/** Direct sequence successor using confirmed order only; never guesses from item order. */
internal fun seriesNextPart(series: LiveSeriesInfo, currentId: Int): LiveSeriesItem? {
    if (!hasConfirmedSeriesOrder(series)) return null
    val index = series.order.indexOf(currentId)
    if (index < 0) return null
    val nextId = series.order.getOrNull(index + 1) ?: return null
    return series.items.firstOrNull { it.id == nextId }
}

internal fun seriesProgress(
    series: LiveSeriesInfo,
    statusByWorkId: (String) -> ReadingStatus,
    savedIds: Set<String> = emptySet(),
    currentId: Int? = null,
): SeriesProgress {
    if (!hasConfirmedSeriesOrder(series)) {
        return SeriesProgress(
            confirmedOrder = false,
            partsTotal = 0,
            partsCompleted = 0,
            partsStarted = 0,
            nextUnread = null,
            nextUnreadPartNumber = null,
            missingPartNumber = null,
            complete = false,
            unknown = true,
        )
    }
    val itemsById = series.items.associateBy { it.id }
    val parts = mutableListOf<SeriesPartState>()
    var missingPartNumber: Int? = null
    var completed = 0
    var started = 0
    series.order.forEachIndexed { index, id ->
        val item = itemsById[id]
        if (item == null) {
            if (missingPartNumber == null) missingPartNumber = index + 1
            return@forEachIndexed
        }
        val status = statusByWorkId(seriesWorkId(item))
        if (status == ReadingStatus.Completed) completed += 1
        if (status != ReadingStatus.Unread) started += 1
        parts += SeriesPartState(
            item = item,
            partNumber = index + 1,
            status = status,
            savedOffline = seriesWorkId(item) in savedIds,
        )
    }
    val currentUnknown = currentId != null && currentId !in series.order
    var nextUnread: LiveSeriesItem? = null
    var nextUnreadPartNumber: Int? = null
    if (!currentUnknown) {
        val start = if (currentId == null) 0 else series.order.indexOf(currentId) + 1
        var index = start
        while (index < series.order.size) {
            val id = series.order[index]
            val item = itemsById[id]
            if (item == null) {
                if (missingPartNumber == null) missingPartNumber = index + 1
                break
            }
            if (statusByWorkId(seriesWorkId(item)) != ReadingStatus.Completed) {
                nextUnread = item
                nextUnreadPartNumber = index + 1
                break
            }
            index += 1
        }
    }
    val allCompleted = missingPartNumber == null &&
        series.order.isNotEmpty() &&
        completed == series.order.size
    return SeriesProgress(
        confirmedOrder = true,
        partsTotal = series.order.size,
        partsCompleted = completed,
        partsStarted = started,
        nextUnread = if (currentUnknown) null else nextUnread,
        nextUnreadPartNumber = if (currentUnknown) null else nextUnreadPartNumber,
        missingPartNumber = missingPartNumber,
        complete = !currentUnknown && allCompleted,
        unknown = currentUnknown,
        parts = parts,
    )
}

internal fun seriesNextUnread(
    series: LiveSeriesInfo,
    currentId: Int?,
    statusByWorkId: (String) -> ReadingStatus,
    savedIds: Set<String> = emptySet(),
): SeriesProgress = seriesProgress(series, statusByWorkId, savedIds, currentId)

/** Merge cached series details with the submission's embedded series without guessing order. */
internal fun effectiveSeriesInfo(
    submissionSeries: LiveSeriesInfo,
    cached: LiveSeriesInfo?,
): LiveSeriesInfo {
    val candidates = listOfNotNull(cached, submissionSeries)
    val order = candidates.firstOrNull { it.order.isNotEmpty() }?.order.orEmpty()
    val items = (cached?.items.orEmpty() + submissionSeries.items).distinctBy { it.id }
    return LiveSeriesInfo(
        id = submissionSeries.id,
        title = cached?.title?.takeIf { it.isNotBlank() } ?: submissionSeries.title,
        url = cached?.url?.takeIf { it.isNotBlank() } ?: submissionSeries.url,
        order = order,
        items = items,
    )
}
