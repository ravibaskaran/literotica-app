package com.litapp.core

import com.litapp.data.Bookmark
import com.litapp.data.Work

/**
 * A local highlight or note anchored to a paragraph range in one work revision.
 * It intentionally stores offsets and user-authored fields only, never copied prose.
 */
data class Annotation(
    val id: String,
    val workId: String,
    val revisionId: Long,
    val startOrdinal: Long,
    val startUtf16Offset: Long,
    val endOrdinal: Long,
    val endUtf16Offset: Long,
    val color: String,
    val tag: String? = null,
    val note: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

enum class AnnotationValidationError {
    BlankId,
    BlankWorkId,
    InvalidRevision,
    BlankColor,
    InvalidRange,
    DuplicateId,
    NotFound,
    AnchorChanged,
}

enum class AnnotationResolution { Resolved, Unresolved }

enum class AnnotationUnresolvedReason { RevisionChanged, InvalidRange, OutOfBounds }

data class ResolvedAnnotation(
    val annotation: Annotation,
    val resolution: AnnotationResolution,
    val reason: AnnotationUnresolvedReason? = null,
)

internal fun validateAnnotation(annotation: Annotation): AnnotationValidationError? {
    if (annotation.id.isBlank()) return AnnotationValidationError.BlankId
    if (annotation.workId.isBlank()) return AnnotationValidationError.BlankWorkId
    if (annotation.revisionId < 0L) return AnnotationValidationError.InvalidRevision
    if (annotation.color.isBlank()) return AnnotationValidationError.BlankColor
    if (annotation.startOrdinal < 0L || annotation.endOrdinal < 0L ||
        annotation.startUtf16Offset < 0L || annotation.endUtf16Offset < 0L
    ) {
        return AnnotationValidationError.InvalidRange
    }
    if (annotation.endOrdinal < annotation.startOrdinal) return AnnotationValidationError.InvalidRange
    if (annotation.endOrdinal == annotation.startOrdinal &&
        annotation.endUtf16Offset <= annotation.startUtf16Offset
    ) {
        return AnnotationValidationError.InvalidRange
    }
    return null
}

/** Checks the stored offsets against the current revision's block ordinals and lengths. */
internal fun annotationFitsDocument(
    annotation: Annotation,
    blockCount: Long,
    blockLengthAt: (Long) -> Long?,
): Boolean {
    if (blockCount <= 0L) return false
    if (annotation.startOrdinal !in 0 until blockCount || annotation.endOrdinal !in 0 until blockCount) return false
    val startLength = blockLengthAt(annotation.startOrdinal) ?: return false
    val endLength = blockLengthAt(annotation.endOrdinal) ?: return false
    if (startLength < 0L || endLength < 0L) return false
    return annotation.startUtf16Offset <= startLength && annotation.endUtf16Offset <= endLength
}

/** A revision change makes the saved offsets unresolved while retaining the user's note. */
internal fun resolveAnnotation(annotation: Annotation, currentRevisionId: Long): ResolvedAnnotation = when {
    annotation.revisionId != currentRevisionId ->
        ResolvedAnnotation(annotation, AnnotationResolution.Unresolved, AnnotationUnresolvedReason.RevisionChanged)
    validateAnnotation(annotation) != null ->
        ResolvedAnnotation(annotation, AnnotationResolution.Unresolved, AnnotationUnresolvedReason.InvalidRange)
    else -> ResolvedAnnotation(annotation, AnnotationResolution.Resolved)
}

/**
 * Reflow-independent resolution: ordinals and UTF-16 offsets stay valid across
 * layout changes; only revision and document bounds can make an annotation unresolved.
 */
internal fun resolveAnnotationInDocument(
    annotation: Annotation,
    currentRevisionId: Long,
    blockCount: Long,
    blockLengthAt: (Long) -> Long?,
): ResolvedAnnotation {
    val resolved = resolveAnnotation(annotation, currentRevisionId)
    if (resolved.resolution == AnnotationResolution.Unresolved) return resolved
    if (!annotationFitsDocument(annotation, blockCount, blockLengthAt)) {
        return ResolvedAnnotation(annotation, AnnotationResolution.Unresolved, AnnotationUnresolvedReason.OutOfBounds)
    }
    return resolved
}

/** Local annotations and existing bookmarks/notes side by side; edits never disturb the other list. */
data class JournalLibrary(
    val annotations: List<Annotation> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
)

data class AnnotationMutation(
    val library: JournalLibrary,
    val error: AnnotationValidationError? = null,
) {
    val ok: Boolean get() = error == null
}

private fun normalizeAnnotation(annotation: Annotation): Annotation = annotation.copy(
    tag = annotation.tag?.trim()?.takeIf { it.isNotEmpty() },
    note = annotation.note?.trim()?.takeIf { it.isNotEmpty() },
)

internal fun addAnnotation(library: JournalLibrary, annotation: Annotation): AnnotationMutation {
    val normalized = normalizeAnnotation(annotation)
    validateAnnotation(normalized)?.let { return AnnotationMutation(library, it) }
    if (library.annotations.any { it.id == normalized.id }) {
        return AnnotationMutation(library, AnnotationValidationError.DuplicateId)
    }
    return AnnotationMutation(library.copy(annotations = library.annotations + normalized))
}

internal fun editAnnotation(library: JournalLibrary, updated: Annotation): AnnotationMutation {
    val existing = library.annotations.firstOrNull { it.id == updated.id }
        ?: return AnnotationMutation(library, AnnotationValidationError.NotFound)
    if (updated.workId != existing.workId || updated.revisionId != existing.revisionId) {
        return AnnotationMutation(library, AnnotationValidationError.AnchorChanged)
    }
    val normalized = normalizeAnnotation(updated)
    validateAnnotation(normalized)?.let { return AnnotationMutation(library, it) }
    val stored = normalized.copy(
        createdAt = existing.createdAt,
        updatedAt = maxOf(normalized.updatedAt, existing.updatedAt, existing.createdAt),
    )
    return AnnotationMutation(
        library.copy(annotations = library.annotations.map { if (it.id == updated.id) stored else it }),
    )
}

internal fun deleteAnnotation(library: JournalLibrary, annotationId: String): JournalLibrary =
    library.copy(annotations = library.annotations.filterNot { it.id == annotationId })

internal fun deleteBookmark(library: JournalLibrary, bookmarkId: Long): JournalLibrary =
    library.copy(bookmarks = library.bookmarks.filterNot { it.id == bookmarkId })

/** Legacy annotation shape that may have contained a copied excerpt; the excerpt is dropped on migration. */
data class LegacyAnnotationRecord(
    val id: String,
    val workId: String,
    val revisionId: Long,
    val startOrdinal: Long,
    val startUtf16Offset: Long,
    val endOrdinal: Long,
    val endUtf16Offset: Long,
    val color: String,
    val tag: String? = null,
    val note: String? = null,
    val excerpt: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class AnnotationMigrationResult(
    val library: JournalLibrary,
    val migratedCount: Int,
    val skippedCount: Int,
    val droppedProseCount: Int,
)

internal fun migrateLegacyAnnotations(
    library: JournalLibrary,
    legacy: List<LegacyAnnotationRecord>,
): AnnotationMigrationResult {
    var migrated = 0
    var skipped = 0
    var droppedProse = 0
    val annotations = library.annotations.toMutableList()
    val existingIds = annotations.map { it.id }.toMutableSet()
    for (record in legacy) {
        if (!record.excerpt.isNullOrBlank()) droppedProse += 1
        if (record.id in existingIds) {
            skipped += 1
            continue
        }
        val annotation = normalizeAnnotation(
            Annotation(
                id = record.id,
                workId = record.workId,
                revisionId = record.revisionId,
                startOrdinal = record.startOrdinal,
                startUtf16Offset = record.startUtf16Offset,
                endOrdinal = record.endOrdinal,
                endUtf16Offset = record.endUtf16Offset,
                color = record.color,
                tag = record.tag,
                note = record.note,
                createdAt = record.createdAt,
                updatedAt = record.updatedAt,
            ),
        )
        if (validateAnnotation(annotation) != null) {
            skipped += 1
            continue
        }
        annotations += annotation
        existingIds += annotation.id
        migrated += 1
    }
    return AnnotationMigrationResult(
        library = library.copy(annotations = annotations),
        migratedCount = migrated,
        skippedCount = skipped,
        droppedProseCount = droppedProse,
    )
}

data class JournalSeriesMeta(val id: String, val title: String)

data class JournalWorkMeta(
    val workId: String,
    val title: String,
    val author: String,
    val revisionId: Long? = null,
    val series: JournalSeriesMeta? = null,
) {
    companion object {
        fun from(work: Work, series: JournalSeriesMeta? = null): JournalWorkMeta = JournalWorkMeta(
            workId = work.id,
            title = work.title,
            author = work.author,
            revisionId = work.revisionId,
            series = series,
        )
    }
}

enum class JournalEntryKind { Highlight, Bookmark }

/** One searchable/exportable journal item made of user notes, metadata and anchor offsets only. */
data class JournalEntry(
    val kind: JournalEntryKind,
    val id: String,
    val workId: String,
    val workTitle: String,
    val author: String,
    val seriesId: String?,
    val seriesTitle: String?,
    val revisionId: Long,
    val startOrdinal: Long,
    val startUtf16Offset: Long,
    val endOrdinal: Long?,
    val endUtf16Offset: Long?,
    val chapterIndex: Long?,
    val chapterTitle: String?,
    val color: String?,
    val tag: String?,
    val userNote: String?,
    val resolved: Boolean,
    val unresolvedReason: AnnotationUnresolvedReason?,
    val createdAt: Long,
    val updatedAt: Long,
)

internal fun buildJournalEntries(
    library: JournalLibrary,
    works: Map<String, JournalWorkMeta>,
    permittedWorkIds: Set<String>? = null,
): List<JournalEntry> {
    val entries = mutableListOf<JournalEntry>()
    for (annotation in library.annotations) {
        if (permittedWorkIds != null && annotation.workId !in permittedWorkIds) continue
        val meta = works[annotation.workId]
        val resolution = if (meta?.revisionId != null) {
            resolveAnnotation(annotation, meta.revisionId)
        } else {
            resolveAnnotation(annotation, annotation.revisionId)
        }
        entries += JournalEntry(
            kind = JournalEntryKind.Highlight,
            id = annotation.id,
            workId = annotation.workId,
            workTitle = meta?.title ?: annotation.workId,
            author = meta?.author.orEmpty(),
            seriesId = meta?.series?.id,
            seriesTitle = meta?.series?.title,
            revisionId = annotation.revisionId,
            startOrdinal = annotation.startOrdinal,
            startUtf16Offset = annotation.startUtf16Offset,
            endOrdinal = annotation.endOrdinal,
            endUtf16Offset = annotation.endUtf16Offset,
            chapterIndex = null,
            chapterTitle = null,
            color = annotation.color,
            tag = annotation.tag,
            userNote = annotation.note,
            resolved = resolution.resolution == AnnotationResolution.Resolved,
            unresolvedReason = resolution.reason,
            createdAt = annotation.createdAt,
            updatedAt = annotation.updatedAt,
        )
    }
    for (bookmark in library.bookmarks) {
        if (permittedWorkIds != null && bookmark.workId !in permittedWorkIds) continue
        val meta = works[bookmark.workId]
        val anchor = bookmark.anchor
        val reason = when {
            anchor.ordinal < 0L || anchor.utf16Offset < 0L -> AnnotationUnresolvedReason.InvalidRange
            meta?.revisionId != null && meta.revisionId != anchor.revisionId ->
                AnnotationUnresolvedReason.RevisionChanged
            else -> null
        }
        entries += JournalEntry(
            kind = JournalEntryKind.Bookmark,
            id = bookmark.id.toString(),
            workId = bookmark.workId,
            workTitle = meta?.title ?: bookmark.workId,
            author = meta?.author.orEmpty(),
            seriesId = meta?.series?.id,
            seriesTitle = meta?.series?.title,
            revisionId = anchor.revisionId,
            startOrdinal = anchor.ordinal,
            startUtf16Offset = anchor.utf16Offset,
            endOrdinal = null,
            endUtf16Offset = null,
            chapterIndex = bookmark.chapterIndex,
            chapterTitle = bookmark.chapterTitle,
            color = null,
            tag = null,
            userNote = bookmark.note,
            resolved = reason == null,
            unresolvedReason = reason,
            createdAt = bookmark.createdAt,
            updatedAt = bookmark.createdAt,
        )
    }
    return entries.sortedWith(
        compareBy<JournalEntry> { it.workTitle.lowercase() }
            .thenBy { it.workId }
            .thenBy { it.startOrdinal }
            .thenBy { it.startUtf16Offset }
            .thenBy { it.createdAt }
            .thenBy { it.id },
    )
}

data class JournalSearchQuery(
    val text: String = "",
    val workId: String? = null,
    val seriesId: String? = null,
    val tag: String? = null,
)

private fun journalSearchText(entry: JournalEntry): String = listOfNotNull(
    entry.userNote,
    entry.workTitle,
    entry.author,
    entry.seriesTitle,
    entry.tag,
    entry.chapterTitle,
    entry.color,
).joinToString(" ").lowercase()

internal fun searchJournalEntries(
    entries: List<JournalEntry>,
    query: JournalSearchQuery = JournalSearchQuery(),
): List<JournalEntry> {
    val tokens = query.text.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val tag = query.tag?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()
    return entries.filter { entry ->
        (query.workId == null || entry.workId == query.workId) &&
            (query.seriesId == null || entry.seriesId == query.seriesId) &&
            (tag == null || entry.tag?.trim()?.lowercase() == tag) &&
            tokens.all { token -> journalSearchText(entry).contains(token) }
    }
}

data class JournalWorkGroup(
    val workId: String,
    val title: String,
    val author: String,
    val seriesId: String?,
    val seriesTitle: String?,
    val entries: List<JournalEntry>,
) {
    val annotationCount: Int get() = entries.count { it.kind == JournalEntryKind.Highlight }
    val bookmarkCount: Int get() = entries.count { it.kind == JournalEntryKind.Bookmark }
    val noteCount: Int get() = entries.count { !it.userNote.isNullOrBlank() }
    val unresolvedCount: Int get() = entries.count { !it.resolved }
}

data class JournalSeriesGroup(
    val seriesId: String?,
    val seriesTitle: String?,
    val works: List<JournalWorkGroup>,
    val entries: List<JournalEntry>,
) {
    val annotationCount: Int get() = entries.count { it.kind == JournalEntryKind.Highlight }
    val bookmarkCount: Int get() = entries.count { it.kind == JournalEntryKind.Bookmark }
    val noteCount: Int get() = entries.count { !it.userNote.isNullOrBlank() }
    val unresolvedCount: Int get() = entries.count { !it.resolved }
}

internal fun aggregateJournalByWork(
    entries: List<JournalEntry>,
    query: JournalSearchQuery = JournalSearchQuery(),
): List<JournalWorkGroup> = searchJournalEntries(entries, query)
    .groupBy { it.workId }
    .map { (workId, items) ->
        val first = items.first()
        JournalWorkGroup(
            workId = workId,
            title = first.workTitle,
            author = first.author,
            seriesId = first.seriesId,
            seriesTitle = first.seriesTitle,
            entries = items,
        )
    }
    .sortedWith(compareBy<JournalWorkGroup> { it.title.lowercase() }.thenBy { it.workId })

internal fun aggregateJournalBySeries(
    entries: List<JournalEntry>,
    query: JournalSearchQuery = JournalSearchQuery(),
): List<JournalSeriesGroup> = aggregateJournalByWork(entries, query)
    .groupBy { it.seriesId to it.seriesTitle }
    .map { (series, works) ->
        JournalSeriesGroup(
            seriesId = series.first,
            seriesTitle = series.second,
            works = works,
            entries = works.flatMap { it.entries },
        )
    }
    .sortedWith(
        compareBy<JournalSeriesGroup> { it.seriesTitle == null }
            .thenBy { it.seriesTitle?.lowercase().orEmpty() }
            .thenBy { it.seriesId.orEmpty() },
    )

data class JournalExportPreview(
    val entries: List<JournalEntry>,
    val annotationCount: Int,
    val bookmarkCount: Int,
    val resolvedLocationCount: Int,
    val unresolvedLocationCount: Int,
    val noteCount: Int,
    val workCount: Int,
    val seriesCount: Int,
    val excludedCount: Int,
    val sourceExcerptsIncluded: Boolean = false,
    val credentialsIncluded: Boolean = false,
    val privateFeedsIncluded: Boolean = false,
)

data class JournalExportDocument(
    val preview: JournalExportPreview,
    val json: String,
    val formatVersion: Int = 1,
)

sealed interface JournalExportResult {
    data class Completed(val document: JournalExportDocument) : JournalExportResult
    data object Cancelled : JournalExportResult
}

private fun isExportableJournalEntry(entry: JournalEntry): Boolean {
    if (entry.id.isBlank() || entry.workId.isBlank()) return false
    if (entry.revisionId < 0L || entry.startOrdinal < 0L || entry.startUtf16Offset < 0L) return false
    val endOrdinal = entry.endOrdinal
    val endOffset = entry.endUtf16Offset
    if (endOrdinal == null && endOffset == null) return true
    if (endOrdinal == null || endOffset == null) return false
    if (endOrdinal < 0L || endOffset < 0L) return false
    if (endOrdinal < entry.startOrdinal) return false
    if (endOrdinal == entry.startOrdinal && endOffset <= entry.startUtf16Offset) return false
    return true
}

private fun journalExportPreview(
    entries: List<JournalEntry>,
    excludedCount: Int,
): JournalExportPreview = JournalExportPreview(
    entries = entries,
    annotationCount = entries.count { it.kind == JournalEntryKind.Highlight },
    bookmarkCount = entries.count { it.kind == JournalEntryKind.Bookmark },
    resolvedLocationCount = entries.count { it.resolved },
    unresolvedLocationCount = entries.count { !it.resolved },
    noteCount = entries.count { !it.userNote.isNullOrBlank() },
    workCount = entries.map { it.workId }.distinct().size,
    seriesCount = entries.mapNotNull { it.seriesId }.distinct().size,
    excludedCount = excludedCount,
)

internal fun previewJournalExport(
    library: JournalLibrary,
    works: Map<String, JournalWorkMeta>,
    permittedWorkIds: Set<String>? = null,
): JournalExportPreview {
    val all = buildJournalEntries(library, works)
    val permitted = all.filter { entry ->
        isExportableJournalEntry(entry) && (permittedWorkIds == null || entry.workId in permittedWorkIds)
    }
    return journalExportPreview(permitted, excludedCount = all.size - permitted.size)
}

internal fun buildJournalExport(
    library: JournalLibrary,
    works: Map<String, JournalWorkMeta>,
    permittedWorkIds: Set<String>? = null,
    isCancelled: () -> Boolean = { false },
): JournalExportResult {
    if (isCancelled()) return JournalExportResult.Cancelled
    val all = buildJournalEntries(library, works)
    val permitted = mutableListOf<JournalEntry>()
    var excluded = 0
    for (entry in all) {
        if (isCancelled()) return JournalExportResult.Cancelled
        if (isExportableJournalEntry(entry) && (permittedWorkIds == null || entry.workId in permittedWorkIds)) {
            permitted += entry
        } else {
            excluded += 1
        }
    }
    if (isCancelled()) return JournalExportResult.Cancelled
    val preview = journalExportPreview(permitted, excluded)
    val json = renderJournalExportJson(permitted)
    if (isCancelled()) return JournalExportResult.Cancelled
    return JournalExportResult.Completed(JournalExportDocument(preview = preview, json = json))
}

private fun jsonString(value: String): String = buildString {
    append('"')
    for (char in value) {
        when (char) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            else -> if (char < ' ') {
                append("\\u").append(char.code.toString(16).padStart(4, '0'))
            } else {
                append(char)
            }
        }
    }
    append('"')
}

private fun jsonNullableString(value: String?): String = if (value == null) "null" else jsonString(value)

/** Allowlisted JSON: locations, bibliographic metadata and user-authored notes only. */
internal fun renderJournalExportJson(entries: List<JournalEntry>): String {
    val items = entries.joinToString(",") { entry ->
        buildString {
            append("{\"kind\":\"").append(if (entry.kind == JournalEntryKind.Highlight) "highlight" else "bookmark").append("\",")
            append("\"id\":").append(jsonString(entry.id)).append(",")
            append("\"workId\":").append(jsonString(entry.workId)).append(",")
            append("\"workTitle\":").append(jsonString(entry.workTitle)).append(",")
            append("\"author\":").append(jsonString(entry.author)).append(",")
            append("\"seriesId\":").append(jsonNullableString(entry.seriesId)).append(",")
            append("\"seriesTitle\":").append(jsonNullableString(entry.seriesTitle)).append(",")
            append("\"revisionId\":").append(entry.revisionId).append(",")
            append("\"location\":{\"startOrdinal\":").append(entry.startOrdinal)
            append(",\"startUtf16Offset\":").append(entry.startUtf16Offset)
            append(",\"endOrdinal\":").append(entry.endOrdinal?.toString() ?: "null")
            append(",\"endUtf16Offset\":").append(entry.endUtf16Offset?.toString() ?: "null")
            append("},")
            append("\"resolved\":").append(entry.resolved).append(",")
            append("\"unresolvedReason\":").append(jsonNullableString(entry.unresolvedReason?.name)).append(",")
            append("\"color\":").append(jsonNullableString(entry.color)).append(",")
            append("\"tag\":").append(jsonNullableString(entry.tag)).append(",")
            append("\"note\":").append(jsonNullableString(entry.userNote)).append(",")
            append("\"chapterIndex\":").append(entry.chapterIndex?.toString() ?: "null").append(",")
            append("\"chapterTitle\":").append(jsonNullableString(entry.chapterTitle)).append(",")
            append("\"createdAt\":").append(entry.createdAt).append(",")
            append("\"updatedAt\":").append(entry.updatedAt)
            append("}")
        }
    }
    return "{\"version\":1,\"sourceExcerptsIncluded\":false,\"credentialsIncluded\":false," +
        "\"privateFeedsIncluded\":false,\"entries\":[$items]}"
}
