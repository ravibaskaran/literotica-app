package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import com.litapp.data.progressFraction
import com.litapp.data.readingStatusFromRow
import java.time.LocalDate
import java.time.temporal.IsoFields
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToLong

const val DEFAULT_INSIGHTS_IDLE_TIMEOUT_MS = 60_000L

/** Matches the existing 220 WPM estimate in ReadingStatus.kt. */
const val FALLBACK_READING_WORDS_PER_MINUTE = 220.0
const val MIN_CALIBRATION_SAMPLES = 5
const val MIN_PACE_SAMPLE_ACTIVE_MS = 30_000L
const val MAX_PACE_SAMPLE_ACTIVE_MS = 4L * 60L * 60L * 1000L
const val MIN_PLAUSIBLE_READING_WPM = 60.0
const val MAX_PLAUSIBLE_READING_WPM = 600.0

enum class ReadingTimeSource { Calibrated, Fallback, Unavailable }

/** Local work metadata and current reading state used to derive insights. */
data class InsightsWork(
    val workId: String,
    val title: String,
    val author: String,
    val category: String,
    val wordCount: Long,
    val status: ReadingStatus = ReadingStatus.Unread,
    val progressFraction: Double? = null,
    val totalComplete: Boolean = true,
)

internal fun insightsWork(work: Work, row: ReadingStateRow? = null): InsightsWork = InsightsWork(
    workId = work.id,
    title = work.title,
    author = work.author,
    category = work.category,
    wordCount = work.wordCount,
    status = if (row != null) readingStatusFromRow(row) else ReadingStatus.Unread,
    progressFraction = if (row != null) progressFraction(row) else null,
    totalComplete = !work.partial,
)

data class OpenReadingSession(
    val workId: String,
    val startedWallMs: Long,
    val startedMonotonicMs: Long,
    val startedProgressFraction: Double?,
    val lastActivityMonotonicMs: Long,
    val activeMs: Long = 0L,
    val foreground: Boolean = true,
)

data class ReadingSession(
    val workId: String,
    val startedWallMs: Long,
    val endedWallMs: Long,
    /** Active elapsed time from a monotonic clock; idle and background gaps are excluded. */
    val activeMs: Long,
    val estimatedWords: Long,
)

/** Opt-in local insights state. It has no network, upload or streak fields by design. */
data class ReadingInsightsState(
    val enabled: Boolean = false,
    val sessions: List<ReadingSession> = emptyList(),
    val openSessions: Map<String, OpenReadingSession> = emptyMap(),
)

internal fun setReadingInsightsEnabled(
    state: ReadingInsightsState,
    enabled: Boolean,
): ReadingInsightsState = when {
    enabled == state.enabled -> state
    enabled -> state.copy(enabled = true)
    else -> state.copy(enabled = false, openSessions = emptyMap())
}

internal fun disableReadingInsights(state: ReadingInsightsState): ReadingInsightsState =
    setReadingInsightsEnabled(state, false)

internal fun resetReadingInsights(state: ReadingInsightsState): ReadingInsightsState =
    state.copy(sessions = emptyList(), openSessions = emptyMap())

internal fun deleteReadingInsightsForWork(state: ReadingInsightsState, workId: String): ReadingInsightsState =
    state.copy(
        sessions = state.sessions.filterNot { it.workId == workId },
        openSessions = state.openSessions - workId,
    )

internal fun deleteAllReadingInsights(state: ReadingInsightsState): ReadingInsightsState =
    ReadingInsightsState(enabled = false)

private fun normalizedFraction(value: Double?): Double? =
    if (value != null && value.isFinite() && value in 0.0..1.0) value else null

internal fun beginReadingSession(
    state: ReadingInsightsState,
    workId: String,
    monotonicNowMs: Long,
    wallNowMs: Long,
    startProgressFraction: Double? = null,
): ReadingInsightsState {
    if (!state.enabled || workId.isBlank()) return state
    if (state.openSessions.containsKey(workId)) return state
    val monotonic = monotonicNowMs.coerceAtLeast(0L)
    val open = OpenReadingSession(
        workId = workId,
        startedWallMs = wallNowMs,
        startedMonotonicMs = monotonic,
        startedProgressFraction = normalizedFraction(startProgressFraction),
        lastActivityMonotonicMs = monotonic,
        foreground = true,
    )
    return state.copy(openSessions = state.openSessions + (workId to open))
}

