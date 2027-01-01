package com.litapp.ui

import com.litapp.core.PaginationOptions
import com.litapp.core.anchorForDisplayPage
import com.litapp.core.displayPageForAnchor
import com.litapp.core.paginateBlocks
import com.litapp.core.storyTagPreview
import com.litapp.data.Block
import com.litapp.data.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min

/**
 * Host arithmetic and fallback-decision coverage for the RD68 paged reader policy.
 *
 * These are deterministic pure-policy checks at the requested viewport, font-scale,
 * inset, typography, metadata and content shapes. They do not compose Compose UI,
 * measure real text, or prove any rendered/device result (including the still-open
 * 392 x 816 dp / 150% visual gate). They also do not prove progress or narration
 * behaviour; they only prove the policy exposes no such input and returns identical
 * budgets for every disclosure combination.
 */
class ReaderPagedLayoutPolicyViewportTest {

    private data class Probe(
        val label: String,
        val heightDp: Float,
        val bodyLineDp: Float,
        val build: () -> ReaderPagedBudget,
    )

    private fun budget(
        width: Float,
        height: Float,
        scale: Float,
        lineSpacing: Float = 1.5f,
        margin: Float = 20f,
        paragraph: Float = 18f,
        title: Float? = null,
        header: Float? = null,
        bottom: Float? = null,
    ): ReaderPagedBudget = ReaderPagedLayoutPolicy.budget(
        viewportWidthDp = width,
        viewportHeightDp = height,
        fontScale = scale,
        lineSpacing = lineSpacing,
        marginDp = margin,
        paragraphSpacingDp = paragraph,
        titleHeightDp = title,
        disclosureHeaderHeightDp = header,
        bottomHeightDp = bottom,
    )

    private fun stateFor(flags: Int): ReaderDisclosureState {
        var state = ReaderDisclosurePolicy.collapsed("lit:1")
        ReaderDisclosureSection.entries.forEach { section ->
            if ((flags and section.flag) != 0) state = state.toggle(section)
        }
        return state
    }

    private fun assertSafe(label: String, budget: ReaderPagedBudget) {
        assertTrue(
            "$label reserved is not finite non-negative: ${budget.reservedHeightDp}",
            budget.reservedHeightDp.isFinite() && budget.reservedHeightDp >= 0f,
        )
        assertTrue(
            "$label disclosure is not finite non-negative: ${budget.disclosureMaxHeightDp}",
            budget.disclosureMaxHeightDp.isFinite() && budget.disclosureMaxHeightDp >= 0f,
        )
        assertTrue(
            "$label prose minimum is not finite non-negative: ${budget.proseMinHeightDp}",
            budget.proseMinHeightDp.isFinite() && budget.proseMinHeightDp >= 0f,
        )
        assertTrue(
            "$label disclosure exceeds the aggregate cap: ${budget.disclosureMaxHeightDp}",
            budget.disclosureMaxHeightDp <= ReaderPagedLayoutPolicy.MAX_DISCLOSURE_BODY_DP + 0.01f,
        )
        assertTrue(
            "$label charBudget outside clamp: ${budget.charBudget}",
            budget.charBudget in ReaderPagedLayoutPolicy.MIN_CHAR_BUDGET..ReaderPagedLayoutPolicy.MAX_CHAR_BUDGET,
        )
    }

    private fun assertPagedUsable(
        label: String,
        budget: ReaderPagedBudget,
        heightDp: Float,
        bodyLineDp: Float,
    ) {
        assertFalse("$label unexpectedly used the scroll fallback", budget.useScrollFallback)
        assertTrue(
            "$label reserved ${budget.reservedHeightDp} exceeds height $heightDp",
            budget.reservedHeightDp <= heightDp + 0.01f,
        )
        assertTrue(
            "$label prose minimum ${budget.proseMinHeightDp} below one line $bodyLineDp",
            budget.proseMinHeightDp >= bodyLineDp - 0.01f,
        )
        assertTrue(
            "$label disclosure floor missed: ${budget.disclosureMaxHeightDp}",
            budget.disclosureMaxHeightDp >= ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP - 0.01f,
        )
        val used = budget.reservedHeightDp +
            budget.disclosureMaxHeightDp +
            budget.proseMinHeightDp
        assertTrue(
            "$label used $used exceeds height $heightDp",
            used <= heightDp + 0.01f,
        )
        val actualProse = heightDp - budget.reservedHeightDp - budget.disclosureMaxHeightDp
        assertTrue(
            "$label expanded-cap prose $actualProse below reserve ${budget.proseMinHeightDp}",
            actualProse >= budget.proseMinHeightDp - 0.01f,
        )
        assertTrue(
            "$label expanded-cap prose $actualProse below one line $bodyLineDp",
            actualProse >= bodyLineDp - 0.01f,
        )
    }

