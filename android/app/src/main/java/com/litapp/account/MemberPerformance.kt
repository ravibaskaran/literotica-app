package com.litapp.account

/** P6-08.4 host-side timing/request accounting helpers (no live measurements claimed). */
internal data class TimingRangeSummary(
    val sampleSize: Int,
    val medianMs: Long?,
    val minMs: Long?,
    val maxMs: Long?,
    val failures: Int,
)

internal fun summarizeTimingRange(samplesMs: List<Long>, failures: Int = 0): TimingRangeSummary {
    val clean = samplesMs.map { it.coerceAtLeast(0L) }
    val median = com.litapp.core.medianMillis(clean)
    return TimingRangeSummary(
        sampleSize = clean.size,
        medianMs = median,
        minMs = clean.minOrNull(),
        maxMs = clean.maxOrNull(),
        failures = failures.coerceAtLeast(0),
    )
}

/** Per-account section request counters, separate from Reader page counters. */
data class MemberSectionRequestCounts(
    val verificationChecks: Int = 0,
    val activityPages: Int = 0,
    val listIndexLoads: Int = 0,
    val listItemPages: Int = 0,
) {
    val total: Int get() = verificationChecks + activityPages + listIndexLoads + listItemPages
}

/** Flags duplicate hydration when the same section is requested again without an explicit refresh. */
internal fun duplicateSectionHydrationCount(requests: List<Pair<String, Boolean>>): Int {
    val implicitSeen = mutableSetOf<String>()
    var duplicates = 0
    requests.forEach { (section, explicit) ->
        if (!explicit && !implicitSeen.add(section)) duplicates += 1
    }
    return duplicates
}

internal fun timingReportLine(label: String, summary: TimingRangeSummary): String =
    "$label: n=${summary.sampleSize}, median=${summary.medianMs ?: "n/a"} ms, " +
        "range=${summary.minMs ?: "n/a"}-${summary.maxMs ?: "n/a"} ms, failures=${summary.failures}"

internal fun requestReportLine(label: String, counts: MemberSectionRequestCounts): String =
    "$label: verification=${counts.verificationChecks}, activity=${counts.activityPages}, " +
        "listIndex=${counts.listIndexLoads}, listItems=${counts.listItemPages}, total=${counts.total}"
