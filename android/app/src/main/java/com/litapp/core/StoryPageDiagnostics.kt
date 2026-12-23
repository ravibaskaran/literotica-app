package com.litapp.core

import kotlin.math.floor

/**
 * Bounded, debug-only structural observer for the approved story-page read path.
 *
 * It records only allowlisted metadata: field presence/type enums, normalized
 * integer positions/counts, equality booleans and a result category. It never
 * accepts or emits prose, raw responses, URLs, headers, account identifiers,
 * story identifiers or hashes, or unnormalized field values.
 */

internal const val MAX_STORY_DIAG_TEXT = 16
internal const val MAX_STORY_DIAG_REPORT_CHARS = 512
internal const val MAX_STORY_DIAG_RECORDS = 16

internal enum class StoryMetaKind { Position, Count }

/**
 * Fixed allowlist of metadata candidates. Only names already read by existing
 * parsers are listed; anything else in a response is ignored and never recorded.
 */
internal enum class StoryMetaCandidate(val key: String, val kind: StoryMetaKind) {
    CurrentPage("current_page", StoryMetaKind.Position),
    ContentPage("content_page", StoryMetaKind.Position),
    Page("page", StoryMetaKind.Position),
    PageNumber("page_number", StoryMetaKind.Position),
    PagesCount("pages_count", StoryMetaKind.Count),
    TotalPages("total_pages", StoryMetaKind.Count),
    LastPage("last_page", StoryMetaKind.Count),
    Pages("pages", StoryMetaKind.Count),
}

/** Pre-extracted primitive shape supplied by the coordinator (no org.json here). */
internal sealed interface StoryMetaValue {
    data object Absent : StoryMetaValue
    data object Null : StoryMetaValue
    data class Text(val value: String) : StoryMetaValue
    data class Integer(val value: Long) : StoryMetaValue
    data class Decimal(val value: Double) : StoryMetaValue
    data class Flag(val value: Boolean) : StoryMetaValue
    data object Other : StoryMetaValue
}

/**
 * Converts a coordinator-extracted primitive into a [StoryMetaValue]. Pass
 * [present] from the response key check and [isNull] from the JSON null check.
 */
internal fun classifyStoryMetaValue(present: Boolean, isNull: Boolean, raw: Any?): StoryMetaValue = when {
    !present -> StoryMetaValue.Absent
    isNull -> StoryMetaValue.Null
    raw is String -> StoryMetaValue.Text(raw)
    raw is Boolean -> StoryMetaValue.Flag(raw)
    raw is Byte || raw is Short || raw is Int || raw is Long ->
        StoryMetaValue.Integer((raw as Number).toLong())
    raw is Float || raw is Double -> StoryMetaValue.Decimal((raw as Number).toDouble())
    else -> StoryMetaValue.Other
}

internal enum class StoryMetaValueType { Absent, Null, String, Integer, Number, Boolean, Other }

internal enum class StoryMetaFieldState { Present, Absent, Malformed, OutOfRange, Unsupported }

internal enum class StoryPageDiagResult { Present, Absent, Malformed, Conflicting, OutOfRange, Unsupported }

internal data class StoryMetaFieldReport(
    val candidate: StoryMetaCandidate,
    val valueType: StoryMetaValueType,
    val state: StoryMetaFieldState,
    /** Normalized position/count when valid and inside 1..MAX_STORY_PAGES. */
    val normalized: Int? = null,
    /** Position fields only: equality against the requested page when normalized. */
    val matchesRequestedPage: Boolean? = null,
)

internal data class StoryPageDiagnosticsReport(
    val requestedPage: Int,
    val fields: List<StoryMetaFieldReport>,
    val conflict: Boolean,
    val result: StoryPageDiagResult,
) {
    /** Stable, bounded line containing only allowlisted enums and integers. */
    fun render(): String {
        val out = StringBuilder()
        out.append("storymeta requested=").append(requestedPage)
            .append(" result=").append(result.name)
            .append(" conflict=").append(conflict)
        fields.forEach { field ->
            out.append(" | ").append(field.candidate.name)
                .append(" type=").append(field.valueType.name)
                .append(" state=").append(field.state.name)
            field.normalized?.let { out.append(" value=").append(it) }
            field.matchesRequestedPage?.let { out.append(" match=").append(it) }
        }
        return out.toString().take(MAX_STORY_DIAG_REPORT_CHARS)
    }
}