    private fun assertFallback(label: String, budget: ReaderPagedBudget) {
        assertSafe(label, budget)
        assertTrue("$label should use the scrolling fallback", budget.useScrollFallback)
        assertEquals("$label prose minimum in fallback", 0f, budget.proseMinHeightDp, 0.001f)
        assertEquals("$label disclosure cap in fallback", 0f, budget.disclosureMaxHeightDp, 0.001f)
    }

    @Test
    fun extremeChromeAndShortViewportsUseScrollFallbackInsteadOfZeroHeightAreas() {
        val cases = listOf(
            Triple(
                "392x816 max typography with long title and 96 dp insets",
                720f,
                budget(392f, 720f, 2.7f, 1.9f, 32f, 32f, title = 300f),
            ),
            Triple(
                "320x640 at 200% system text, max reader, 96 dp insets",
                544f,
                budget(320f, 544f, 2.7f, 1.9f, 32f, 32f),
            ),
            Triple(
                "816x392 landscape at 100% with 96 dp insets",
                296f,
                budget(816f, 296f, 1f),
            ),
            Triple(
                "640x320 landscape at 100% with no insets",
                320f,
                budget(640f, 320f, 1f),
            ),
            Triple(
                "392x816 huge title and partial footer",
                720f,
                budget(392f, 720f, 1.5f, 1.5f, 20f, 18f, title = 500f, bottom = 180f),
            ),
            Triple(
                "392x816 degenerate zero viewport height",
                1f,
                budget(392f, 0f, 1f),
            ),
        )
        cases.forEach { (label, height, caseBudget) ->
            assertFallback(label, caseBudget)
            // The fallback flag is the policy half only; Screens still has to
            // render the bounded scroll container for this extreme case.
            assertTrue("$label height", height > 0f)
        }
    }

    @Test
    fun portraitPhoneViewportsAtSupportedFontScalesStayPagedWithUsableProse() {
        val viewports = listOf(320f to 640f, 360f to 800f, 392f to 816f, 412f to 915f)
        val fontScales = listOf(1f, 1.3f, 1.5f, 2f)
        for ((width, screenHeight) in viewports) {
            for (systemScale in fontScales) {
                // Model measured paged height after 48 dp system bars and the 56 dp reader top row.
                val pagedHeight = screenHeight - 48f - 56f
                val label = "${width.toInt()}x${screenHeight.toInt()} @ ${systemScale}x"
                val caseBudget = budget(width, pagedHeight, systemScale)
                assertSafe(label, caseBudget)
                assertPagedUsable(label, caseBudget, pagedHeight, 21f * systemScale * 1.5f)
            }
        }
    }

    @Test
    fun baseline392x816At150PercentKeepsAllEightExpansionsNavigableAndReadable() {
        val pagedHeight = 816f - 48f - 56f
        val bodyLine = 21f * 1.5f * 1.5f
        val base = budget(392f, pagedHeight, 1.5f)
        assertSafe("392x816 150%", base)
        assertPagedUsable("392x816 150%", base, pagedHeight, bodyLine)
        for (flags in 0..7) {
            assertEquals(flags, stateFor(flags).openFlags)
            val region = if (flags == 0) 0f else min(4000f, base.disclosureMaxHeightDp)
            val used = base.reservedHeightDp + region
            assertTrue(
                "flags $flags pushed navigation off screen: $used > $pagedHeight",
                used <= pagedHeight + 0.01f,
            )
            val prose = pagedHeight - used
            assertTrue(
                "flags $flags left unreadable prose $prose",
                prose >= base.proseMinHeightDp - 0.01f && prose >= bodyLine - 0.01f,
            )
        }
    }

