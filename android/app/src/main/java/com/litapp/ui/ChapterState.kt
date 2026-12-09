package com.litapp.ui

/** How far a reader has got in one chapter, from the stored position. */
enum class ChapterState { Unread, Current, Finished }

/**
 * A chapter is finished only when the stored position lies entirely past it. A
 * chapter that starts after the position has not been read yet, and the chapter
 * holding the position is the current one.
 */
fun chapterState(positionOrdinal: Long?, firstOrdinal: Long, blockCount: Long): ChapterState = when {
    positionOrdinal == null -> ChapterState.Unread
    positionOrdinal >= firstOrdinal + blockCount -> ChapterState.Finished
    positionOrdinal < firstOrdinal -> ChapterState.Unread
    else -> ChapterState.Current
}

/** The share of the current chapter that is behind the stored position. */
fun chapterPercent(
    state: ChapterState,
    positionOrdinal: Long?,
    offset: Long,
    blockLength: Long,
    firstOrdinal: Long,
    blockCount: Long,
): Int {
    if (state != ChapterState.Current || positionOrdinal == null || blockCount <= 0) return 0
    val done = positionOrdinal - firstOrdinal
    val fraction = if (blockLength > 0) offset.toDouble() / blockLength.toDouble() else 1.0
    return (((done + fraction) / blockCount.toDouble()) * 100).toInt().coerceIn(0, 100)
}