internal fun buildStoryPageDiagnostics(
    requestedPage: Int,
    meta: Map<String, StoryMetaValue>,
): StoryPageDiagnosticsReport {
    val safeRequested = requestedPage.takeIf { it in 1..LiteroticaApiClient.MAX_STORY_PAGES } ?: 0
    val fields = StoryMetaCandidate.entries.map { candidate ->
        val value = meta[candidate.key] ?: StoryMetaValue.Absent
        evaluateStoryMetaField(candidate, value, safeRequested)
    }
    val conflict = hasAliasConflict(fields, StoryMetaKind.Position) ||
        hasAliasConflict(fields, StoryMetaKind.Count)
    return StoryPageDiagnosticsReport(
        requestedPage = safeRequested,
        fields = fields,
        conflict = conflict,
        result = classifyStoryPageResult(fields, conflict),
    )
}

private sealed interface ParsedMetaInt {
    data class Valid(val value: Int) : ParsedMetaInt
    data object OutOfRange : ParsedMetaInt
    data object Malformed : ParsedMetaInt
}

private fun evaluateStoryMetaField(
    candidate: StoryMetaCandidate,
    value: StoryMetaValue,
    requestedPage: Int,
): StoryMetaFieldReport {
    val type = when (value) {
        is StoryMetaValue.Absent -> StoryMetaValueType.Absent
        is StoryMetaValue.Null -> StoryMetaValueType.Null
        is StoryMetaValue.Text -> StoryMetaValueType.String
        is StoryMetaValue.Integer -> StoryMetaValueType.Integer
        is StoryMetaValue.Decimal -> StoryMetaValueType.Number
        is StoryMetaValue.Flag -> StoryMetaValueType.Boolean
        StoryMetaValue.Other -> StoryMetaValueType.Other
    }
    if (value is StoryMetaValue.Absent || value is StoryMetaValue.Null) {
        return StoryMetaFieldReport(candidate, type, StoryMetaFieldState.Absent)
    }
    if (value is StoryMetaValue.Flag || value is StoryMetaValue.Other) {
        return StoryMetaFieldReport(candidate, type, StoryMetaFieldState.Unsupported)
    }
    val parsed = parseMetaInteger(value)
    val state = when (parsed) {
        is ParsedMetaInt.Valid -> StoryMetaFieldState.Present
        ParsedMetaInt.OutOfRange -> StoryMetaFieldState.OutOfRange
        ParsedMetaInt.Malformed -> StoryMetaFieldState.Malformed
    }
    val normalized = (parsed as? ParsedMetaInt.Valid)?.value
    val matches = if (candidate.kind == StoryMetaKind.Position && normalized != null) {
        normalized == requestedPage
    } else {
        null
    }
    return StoryMetaFieldReport(candidate, type, state, normalized, matches)
}

private fun parseMetaInteger(value: StoryMetaValue): ParsedMetaInt = when (value) {
    is StoryMetaValue.Integer -> {
        val raw = value.value
        if (raw in 1L..LiteroticaApiClient.MAX_STORY_PAGES.toLong()) {
            ParsedMetaInt.Valid(raw.toInt())
        } else {
            ParsedMetaInt.OutOfRange
        }
    }
    is StoryMetaValue.Decimal -> {
        val raw = value.value
        when {
            !raw.isFinite() || raw != floor(raw) -> ParsedMetaInt.Malformed
            raw < 1.0 || raw > LiteroticaApiClient.MAX_STORY_PAGES.toDouble() -> ParsedMetaInt.OutOfRange
            else -> ParsedMetaInt.Valid(raw.toInt())
        }
    }
    is StoryMetaValue.Text -> parseMetaText(value.value)
    else -> ParsedMetaInt.Malformed
}

private fun parseMetaText(raw: String): ParsedMetaInt {
    if (raw.length > MAX_STORY_DIAG_TEXT) return ParsedMetaInt.Malformed
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ParsedMetaInt.Malformed
    val negative = trimmed.startsWith("-")
    val body = when {
        negative -> trimmed.drop(1)
        trimmed.startsWith("+") -> trimmed.drop(1)
        else -> trimmed
    }
    if (body.isEmpty() || body.any { it !in '0'..'9' }) {
        return ParsedMetaInt.Malformed
    }
    if (body.length > 9) return ParsedMetaInt.OutOfRange
    val magnitude = body.toLongOrNull() ?: return ParsedMetaInt.OutOfRange
    val parsed = if (negative) -magnitude else magnitude
    return if (parsed in 1L..LiteroticaApiClient.MAX_STORY_PAGES.toLong()) {
        ParsedMetaInt.Valid(parsed.toInt())
    } else {
        ParsedMetaInt.OutOfRange
    }
}