private fun activeDelta(nowMs: Long, lastActivityMs: Long, idleTimeoutMs: Long): Long {
    val delta = nowMs - lastActivityMs
    return if (delta > 0L && delta <= idleTimeoutMs) delta else 0L
}

private fun advanceOpenSession(
    open: OpenReadingSession,
    monotonicNowMs: Long,
    foreground: Boolean,
    idleTimeoutMs: Long,
): OpenReadingSession {
    val now = maxOf(monotonicNowMs, open.lastActivityMonotonicMs)
    val timeout = idleTimeoutMs.coerceAtLeast(0L)
    if (!foreground) {
        val delta = if (open.foreground) activeDelta(now, open.lastActivityMonotonicMs, timeout) else 0L
        if (delta == 0L && !open.foreground) return open
        return open.copy(
            activeMs = open.activeMs + delta,
            lastActivityMonotonicMs = now,
            foreground = false,
        )
    }
    if (!open.foreground) {
        // Returning to the foreground starts a fresh active interval; background time is never counted.
        return open.copy(lastActivityMonotonicMs = now, foreground = true)
    }
    val delta = activeDelta(now, open.lastActivityMonotonicMs, timeout)
    return open.copy(
        activeMs = open.activeMs + delta,
        lastActivityMonotonicMs = now,
    )
}

internal fun recordReaderActivity(
    state: ReadingInsightsState,
    workId: String,
    monotonicNowMs: Long,
    foreground: Boolean = true,
    idleTimeoutMs: Long = DEFAULT_INSIGHTS_IDLE_TIMEOUT_MS,
): ReadingInsightsState {
    if (!state.enabled) return state
    val open = state.openSessions[workId] ?: return state
    val updated = advanceOpenSession(open, monotonicNowMs, foreground, idleTimeoutMs)
    if (updated == open) return state
    return state.copy(openSessions = state.openSessions + (workId to updated))
}

internal fun pauseReadingSession(
    state: ReadingInsightsState,
    workId: String,
    monotonicNowMs: Long,
    idleTimeoutMs: Long = DEFAULT_INSIGHTS_IDLE_TIMEOUT_MS,
): ReadingInsightsState = recordReaderActivity(
    state = state,
    workId = workId,
    monotonicNowMs = monotonicNowMs,
    foreground = false,
    idleTimeoutMs = idleTimeoutMs,
)

internal fun resumeReadingSession(
    state: ReadingInsightsState,
    workId: String,
    monotonicNowMs: Long,
): ReadingInsightsState = recordReaderActivity(
    state = state,
    workId = workId,
    monotonicNowMs = monotonicNowMs,
    foreground = true,
)

private fun estimateSessionWords(start: Double?, end: Double?, wordCount: Long): Long {
    if (start == null || end == null || wordCount <= 0L || end <= start) return 0L
    return ((end - start) * wordCount.toDouble()).roundToLong().coerceIn(0L, wordCount)
}

private fun safeAdd(base: Long, delta: Long): Long =
    if (delta > Long.MAX_VALUE - base) Long.MAX_VALUE else base + delta

internal fun endReadingSession(
    state: ReadingInsightsState,
    workId: String,
    monotonicNowMs: Long,
    wallNowMs: Long,
    endProgressFraction: Double? = null,
    wordCount: Long = 0L,
    idleTimeoutMs: Long = DEFAULT_INSIGHTS_IDLE_TIMEOUT_MS,
): ReadingInsightsState {
    if (!state.enabled) return state
    val open = state.openSessions[workId] ?: return state
    val settled = advanceOpenSession(open, monotonicNowMs, foreground = true, idleTimeoutMs = idleTimeoutMs)
    val nextOpen = state.openSessions - workId
    if (settled.activeMs <= 0L) {
        return state.copy(openSessions = nextOpen)
    }
    val words = estimateSessionWords(
        start = settled.startedProgressFraction,
        end = normalizedFraction(endProgressFraction),
        wordCount = wordCount,
    )
    // Wall time is only used for period buckets; activeMs is monotonic, so clock changes cannot alter it.
    val endedWall = safeAdd(open.startedWallMs, settled.activeMs)
    val session = ReadingSession(
        workId = settled.workId,
        startedWallMs = open.startedWallMs,
        endedWallMs = endedWall,
        activeMs = settled.activeMs,
        estimatedWords = words,
    )
    return state.copy(
        sessions = state.sessions + session,
        openSessions = nextOpen,
    )
}

