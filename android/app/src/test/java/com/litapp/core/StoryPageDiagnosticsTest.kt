package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryPageDiagnosticsTest {

    @Test
    fun allowedFieldsMapToPresenceAndTypeEnums() {
        val report = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Integer(2),
                "content_page" to StoryMetaValue.Text("2"),
                "page" to StoryMetaValue.Decimal(2.0),
                "page_number" to StoryMetaValue.Flag(true),
                "pages_count" to StoryMetaValue.Integer(4),
                "total_pages" to StoryMetaValue.Text("4"),
                "last_page" to StoryMetaValue.Other,
                "pages" to StoryMetaValue.Null,
                "story_id" to StoryMetaValue.Integer(999999),
                "url" to StoryMetaValue.Text("https://example.invalid/prose"),
            ),
        )
        assertEquals(StoryMetaCandidate.entries.size, report.fields.size)
        val byCandidate = report.fields.associateBy { it.candidate }
        assertEquals(
            StoryMetaValueType.Integer,
            byCandidate.getValue(StoryMetaCandidate.CurrentPage).valueType,
        )
        assertEquals(
            StoryMetaFieldState.Present,
            byCandidate.getValue(StoryMetaCandidate.CurrentPage).state,
        )
        assertEquals(
            StoryMetaValueType.String,
            byCandidate.getValue(StoryMetaCandidate.ContentPage).valueType,
        )
        assertEquals(
            StoryMetaValueType.Number,
            byCandidate.getValue(StoryMetaCandidate.Page).valueType,
        )
        assertEquals(
            StoryMetaValueType.Boolean,
            byCandidate.getValue(StoryMetaCandidate.PageNumber).valueType,
        )
        assertEquals(
            StoryMetaFieldState.Unsupported,
            byCandidate.getValue(StoryMetaCandidate.PageNumber).state,
        )
        assertEquals(
            StoryMetaValueType.Other,
            byCandidate.getValue(StoryMetaCandidate.LastPage).valueType,
        )
        assertEquals(
            StoryMetaFieldState.Unsupported,
            byCandidate.getValue(StoryMetaCandidate.LastPage).state,
        )
        assertEquals(
            StoryMetaValueType.Null,
            byCandidate.getValue(StoryMetaCandidate.Pages).valueType,
        )
        assertEquals(
            StoryMetaFieldState.Absent,
            byCandidate.getValue(StoryMetaCandidate.Pages).state,
        )
        assertTrue(report.fields.none { it.candidate.key == "story_id" || it.candidate.key == "url" })
    }

    @Test
    fun normalizesIntegerStringAndNumberPositions() {
        val report = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Integer(2),
                "content_page" to StoryMetaValue.Text(" 2 "),
                "page" to StoryMetaValue.Decimal(2.0),
                "page_number" to StoryMetaValue.Text("+02"),
                "pages_count" to StoryMetaValue.Integer(5),
                "total_pages" to StoryMetaValue.Decimal(5.0),
                "last_page" to StoryMetaValue.Text("5"),
                "pages" to StoryMetaValue.Text("5"),
            ),
        )
        val byCandidate = report.fields.associateBy { it.candidate }
        listOf(
            StoryMetaCandidate.CurrentPage,
            StoryMetaCandidate.ContentPage,
            StoryMetaCandidate.Page,
            StoryMetaCandidate.PageNumber,
        ).forEach { candidate ->
            val field = byCandidate.getValue(candidate)
            assertEquals(StoryMetaFieldState.Present, field.state)
            assertEquals(2, field.normalized)
            assertEquals(true, field.matchesRequestedPage)
        }
        listOf(
            StoryMetaCandidate.PagesCount,
            StoryMetaCandidate.TotalPages,
            StoryMetaCandidate.LastPage,
            StoryMetaCandidate.Pages,
        ).forEach { candidate ->
            val field = byCandidate.getValue(candidate)
            assertEquals(StoryMetaFieldState.Present, field.state)
            assertEquals(5, field.normalized)
            assertNull(field.matchesRequestedPage)
        }
        assertFalse(report.conflict)
        assertEquals(StoryPageDiagResult.Present, report.result)
    }

    @Test
    fun equalityAgainstRequestedPageIsBoolean() {
        val wrong = buildStoryPageDiagnostics(2, mapOf("current_page" to StoryMetaValue.Integer(3)))
        val wrongField = wrong.fields.first { it.candidate == StoryMetaCandidate.CurrentPage }
        assertEquals(3, wrongField.normalized)
        assertEquals(false, wrongField.matchesRequestedPage)
        assertEquals(StoryPageDiagResult.Present, wrong.result)

        val right = buildStoryPageDiagnostics(3, mapOf("current_page" to StoryMetaValue.Text("3")))
        assertEquals(
            true,
            right.fields.first { it.candidate == StoryMetaCandidate.CurrentPage }.matchesRequestedPage,
        )

        val missing = buildStoryPageDiagnostics(2, emptyMap())
        assertNull(missing.fields.first { it.candidate == StoryMetaCandidate.CurrentPage }.matchesRequestedPage)
    }

    @Test
    fun malformedValuesAreClassifiedWithoutEchoingInput() {
        val prose = "This is private story prose that must never be logged."
        val url = "https://literotica.com/s/secret-story-slug"
        val report = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Text(prose),
                "content_page" to StoryMetaValue.Text("  "),
                "page" to StoryMetaValue.Text("2.5"),
                "page_number" to StoryMetaValue.Text(url),
                "pages_count" to StoryMetaValue.Decimal(2.5),
                "total_pages" to StoryMetaValue.Decimal(Double.NaN),
            ),
        )
        val rendered = report.render()
        assertFalse(rendered.contains(prose))
        assertFalse(rendered.contains(url))
        assertFalse(rendered.contains("secret-story-slug"))
        assertFalse(rendered.contains("private story prose"))

        listOf(
            StoryMetaCandidate.CurrentPage,
            StoryMetaCandidate.ContentPage,
            StoryMetaCandidate.Page,
            StoryMetaCandidate.PageNumber,
        ).forEach { candidate ->
            val field = report.fields.first { it.candidate == candidate }
            assertEquals(StoryMetaFieldState.Malformed, field.state)
            assertNull(field.normalized)
            assertNull(field.matchesRequestedPage)
        }
        assertEquals(
            StoryMetaFieldState.Malformed,
            report.fields.first { it.candidate == StoryMetaCandidate.PagesCount }.state,
        )
        assertEquals(
            StoryMetaFieldState.Malformed,
            report.fields.first { it.candidate == StoryMetaCandidate.TotalPages }.state,
        )
        assertFalse(report.conflict)
        assertEquals(StoryPageDiagResult.Malformed, report.result)
    }

    @Test
    fun outOfRangeValuesAreClassified() {
        val report = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Integer(0),
                "content_page" to StoryMetaValue.Text("-1"),
                "page" to StoryMetaValue.Decimal(1e12),
                "page_number" to StoryMetaValue.Text("9999999999"),
                "pages_count" to StoryMetaValue.Integer(201),
                "total_pages" to StoryMetaValue.Text("0"),
            ),
        )
        listOf(
            StoryMetaCandidate.CurrentPage,
            StoryMetaCandidate.ContentPage,
            StoryMetaCandidate.Page,
            StoryMetaCandidate.PageNumber,
            StoryMetaCandidate.PagesCount,
            StoryMetaCandidate.TotalPages,
        ).forEach { candidate ->
            val field = report.fields.first { it.candidate == candidate }
            assertEquals(StoryMetaFieldState.OutOfRange, field.state)
            assertNull(field.normalized)
        }
        assertFalse(report.conflict)
        assertEquals(StoryPageDiagResult.OutOfRange, report.result)
    }

    @Test
    fun unsupportedTypesAreClassified() {
        val report = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Flag(true),
                "content_page" to StoryMetaValue.Other,
            ),
        )
        val current = report.fields.first { it.candidate == StoryMetaCandidate.CurrentPage }
        assertEquals(StoryMetaValueType.Boolean, current.valueType)
        assertEquals(StoryMetaFieldState.Unsupported, current.state)
        assertNull(current.normalized)
        val content = report.fields.first { it.candidate == StoryMetaCandidate.ContentPage }
        assertEquals(StoryMetaValueType.Other, content.valueType)
        assertEquals(StoryMetaFieldState.Unsupported, content.state)
        assertFalse(report.conflict)
        assertEquals(StoryPageDiagResult.Unsupported, report.result)
    }

    @Test
    fun conflictingAliasesSetConflictFlagAndCategory() {
        val conflicting = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Integer(2),
                "content_page" to StoryMetaValue.Integer(3),
            ),
        )
        assertTrue(conflicting.conflict)
        assertEquals(StoryPageDiagResult.Conflicting, conflicting.result)
        assertEquals(
            true,
            conflicting.fields.first { it.candidate == StoryMetaCandidate.CurrentPage }.matchesRequestedPage,
        )
        assertEquals(
            false,
            conflicting.fields.first { it.candidate == StoryMetaCandidate.ContentPage }.matchesRequestedPage,
        )

        val mixed = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Integer(2),
                "content_page" to StoryMetaValue.Text("prose"),
            ),
        )
        assertTrue(mixed.conflict)
        assertEquals(StoryPageDiagResult.Conflicting, mixed.result)

        val countConflict = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "pages_count" to StoryMetaValue.Integer(4),
                "total_pages" to StoryMetaValue.Integer(5),
            ),
        )
        assertTrue(countConflict.conflict)
        assertEquals(StoryPageDiagResult.Conflicting, countConflict.result)
    }

    @Test
    fun consistentAliasesDoNotConflict() {
        val report = buildStoryPageDiagnostics(
            requestedPage = 2,
            meta = mapOf(
                "current_page" to StoryMetaValue.Text("2"),
                "content_page" to StoryMetaValue.Integer(2),
                "pages_count" to StoryMetaValue.Integer(4),
                "total_pages" to StoryMetaValue.Text("4"),
            ),
        )
        assertFalse(report.conflict)
        assertEquals(StoryPageDiagResult.Present, report.result)
    }

    @Test
    fun absentOrNullMetadataIsAbsent() {
        val empty = buildStoryPageDiagnostics(2, emptyMap())
        assertEquals(StoryPageDiagResult.Absent, empty.result)
        assertFalse(empty.conflict)
        assertTrue(
            empty.fields.all {
                it.state == StoryMetaFieldState.Absent &&
                    it.valueType == StoryMetaValueType.Absent &&
                    it.normalized == null &&
                    it.matchesRequestedPage == null
            },
        )

        val nulls = buildStoryPageDiagnostics(
            2,
            mapOf(
                "current_page" to StoryMetaValue.Null,
                "pages_count" to StoryMetaValue.Null,
            ),
        )
        assertEquals(StoryPageDiagResult.Absent, nulls.result)
        assertTrue(
            nulls.fields.filter { it.valueType != StoryMetaValueType.Absent }.all {
                it.valueType == StoryMetaValueType.Null && it.state == StoryMetaFieldState.Absent
            },
        )
    }

    @Test
    fun countOnlyEvidenceStaysAbsentForPosition() {
        val report = buildStoryPageDiagnostics(2, mapOf("pages_count" to StoryMetaValue.Integer(5)))
        assertEquals(StoryPageDiagResult.Absent, report.result)
        val countField = report.fields.first { it.candidate == StoryMetaCandidate.PagesCount }
        assertEquals(StoryMetaFieldState.Present, countField.state)
        assertEquals(5, countField.normalized)
        assertNull(countField.matchesRequestedPage)
    }

    @Test
    fun hostileKeysAndValuesNeverLeakInRenderedReport() {
        val hostile = listOf(
            "story-slug-9f8e7d6c",
            "Bearer eyJhbGciOiJIUzI1NiJ9.secret",
            "cf_clearance=cookie-value",
            "https://www.literotica.com/s/leaky",
            "author@example.com",
            "Sentence of private prose.",
        )
        val meta = buildMap {
            StoryMetaCandidate.entries.forEachIndexed { index, candidate ->
                put(candidate.key, StoryMetaValue.Text(hostile[index % hostile.size]))
            }
            hostile.forEachIndexed { index, value -> put("extra_$index", StoryMetaValue.Text(value)) }
            put("https://www.literotica.com/s/unknown", StoryMetaValue.Integer(2))
        }
        val report = buildStoryPageDiagnostics(2, meta)
        val rendered = report.render()
        hostile.forEach { secret ->
            assertFalse("leaked $secret", rendered.contains(secret))
            assertFalse("leaked $secret", rendered.contains(secret.take(12)))
        }
        StoryMetaCandidate.entries.forEach { candidate ->
            assertFalse(rendered.contains(candidate.key))
        }
        assertTrue(rendered.startsWith("storymeta "))
        assertTrue(rendered.length <= MAX_STORY_DIAG_REPORT_CHARS)
    }

    @Test
    fun reportIsBoundedInEntriesAndLength() {
        val huge = "x".repeat(10_000)
        val meta = buildMap {
            StoryMetaCandidate.entries.forEach { put(it.key, StoryMetaValue.Text(huge)) }
            repeat(1_000) { put("unknown_$it", StoryMetaValue.Text(huge)) }
        }
        val report = buildStoryPageDiagnostics(999_999, meta)
        assertEquals(StoryMetaCandidate.entries.size, report.fields.size)
        assertEquals(0, report.requestedPage)
        assertTrue(report.fields.all { it.state == StoryMetaFieldState.Malformed })
        val rendered = report.render()
        assertTrue(rendered.length <= MAX_STORY_DIAG_REPORT_CHARS)
        assertFalse(rendered.contains("xxxxxxxx"))
        assertEquals(StoryPageDiagResult.Malformed, report.result)
    }

    @Test
    fun observerIsDisabledByDefaultAndObserveIsNoOp() {
        val observer = StoryPageDiagnosticsObserver()
        assertFalse(observer.enabled)
        val sample = mapOf("current_page" to StoryMetaValue.Integer(2))
        assertNull(observer.observe(2, sample))
        assertTrue(observer.snapshot().isEmpty())

        observer.setEnabled(true)
        assertTrue(observer.enabled)
        assertNotNull(observer.observe(2, sample))
        assertEquals(1, observer.snapshot().size)

        observer.setEnabled(false)
        assertFalse(observer.enabled)
        assertNull(observer.observe(2, sample))
        assertTrue(observer.snapshot().isEmpty())
    }

    @Test
    fun observerKeepsBoundedRecordCount() {
        val observer = StoryPageDiagnosticsObserver()
        observer.setEnabled(true)
        repeat(MAX_STORY_DIAG_RECORDS + 7) { index ->
            val page = (index % 3) + 1
            val report = observer.observe(page, mapOf("current_page" to StoryMetaValue.Integer(page.toLong())))
            assertNotNull(report)
        }
        val snapshot = observer.snapshot()
        assertEquals(MAX_STORY_DIAG_RECORDS, snapshot.size)
        // index 22 is the last call: 22 % 3 + 1 = 2
        assertEquals(2, snapshot.last().requestedPage)
        assertTrue(snapshot.all { it.render().length <= MAX_STORY_DIAG_REPORT_CHARS })
    }

    @Test
    fun coverageTableDefaultsUnknownAndMapsReports() {
        assertEquals(
            listOf(StoryPageCategory.First, StoryPageCategory.Middle, StoryPageCategory.Last),
            defaultStoryPageCoverage.map { it.category },
        )
        assertTrue(defaultStoryPageCoverage.all { it.isUnknown })
        assertTrue(defaultStoryPageCoverage.all { it.result == null && it.fieldTypes.isEmpty() })

        val report = buildStoryPageDiagnostics(
            requestedPage = 1,
            meta = mapOf(
                "current_page" to StoryMetaValue.Integer(1),
                "pages_count" to StoryMetaValue.Integer(2),
            ),
        )
        val row = storyPageCoverageRow(StoryPageCategory.First, report)
        assertFalse(row.isUnknown)
        assertEquals(StoryPageDiagResult.Present, row.result)
        assertEquals(2, row.fieldTypes.size)
        assertEquals(StoryMetaCandidate.CurrentPage, row.fieldTypes.first().candidate)
        assertTrue(row.fieldTypes.all { it.valueType != StoryMetaValueType.Absent })
    }
}