private fun hasAliasConflict(
    fields: List<StoryMetaFieldReport>,
    kind: StoryMetaKind,
): Boolean {
    val present = fields.filter {
        it.candidate.kind == kind && it.state != StoryMetaFieldState.Absent
    }
    if (present.size < 2) return false
    val valid = present.filter { it.state == StoryMetaFieldState.Present }
    val invalidCount = present.size - valid.size
    if (valid.mapNotNull { it.normalized }.distinct().size > 1) return true
    return valid.isNotEmpty() && invalidCount > 0
}

private fun classifyStoryPageResult(
    fields: List<StoryMetaFieldReport>,
    conflict: Boolean,
): StoryPageDiagResult {
    val positions = fields.filter {
        it.candidate.kind == StoryMetaKind.Position && it.state != StoryMetaFieldState.Absent
    }
    val counts = fields.filter {
        it.candidate.kind == StoryMetaKind.Count && it.state != StoryMetaFieldState.Absent
    }
    if (positions.isEmpty() && counts.isEmpty()) return StoryPageDiagResult.Absent
    if (conflict) return StoryPageDiagResult.Conflicting
    if (positions.isEmpty()) {
        return when {
            counts.any { it.state == StoryMetaFieldState.Unsupported } -> StoryPageDiagResult.Unsupported
            counts.any { it.state == StoryMetaFieldState.Malformed } -> StoryPageDiagResult.Malformed
            counts.any { it.state == StoryMetaFieldState.OutOfRange } -> StoryPageDiagResult.OutOfRange
            else -> StoryPageDiagResult.Absent
        }
    }
    return when {
        positions.any { it.state == StoryMetaFieldState.Unsupported } -> StoryPageDiagResult.Unsupported
        positions.any { it.state == StoryMetaFieldState.Malformed } -> StoryPageDiagResult.Malformed
        positions.any { it.state == StoryMetaFieldState.OutOfRange } -> StoryPageDiagResult.OutOfRange
        else -> StoryPageDiagResult.Present
    }
}

/**
 * Opt-in bounded observer. Disabled by default; [observe] is a no-op returning
 * null while disabled. It keeps the most recent reports in memory only, with no
 * Android logging dependency, so the coordinator can emit [StoryPageDiagnosticsReport.render]
 * behind a debug-only guard.
 */
internal class StoryPageDiagnosticsObserver(
    maxRecords: Int = MAX_STORY_DIAG_RECORDS,
) {
    private val capacity = maxRecords.coerceIn(1, MAX_STORY_DIAG_RECORDS)
    private val lock = Any()
    private val records = ArrayDeque<StoryPageDiagnosticsReport>(capacity)

    @Volatile
    private var enabledFlag = false

    val enabled: Boolean get() = enabledFlag

    fun setEnabled(value: Boolean) {
        enabledFlag = value
        if (!value) clear()
    }

    fun observe(requestedPage: Int, meta: Map<String, StoryMetaValue>): StoryPageDiagnosticsReport? {
        if (!enabledFlag) return null
        val report = buildStoryPageDiagnostics(requestedPage, meta)
        synchronized(lock) {
            if (records.size >= capacity) records.removeFirst()
            records.addLast(report)
        }
        return report
    }

    fun snapshot(): List<StoryPageDiagnosticsReport> = synchronized(lock) { records.toList() }

    fun clear() {
        synchronized(lock) { records.clear() }
    }
}

/** First/middle/last categories of the story meta coverage table. */
internal enum class StoryPageCategory { First, Middle, Last }

internal data class StoryMetaFieldCoverage(
    val candidate: StoryMetaCandidate,
    val valueType: StoryMetaValueType,
    val state: StoryMetaFieldState,
)

internal data class StoryPageCoverageRow(
    val category: StoryPageCategory,
    /** Null until an owner-approved real read fills the row; never fabricated. */
    val result: StoryPageDiagResult? = null,
    val fieldTypes: List<StoryMetaFieldCoverage> = emptyList(),
) {
    val isUnknown: Boolean get() = result == null && fieldTypes.isEmpty()
}

/** Empty rows only: no observed values are assumed before approved real reads. */
internal val defaultStoryPageCoverage: List<StoryPageCoverageRow> =
    StoryPageCategory.entries.map { StoryPageCoverageRow(it) }

/** Maps one approved real-read report into a coverage row without retaining prose. */
internal fun storyPageCoverageRow(
    category: StoryPageCategory,
    report: StoryPageDiagnosticsReport,
): StoryPageCoverageRow = StoryPageCoverageRow(
    category = category,
    result = report.result,
    fieldTypes = report.fields
        .filter { it.valueType != StoryMetaValueType.Absent }
        .map { StoryMetaFieldCoverage(it.candidate, it.valueType, it.state) },
)