data class ReadingPace(
    val wordsPerMinute: Double,
    val source: ReadingTimeSource,
)

/** Returns a valid sample rate in WPM, or null when the sample is too short, long or implausible. */
internal fun paceSampleWordsPerMinute(activeMs: Long, estimatedWords: Long): Double? {
    if (activeMs < MIN_PACE_SAMPLE_ACTIVE_MS || activeMs > MAX_PACE_SAMPLE_ACTIVE_MS) return null
    if (estimatedWords <= 0L) return null
    val wordsPerMinute = estimatedWords.toDouble() * 60_000.0 / activeMs.toDouble()
    return if (wordsPerMinute.isFinite() &&
        wordsPerMinute in MIN_PLAUSIBLE_READING_WPM..MAX_PLAUSIBLE_READING_WPM
    ) {
        wordsPerMinute
    } else {
        null
    }
}

private fun median(sorted: List<Double>): Double {
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
}

/** Calibration needs enough valid local samples; outliers are removed with a median/MAD fence. */
internal fun calibratedWordsPerMinute(state: ReadingInsightsState): Double? {
    if (!state.enabled) return null
    val rates = state.sessions
        .mapNotNull { paceSampleWordsPerMinute(it.activeMs, it.estimatedWords) }
        .sorted()
    if (rates.size < MIN_CALIBRATION_SAMPLES) return null
    val center = median(rates)
    val deviations = rates.map { abs(it - center) }.sorted()
    val mad = median(deviations)
    val spread = maxOf(1.4826 * mad, center * 0.1)
    val lower = center - 3.0 * spread
    val upper = center + 3.0 * spread
    val inliers = rates.filter { it in lower..upper }
    if (inliers.size < MIN_CALIBRATION_SAMPLES) return null
    return median(inliers)
}

internal fun readingPace(state: ReadingInsightsState): ReadingPace {
    val calibrated = calibratedWordsPerMinute(state)
    return if (calibrated != null) {
        ReadingPace(calibrated, ReadingTimeSource.Calibrated)
    } else {
        ReadingPace(FALLBACK_READING_WORDS_PER_MINUTE, ReadingTimeSource.Fallback)
    }
}

data class PersonalReadingEstimate(
    val totalMinutes: Int,
    val remainingMinutes: Int?,
    val source: ReadingTimeSource,
    val wordsPerMinute: Double,
)

private data class EstimateCore(val totalMinutes: Int, val remainingMinutes: Int?)

private fun estimateCore(
    wordCount: Long,
    progressFraction: Double?,
    pace: ReadingPace,
): EstimateCore {
    val total = ceil(wordCount / pace.wordsPerMinute)
        .coerceAtLeast(1.0)
        .coerceAtMost(Int.MAX_VALUE.toDouble())
        .toInt()
    val progress = normalizedFraction(progressFraction)
    val remaining = if (progress != null) {
        ceil(total * (1.0 - progress)).toInt().coerceAtLeast(0)
    } else {
        null
    }
    return EstimateCore(total, remaining)
}

/** Uses calibrated pace when enough valid samples exist, otherwise the existing 220 WPM fallback. */
internal fun estimateReadingTime(
    wordCount: Long,
    progressFraction: Double?,
    state: ReadingInsightsState,
    totalComplete: Boolean = true,
): PersonalReadingEstimate? {
    if (!totalComplete || wordCount <= 0L) return null
    val pace = readingPace(state)
    val core = estimateCore(wordCount, progressFraction, pace)
    return PersonalReadingEstimate(
        totalMinutes = core.totalMinutes,
        remainingMinutes = core.remainingMinutes,
        source = pace.source,
        wordsPerMinute = pace.wordsPerMinute,
    )
}