    @Test
    fun viewportFontScaleInsetAndTypographyMatrixHasNoNegativeOrUnusablePagedAreas() {
        val viewports = listOf(
            320f to 640f,
            360f to 800f,
            392f to 816f,
            412f to 915f,
            640f to 320f,
            800f to 360f,
            816f to 392f,
            915f to 412f,
        )
        val systemScales = listOf(1f, 1.3f, 1.5f, 2f)
        val readerScales = listOf(1f, ReaderSettings.FONT_RANGE.endInclusive)
        val lineSpacings = listOf(1.5f, 1.9f)
        val paragraphs = listOf(18f, 32f)
        val margins = listOf(20f, 32f)
        val insets = listOf(0f, 48f, 96f)
        var pagedCount = 0
        var fallbackCount = 0
        for ((width, screenHeight) in viewports) {
            for (systemScale in systemScales) {
                for (readerScale in readerScales) {
                    for (lineSpacing in lineSpacings) {
                        for (paragraph in paragraphs) {
                            for (margin in margins) {
                                for (inset in insets) {
                                    val scale = systemScale * readerScale
                                    val height = (screenHeight - inset - 56f).coerceAtLeast(1f)
                                    val measuredTitle = if (inset >= 96f && screenHeight <= 640f) 240f else null
                                    val label = "${width.toInt()}x${screenHeight.toInt()} inset=$inset " +
                                        "scale=$scale ls=$lineSpacing para=$paragraph margin=$margin"
                                    val caseBudget = budget(
                                        width = width,
                                        height = height,
                                        scale = scale,
                                        lineSpacing = lineSpacing,
                                        margin = margin,
                                        paragraph = paragraph,
                                        title = measuredTitle,
                                    )
                                    assertSafe(label, caseBudget)
                                    if (caseBudget.useScrollFallback) {
                                        fallbackCount += 1
                                        assertEquals(0f, caseBudget.proseMinHeightDp, 0.001f)
                                        assertEquals(0f, caseBudget.disclosureMaxHeightDp, 0.001f)
                                    } else {
                                        pagedCount += 1
                                        assertPagedUsable(label, caseBudget, height, 21f * scale * lineSpacing)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        assertTrue("matrix must exercise paged cases", pagedCount > 0)
        assertTrue("matrix must exercise fallback cases", fallbackCount > 0)
    }

    @Test
    fun allEightExpansionCombinationsKeepBudgetNavigationAndContentIndependent() {
        val probes = listOf(
            Probe("portrait baseline", 712f, 31.5f) { budget(392f, 712f, 1f) },
            Probe("portrait 150%", 712f, 47.25f) { budget(392f, 712f, 1.5f) },
            Probe("portrait max typography", 712f, 107.73f) {
                budget(392f, 712f, 2.7f, 1.9f, 32f, 32f)
            },
            Probe("landscape paged", 392f, 31.5f) { budget(816f, 392f, 1f) },
            Probe("landscape short fallback", 296f, 31.5f) { budget(816f, 296f, 1f) },
            Probe("extreme fallback", 544f, 107.73f) {
                budget(320f, 544f, 2.7f, 1.9f, 32f, 32f)
            },
            Probe("huge chrome fallback", 720f, 47.25f) {
                budget(392f, 720f, 1.5f, 1.5f, 20f, 18f, title = 500f, bottom = 180f)
            },
        )
        val longBody = 4000f
        for (probe in probes) {
            val first = probe.build()
            assertSafe(probe.label, first)
            for (flags in 0..7) {
                val state = stateFor(flags)
                assertEquals(flags, state.openFlags)
                val caseBudget = probe.build()
                assertEquals("${probe.label} flags $flags changed budget", first, caseBudget)
                assertSafe("${probe.label} flags $flags", caseBudget)
                if (caseBudget.useScrollFallback) {
                    val scrollContent = caseBudget.reservedHeightDp + if (flags == 0) 0f else longBody
                    assertTrue("${probe.label} fallback content", scrollContent > 0f)
                } else {
                    val region = if (flags == 0) 0f else min(longBody, caseBudget.disclosureMaxHeightDp)
                    val used = caseBudget.reservedHeightDp + region
                    assertTrue(
                        "${probe.label} flags $flags pushed navigation: $used > ${probe.heightDp}",
                        used <= probe.heightDp + 0.01f,
                    )
                    val prose = probe.heightDp - used
                    assertTrue(
                        "${probe.label} flags $flags left prose $prose",
                        prose >= caseBudget.proseMinHeightDp - 0.01f &&
                            prose >= probe.bodyLineDp - 0.01f,
                    )
                    if (flags != 0) {
                        assertTrue(
                            "${probe.label} flags $flags disclosure floor",
                            caseBudget.disclosureMaxHeightDp >=
                                ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP - 0.01f,
                        )
                        assertTrue(
                            "${probe.label} flags $flags body clipped to cap",
                            region <= caseBudget.disclosureMaxHeightDp + 0.01f,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun longTitlesLargeMetadataAndLongChapterListsAreBoundedOrFallBack() {
        val longChapters = (0 until 500).map { index ->
            Chapter(
                index = index.toLong(),
                title = "Chapter ${index + 1} " + "Long chapter title ".repeat(4),
                firstOrdinal = index * 3L,
                blockCount = 3L,
            )
        }
        val chaptersPanel = ReaderDisclosurePolicy.chaptersPanel(longChapters, anchorOrdinal = 750L)
        assertEquals(3, chaptersPanel.entries.size)
        assertNotNull(chaptersPanel.allChaptersLabel)
        assertTrue(chaptersPanel.hiddenCount > 0)
        assertTrue(chaptersPanel.entries.any { it.isCurrent })

        val tagsPanel = ReaderDisclosurePolicy.tagsPanel(storyTagPreview(List(40) { "tag-$it" }))
        assertEquals(3, tagsPanel.visible.size)
        assertNotNull(tagsPanel.moreLabel)

        val detailsPanel = ReaderDisclosurePolicy.detailsPanel(
            author = "Author",
            category = "Category",
            duration = "1 hour",
            stats = List(12) { ReaderDetailFact("Fact $it", "Value ".repeat(20)) },
            synopsis = "Synopsis ".repeat(2000),
        )
        assertTrue(detailsPanel.facts.size >= 15)
        assertTrue(detailsPanel.synopsis.length > 10_000)

        val metadataBodies = listOf(
            "empty metadata" to 0f,
            "short metadata" to 40f,
            "long chapter list" to (chaptersPanel.entries.size * 48f + 48f + 24f),
            "large metadata" to 8000f,
        )
        val probes = listOf(
            Probe("392x816 long title", 712f, 47.25f) {
                budget(392f, 712f, 1.5f, 1.5f, 20f, 18f, title = 260f)
            },
            Probe("392x816 huge title fallback", 712f, 47.25f) {
                budget(392f, 712f, 1.5f, 1.5f, 20f, 18f, title = 400f)
            },
            Probe("320x640 max typography", 544f, 107.73f) {
                budget(320f, 544f, 2.7f, 1.9f, 32f, 32f)
            },
            Probe("816x392 landscape paged", 392f, 31.5f) {
                budget(816f, 392f, 1f)
            },
        )
        var pagedCases = 0
        var fallbackCases = 0
        for (probe in probes) {
            val caseBudget = probe.build()
            assertEquals("content changed the budget", caseBudget, probe.build())
            for ((bodyName, bodyHeight) in metadataBodies) {
                val label = "${probe.label} / $bodyName"
                assertSafe(label, caseBudget)
                if (caseBudget.useScrollFallback) {
                    fallbackCases += 1
                    assertEquals(0f, caseBudget.proseMinHeightDp, 0.001f)
                    assertTrue("$label scroll fallback present", caseBudget.reservedHeightDp > 0f)
                } else {
                    pagedCases += 1
                    val region = if (bodyHeight == 0f) 0f else min(bodyHeight, caseBudget.disclosureMaxHeightDp)
                    val used = caseBudget.reservedHeightDp + region
                    assertTrue(
                        "$label pushed navigation: $used > ${probe.heightDp}",
                        used <= probe.heightDp + 0.01f,
                    )
                    val prose = probe.heightDp - used
                    assertTrue(
                        "$label left unreadable prose $prose",
                        prose >= caseBudget.proseMinHeightDp - 0.01f &&
                            prose >= probe.bodyLineDp - 0.01f,
                    )
                    if (bodyHeight > 0f) {
                        assertTrue(
                            "$label disclosure cap ${caseBudget.disclosureMaxHeightDp}",
                            caseBudget.disclosureMaxHeightDp >=
                                ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP - 0.01f,
                        )
                        assertTrue(
                            "$label region $region exceeds cap",
                            region <= caseBudget.disclosureMaxHeightDp + 0.01f,
                        )
                    }
                }
            }
        }
        assertTrue("expected paged metadata cases", pagedCases > 0)
        assertTrue("expected fallback metadata cases", fallbackCases > 0)
    }

    @Test
    fun emptyAndPartialContentKeepSafeBudgetsAndAnchorResolution() {
        val emptyBudget = budget(392f, 712f, 1.5f)
        assertSafe("empty content budget", emptyBudget)
        val emptyLayout = paginateBlocks(
            blocks = emptyList(),
            options = PaginationOptions(charBudget = emptyBudget.charBudget, paragraphGapChars = 10),
            expectedBlockCount = 0L,
        )
        assertEquals(0, emptyLayout.displayPageCount)
        assertNull(emptyLayout.page(0))
        assertNull(anchorForDisplayPage(emptyLayout, 0))

        val partialBlocks = (0 until 6).map { index ->
            Block(
                ordinal = index.toLong(),
                chapterIndex = 0,
                text = "Loaded paragraph $index " + "word ".repeat(30),
            )
        }
        val fallbackBudget = budget(816f, 296f, 1f)
        assertFallback("partial fallback budget", fallbackBudget)
        val partial = paginateBlocks(
            blocks = partialBlocks,
            options = PaginationOptions(charBudget = fallbackBudget.charBudget, paragraphGapChars = 10),
            workId = "lit:partial",
            revisionId = 7L,
            expectedBlockCount = 12L,
            providerPagesTotal = 5,
            providerPagesLoaded = 2,
            providerPartial = true,
        )
        assertFalse(partial.sourceComplete)
        assertTrue(partial.isPartialCoverage)
        assertEquals(12L, partial.expectedBlockCount)
        assertEquals(6, partial.loadedBlockCount)
        assertTrue(partial.displayPageCount > 0)
        partialBlocks.forEach { block ->
            assertNotNull(
                "loaded ordinal ${block.ordinal} lost its page",
                displayPageForAnchor(partial, block.ordinal, 0L),
            )
        }
        assertNull(displayPageForAnchor(partial, 11L, 0L))
        val middle = partial.displayPageCount / 2
        val anchor = anchorForDisplayPage(partial, middle)
            ?: error("partial layout has no page $middle")
        assertEquals(middle, displayPageForAnchor(partial, anchor))

        val partialEmpty = paginateBlocks(
            blocks = emptyList(),
            options = PaginationOptions(charBudget = emptyBudget.charBudget, paragraphGapChars = 10),
            expectedBlockCount = 12L,
            providerPagesTotal = 5,
            providerPagesLoaded = 0,
            providerPartial = true,
        )
        assertEquals(0, partialEmpty.displayPageCount)
        assertTrue(partialEmpty.isPartialCoverage)
        assertNull(anchorForDisplayPage(partialEmpty, 0))
    }

    @Test
    fun anchorsStayResolvableAcrossPagedFallbackBudgetsAndAllExpansionCombinations() {
        val blocks = (0 until 12).map { index ->
            Block(
                ordinal = index.toLong(),
                chapterIndex = (index / 3).toLong(),
                text = "Paragraph $index " + "word ".repeat(38),
            )
        }
        val probes = listOf(
            Probe("portrait 100%", 712f, 31.5f) { budget(392f, 712f, 1f) },
            Probe("portrait 150%", 712f, 47.25f) { budget(392f, 712f, 1.5f) },
            Probe("landscape 100%", 392f, 31.5f) { budget(816f, 392f, 1f) },
            Probe("fallback extreme", 544f, 107.73f) {
                budget(320f, 544f, 2.7f, 1.9f, 32f, 32f)
            },
        )
        val layouts = probes.map { probe ->
            val caseBudget = probe.build()
            assertSafe(probe.label, caseBudget)
            val layout = paginateBlocks(
                blocks = blocks,
                options = PaginationOptions(charBudget = caseBudget.charBudget, paragraphGapChars = 10),
                expectedBlockCount = 12L,
            )
            assertTrue("${probe.label} produced no pages", layout.displayPageCount > 0)
            for (pageIndex in 0 until layout.displayPageCount) {
                val anchor = anchorForDisplayPage(layout, pageIndex)
                    ?: error("${probe.label} page $pageIndex has no anchor")
                assertEquals(
                    "${probe.label} page $pageIndex must resolve back to itself",
                    pageIndex,
                    displayPageForAnchor(layout, anchor),
                )
            }
            layout
        }
        assertTrue(probes.last().build().useScrollFallback)
        blocks.forEach { block ->
            layouts.forEach { layout ->
                assertNotNull(
                    "ordinal ${block.ordinal} lost its page",
                    displayPageForAnchor(layout, block.ordinal, 0L),
                )
            }
        }
        listOf(0L, 3L, 6L, 9L).forEach { chapterOrdinal ->
            assertNotNull(
                "chapter ordinal $chapterOrdinal has no page",
                displayPageForAnchor(layouts.last(), chapterOrdinal, 0L),
            )
        }

        val baseProbe = Probe("expansion base", 712f, 47.25f) {
            budget(392f, 712f, 1.5f)
        }
        val baseBudget = baseProbe.build()
        val baseLayout = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = baseBudget.charBudget, paragraphGapChars = 10),
            expectedBlockCount = 12L,
        )
        for (flags in 0..7) {
            assertEquals("state flags $flags", flags, stateFor(flags).openFlags)
            val againBudget = baseProbe.build()
            assertEquals("flags $flags changed the budget", baseBudget, againBudget)
            val againLayout = paginateBlocks(
                blocks = blocks,
                options = PaginationOptions(charBudget = againBudget.charBudget, paragraphGapChars = 10),
                expectedBlockCount = 12L,
            )
            assertEquals("flags $flags repaginated the work", baseLayout, againLayout)
        }
    }

    @Test
    fun headerAndNavigationFloorsIgnoreZeroAndTinyMeasurements() {
        val baseline = budget(392f, 712f, 1f)
        assertEquals(
            baseline.reservedHeightDp,
            budget(392f, 712f, 1f, header = 0f).reservedHeightDp,
            0.01f,
        )
        assertEquals(
            baseline.reservedHeightDp,
            budget(392f, 712f, 1f, header = 1f).reservedHeightDp,
            0.01f,
        )
        assertEquals(
            baseline.reservedHeightDp,
            budget(392f, 712f, 1f, bottom = 0f).reservedHeightDp,
            0.01f,
        )
        assertEquals(
            baseline.reservedHeightDp,
            budget(392f, 712f, 1f, bottom = 1f).reservedHeightDp,
            0.01f,
        )
        val measuredHeader = budget(392f, 712f, 1f, header = 100f)
        val measuredBottom = budget(392f, 712f, 1f, bottom = 80f)
        // 48 dp is the minimum header row; 56 dp is the first-frame nav row estimate.
        assertEquals(
            baseline.reservedHeightDp + (100f - 48f),
            measuredHeader.reservedHeightDp,
            0.01f,
        )
        assertEquals(
            baseline.reservedHeightDp + (80f - 56f),
            measuredBottom.reservedHeightDp,
            0.01f,
        )
    }

    @Test
    fun compactFoldCoverAndLargeTabletExtremesStaySafeAtMaximumTypography() {
        val scale = 2f * ReaderSettings.FONT_RANGE.endInclusive
        val lineSpacing = 1.9f
        val paragraph = 30f
        val margin = 32f
        val narrow = budget(
            width = 240f,
            height = (320f - 48f - 56f).coerceAtLeast(1f),
            scale = scale,
            lineSpacing = lineSpacing,
            margin = margin,
            paragraph = paragraph,
        )
        assertFallback("240x320 fold cover at max typography", narrow)
        assertTrue("fallback budget respects the char clamp", narrow.charBudget >= ReaderPagedLayoutPolicy.MIN_CHAR_BUDGET)

        val compactFold = budget(
            width = 280f,
            height = (480f - 48f - 56f).coerceAtLeast(1f),
            scale = scale,
            lineSpacing = lineSpacing,
            margin = margin,
            paragraph = paragraph,
        )
        assertFallback("280x480 fold cover at max typography", compactFold)

        listOf(1280f to 1600f, 2560f to 1600f).forEach { (width, screenHeight) ->
            val height = screenHeight - 56f
            val tablet = budget(
                width = width,
                height = height,
                scale = scale,
                lineSpacing = lineSpacing,
                margin = margin,
                paragraph = paragraph,
            )
            val label = "${width.toInt()}x${screenHeight.toInt()} tablet at max typography"
            assertSafe(label, tablet)
            assertPagedUsable(label, tablet, height, 21f * scale * lineSpacing)
        }
    }

    @Test
    fun scrollFallbackFlipsExactlyBelowOneFullProseLinePlusTheDisclosureFloor() {
        val title = 76f
        val header = 48f
        val bottom = 56f
        val paragraph = 18f
        val base = budget(
            width = 392f,
            height = 1000f,
            scale = 1f,
            lineSpacing = 1.5f,
            margin = 20f,
            paragraph = paragraph,
            title = title,
            header = header,
            bottom = bottom,
        )
        val bodyLine = 21f * 1.5f
        assertEquals(title + (header + 14f) + bottom + 3f * paragraph, base.reservedHeightDp, 0.01f)
        val threshold = base.reservedHeightDp + bodyLine + ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP

        val atThreshold = budget(392f, threshold, 1f, 1.5f, 20f, paragraph, title, header, bottom)
        assertFalse("threshold height must remain paged", atThreshold.useScrollFallback)
        assertEquals(ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP, atThreshold.disclosureMaxHeightDp, 0.01f)
        assertEquals(bodyLine, atThreshold.proseMinHeightDp, 0.01f)

        val below = budget(392f, threshold - 0.5f, 1f, 1.5f, 20f, paragraph, title, header, bottom)
        assertFallback("just below threshold", below)

        val above = budget(392f, threshold + 140f, 1f, 1.5f, 20f, paragraph, title, header, bottom)
        assertFalse(above.useScrollFallback)
        assertPagedUsable("above threshold", above, threshold + 140f, bodyLine)
        assertTrue(above.disclosureMaxHeightDp > atThreshold.disclosureMaxHeightDp)
    }

    @Test
    fun readingPositionSurvivesPagedFallbackRoundTripWithAllThreePanelsExpanded() {
        val blocks = (0 until 12).map { index ->
            Block(
                ordinal = index.toLong(),
                chapterIndex = (index / 3).toLong(),
                text = "Paragraph $index " + "word ".repeat(38),
            )
        }
        val pagedBudget = budget(392f, 712f, 1.5f)
        assertFalse(pagedBudget.useScrollFallback)
        val paged = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = pagedBudget.charBudget, paragraphGapChars = 10),
            expectedBlockCount = 12L,
        )
        val fallbackBudget = budget(320f, 544f, 2.7f, 1.9f, 32f, 30f)
        assertTrue(fallbackBudget.useScrollFallback)
        val fallback = paginateBlocks(
            blocks = blocks,
            options = PaginationOptions(charBudget = fallbackBudget.charBudget, paragraphGapChars = 10),
            expectedBlockCount = 12L,
        )
        val expanded = stateFor(7)
        ReaderDisclosureSection.entries.forEach { section ->
            assertTrue("$section must be expanded", expanded.isExpanded(section))
        }
        assertEquals(7, expanded.savedFlags)

        listOf(5L to 12L, 9L to 0L, 11L to 150L).forEach { (ordinal, offset) ->
            val pagedPage = displayPageForAnchor(paged, ordinal, offset)
            assertNotNull("paged layout lost anchor $ordinal:$offset", pagedPage)
            val fallbackPage = displayPageForAnchor(fallback, ordinal, offset)
            assertNotNull("fallback layout lost anchor $ordinal:$offset", fallbackPage)
            val resolvedFallbackPage = fallbackPage!!
            val fallbackPageModel = fallback.page(resolvedFallbackPage)!!
            assertTrue(
                "fallback page $resolvedFallbackPage does not contain $ordinal:$offset",
                fallbackPageModel.segments.any {
                    it.ordinal == ordinal && offset >= it.startOffset && offset < it.endOffset
                },
            )
            assertEquals(
                "fallback resolver did not preserve $ordinal:$offset",
                resolvedFallbackPage,
                resolveReaderDisplayPageIndex(
                    layout = fallback,
                    focusOrdinal = null,
                    selectedOrdinal = ordinal,
                    selectedOffset = offset,
                    passivePosition = null,
                    hasExplicitSelection = true,
                    passiveSinceSelection = false,
                ),
            )
            assertEquals(
                "returning to paged did not restore the page for $ordinal:$offset",
                pagedPage,
                resolveReaderDisplayPageIndex(
                    layout = paged,
                    focusOrdinal = null,
                    selectedOrdinal = ordinal,
                    selectedOffset = offset,
                    passivePosition = null,
                    hasExplicitSelection = true,
                    passiveSinceSelection = false,
                ),
            )
            val pageStart = anchorForDisplayPage(fallback, resolvedFallbackPage)!!
            assertEquals(resolvedFallbackPage, displayPageForAnchor(fallback, pageStart))
        }
    }

    @Test
    fun nonsenseAndHugeInputsStayFiniteNonNegativeAndDeterministic() {
        val baseline = budget(392f, 712f, 1f)
        assertEquals(baseline, budget(392f, 712f, 1f))
        assertEquals(
            baseline,
            budget(
                392f,
                712f,
                1f,
                title = Float.NaN,
                header = Float.NEGATIVE_INFINITY,
                bottom = Float.POSITIVE_INFINITY,
            ),
        )
        assertEquals(
            baseline,
            budget(392f, 712f, 1f, title = -10f, header = -10f, bottom = -10f),
        )
        val weirdInputs = listOf(
            floatArrayOf(Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN, Float.NaN),
            floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f),
            floatArrayOf(-1f, -1f, -1f, -1f, -1f, -1f),
            floatArrayOf(
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY,
            ),
            floatArrayOf(10_000f, 10_000f, 8f, 6f, 512f, 256f),
        )
        weirdInputs.forEachIndexed { index, values ->
            val weird = ReaderPagedLayoutPolicy.budget(
                viewportWidthDp = values[0],
                viewportHeightDp = values[1],
                fontScale = values[2],
                lineSpacing = values[3],
                marginDp = values[4],
                paragraphSpacingDp = values[5],
                titleHeightDp = 1.0e30f,
                disclosureHeaderHeightDp = 1.0e30f,
                bottomHeightDp = 1.0e30f,
            )
            assertSafe("weird input $index", weird)
            assertTrue("weird input $index should fall back", weird.useScrollFallback)
        }
    }

    @Test
    fun policyHasNoDisclosureProgressNarrationOrThemeInputs() {
        val fields = ReaderPagedBudget::class.java.declaredFields.map { it.name.lowercase() }
        for (banned in listOf(
            "disclosureopen",
            "progress",
            "narration",
            "listen",
            "speak",
            "palette",
            "colour",
            "color",
            "theme",
            "dark",
            "light",
            "night",
        )) {
            assertTrue("$banned reached the paged budget: $fields", fields.none { it.contains(banned) })
        }
        val budgetMethods = ReaderPagedLayoutPolicy::class.java.methods.filter {
            it.name.startsWith("budget") && !it.isSynthetic
        }
        assertEquals(1, budgetMethods.size)
        val params = budgetMethods.first().parameterTypes.map { it.name.lowercase() }
        assertTrue(
            "state reached budget parameters: $params",
            params.none { name ->
                listOf("disclosure", "progress", "narration", "listen", "speak").any { name.contains(it) }
            },
        )
    }
}