internal fun estimateReadingTimeForStatus(
    status: ReadingStatus,
    wordCount: Long,
    progressFraction: Double?,
    state: ReadingInsightsState,
    totalComplete: Boolean = true,
): PersonalReadingEstimate? {
    if (status == ReadingStatus.Completed) return null
    val progress = if (status == ReadingStatus.InProgress) progressFraction else null
    return estimateReadingTime(wordCount, progress, state, totalComplete)
}

data class CompletedWorkSummary(
    val workId: String,
    val title: String,
    val author: String,
    val category: String,
)

data class PeriodReadingSummary(
    val key: String,
    val activeMs: Long,
    val estimatedWords: Long,
    val sessionCount: Int,
    val workCount: Int,
)

data class AuthorReadingSummary(
    val author: String,
    val activeMs: Long,
    val estimatedWords: Long,
    val sessionCount: Int,
    val completedWorks: Int,
)

data class CategoryReadingSummary(
    val category: String,
    val activeMs: Long,
    val estimatedWords: Long,
    val sessionCount: Int,
    val completedWorks: Int,
)

data class ReadingInsightsSummary(
    val enabled: Boolean,
    val activeMs: Long,
    val estimatedWords: Long,
    val sessionCount: Int,
    val completedWorks: List<CompletedWorkSummary>,
    val authors: List<AuthorReadingSummary>,
    val categories: List<CategoryReadingSummary>,
    val weekly: List<PeriodReadingSummary>,
    val monthly: List<PeriodReadingSummary>,
)

private class TimeBucket {
    var activeMs: Long = 0L
    var estimatedWords: Long = 0L
    var sessionCount: Int = 0

    fun add(session: ReadingSession) {
        activeMs += session.activeMs
        estimatedWords += session.estimatedWords
        sessionCount += 1
    }
}

private fun localDate(epochMs: Long, zoneOffsetMinutes: Int): LocalDate {
    val offsetMs = zoneOffsetMinutes.toLong() * 60_000L
    return LocalDate.ofEpochDay(Math.floorDiv(epochMs + offsetMs, 86_400_000L))
}

private fun weekKey(epochMs: Long, zoneOffsetMinutes: Int): String {
    val date = localDate(epochMs, zoneOffsetMinutes)
    val year = date.get(IsoFields.WEEK_BASED_YEAR).toString().padStart(4, '0')
    val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR).toString().padStart(2, '0')
    return "$year-W$week"
}

private fun monthKey(epochMs: Long, zoneOffsetMinutes: Int): String {
    val date = localDate(epochMs, zoneOffsetMinutes)
    val year = date.year.toString().padStart(4, '0')
    val month = date.monthValue.toString().padStart(2, '0')
    return "$year-$month"
}

private fun periodSummary(key: String, sessions: List<ReadingSession>): PeriodReadingSummary =
    PeriodReadingSummary(
        key = key,
        activeMs = sessions.sumOf { it.activeMs },
        estimatedWords = sessions.sumOf { it.estimatedWords },
        sessionCount = sessions.size,
        workCount = sessions.map { it.workId }.distinct().size,
    )

internal fun buildReadingInsightsSummary(
    state: ReadingInsightsState,
    works: Map<String, InsightsWork>,
    zoneOffsetMinutes: Int = 0,
): ReadingInsightsSummary {
    if (!state.enabled) {
        return ReadingInsightsSummary(
            enabled = false,
            activeMs = 0L,
            estimatedWords = 0L,
            sessionCount = 0,
            completedWorks = emptyList(),
            authors = emptyList(),
            categories = emptyList(),
            weekly = emptyList(),
            monthly = emptyList(),
        )
    }
    val completedWorks = works.values
        .filter { it.status == ReadingStatus.Completed }
        .map { CompletedWorkSummary(it.workId, it.title, it.author, it.category) }
        .sortedWith(compareBy({ it.title.lowercase() }, { it.workId }))

    val authorTime = mutableMapOf<String, TimeBucket>()
    val categoryTime = mutableMapOf<String, TimeBucket>()
    for (session in state.sessions) {
        val work = works[session.workId] ?: continue
        val author = work.author.trim()
        if (author.isNotEmpty()) {
            authorTime.getOrPut(author) { TimeBucket() }.add(session)
        }
        val category = work.category.trim()
        if (category.isNotEmpty()) {
            categoryTime.getOrPut(category) { TimeBucket() }.add(session)
        }
    }
    val completedByAuthor = completedWorks.groupingBy { it.author.trim() }.eachCount()
    val completedByCategory = completedWorks.groupingBy { it.category.trim() }.eachCount()

    val authorNames = authorTime.keys + completedByAuthor.keys.filter { it.isNotEmpty() }
    val authors = authorNames.map { author ->
        val bucket = authorTime[author]
        AuthorReadingSummary(
            author = author,
            activeMs = bucket?.activeMs ?: 0L,
            estimatedWords = bucket?.estimatedWords ?: 0L,
            sessionCount = bucket?.sessionCount ?: 0,
            completedWorks = completedByAuthor[author] ?: 0,
        )
    }.sortedWith(
        compareByDescending<AuthorReadingSummary> { it.activeMs }
            .thenByDescending { it.estimatedWords }
            .thenBy { it.author.lowercase() },
    )

    val categoryNames = categoryTime.keys + completedByCategory.keys.filter { it.isNotEmpty() }
    val categories = categoryNames.map { category ->
        val bucket = categoryTime[category]
        CategoryReadingSummary(
            category = category,
            activeMs = bucket?.activeMs ?: 0L,
            estimatedWords = bucket?.estimatedWords ?: 0L,
            sessionCount = bucket?.sessionCount ?: 0,
            completedWorks = completedByCategory[category] ?: 0,
        )
    }.sortedWith(
        compareByDescending<CategoryReadingSummary> { it.activeMs }
            .thenByDescending { it.estimatedWords }
            .thenBy { it.category.lowercase() },
    )

    val weekly = state.sessions
        .groupBy { weekKey(it.startedWallMs, zoneOffsetMinutes) }
        .map { (key, sessions) -> periodSummary(key, sessions) }
        .sortedBy { it.key }
    val monthly = state.sessions
        .groupBy { monthKey(it.startedWallMs, zoneOffsetMinutes) }
        .map { (key, sessions) -> periodSummary(key, sessions) }
        .sortedBy { it.key }

    return ReadingInsightsSummary(
        enabled = true,
        activeMs = state.sessions.sumOf { it.activeMs },
        estimatedWords = state.sessions.sumOf { it.estimatedWords },
        sessionCount = state.sessions.size,
        completedWorks = completedWorks,
        authors = authors,
        categories = categories,
        weekly = weekly,
        monthly = monthly,
    )
}

data class QueueTimeEstimate(
    val workId: String,
    val title: String,
    val totalMinutes: Int?,
    val remainingMinutes: Int?,
    val source: ReadingTimeSource,
    val totalComplete: Boolean,
    val status: ReadingStatus,
)

/** Queue estimates honour unread status, incomplete totals and sparse/disabled calibration honestly. */
internal fun queueTimeEstimates(
    queue: List<InsightsWork>,
    state: ReadingInsightsState,
): List<QueueTimeEstimate> {
    val pace = readingPace(state)
    return queue.map { work ->
        if (!work.totalComplete || work.wordCount <= 0L || work.status == ReadingStatus.Completed) {
            QueueTimeEstimate(
                workId = work.workId,
                title = work.title,
                totalMinutes = null,
                remainingMinutes = null,
                source = ReadingTimeSource.Unavailable,
                totalComplete = work.totalComplete,
                status = work.status,
            )
        } else {
            val progress = if (work.status == ReadingStatus.InProgress) {
                normalizedFraction(work.progressFraction)
            } else {
                null
            }
            val core = estimateCore(work.wordCount, progress, pace)
            val remaining = if (work.status == ReadingStatus.Unread) core.totalMinutes else core.remainingMinutes
            QueueTimeEstimate(
                workId = work.workId,
                title = work.title,
                totalMinutes = core.totalMinutes,
                remainingMinutes = remaining,
                source = pace.source,
                totalComplete = true,
                status = work.status,
            )
        }
    }
}
