package com.litapp.ui

import com.litapp.core.PaginationOptions
import com.litapp.core.anchorForDisplayPage
import com.litapp.core.displayPageForAnchor
import com.litapp.core.paginateBlocks
import com.litapp.data.Block
import com.litapp.data.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.min

/**
 * RD68 pure-policy tests.
 *
 * What these prove: the arithmetic of the aggregate disclosure cap and the
 * pagination budget, and that disclosure state is not one of its inputs.
 *
 * What they cannot prove: that the composed screen on a real device looks
 * right. No Compose layout runs here, so the estimates in the policy (chrome
 * heights, chip wrapping, average glyph width) are checked for consistency,
 * not for visual accuracy. A device render at 392 x 816 dp is still the only
 * evidence for the original defect.
 */
class ReaderPagedLayoutPolicyTest {

    private fun budget(
        width: Float = 392f,
        height: Float = 816f,
        fontScale: Float = 1f,
        lineSpacing: Float = 1.5f,
        marginDp: Float = 20f,
    ): ReaderPagedBudget = ReaderPagedLayoutPolicy.budget(
        viewportWidthDp = width,
        viewportHeightDp = height,
        fontScale = fontScale,
        lineSpacing = lineSpacing,
        marginDp = marginDp,
    )

    /** Models Compose: no open panel means no region, otherwise the body clips to the cap. */
    private fun regionHeightDp(openFlags: Int, bodyHeightDp: Float, budget: ReaderPagedBudget): Float =
        if (openFlags == 0) 0f else min(bodyHeightDp, budget.disclosureMaxHeightDp)

    private fun openCount(flags: Int): Int = (0..2).count { (flags and (1 shl it)) != 0 }

    private fun assertNothingPushedOffScreen(
        budget: ReaderPagedBudget,
        height: Float,
        openFlags: Int,
        bodyHeightDp: Float = 4000f,
    ) {
        val used = budget.reservedHeightDp + regionHeightDp(openFlags, bodyHeightDp, budget)
        assertTrue(
            "header took $used dp of $height dp with flags $openFlags",
            used <= height + 0.01f,
        )
    }

    // --- one aggregate region ---------------------------------------------

    @Test
    fun allEightOpenCombinationsShareTheOneBoundedRegionAndFitThePage() {
        val longBody = 4000f
        for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
            val budget = budget(fontScale = scale)
            for (flags in 0..7) {
                val region = regionHeightDp(flags, longBody, budget)
                assertTrue(
                    "flags $flags at ${scale}x took $region dp",
                    region <= ReaderPagedLayoutPolicy.MAX_DISCLOSURE_BODY_DP,
                )
                assertNothingPushedOffScreen(budget, 816f, flags, longBody)
            }
            // The defect: three independent 220 dp bodies plus the prose minimum
            // did not fit the baseline screen at all.
            val oldHeader = 220f * openCount(7)
            assertTrue(
                "the old per-body budget should overflow at ${scale}x",
                budget.reservedHeightDp + oldHeader > 816f,
            )
        }
    }

    @Test
    fun everyTextScaleKeepsTheProseMinimumAtTheBaselineSize() {
        var previousProse = 0f
        // 1.0, 1.3, 1.5 and 2.0 reader text, then the worst combined case: 200% system
        // text with the 135% reader maximum in ReaderSettings.FONT_RANGE.
        for (scale in listOf(1f, 1.3f, 1.5f, 2f, 2.7f)) {
            val budget = budget(fontScale = scale)
            assertTrue("${scale}x reserved ${budget.reservedHeightDp}", budget.reservedHeightDp > 0f)
            assertTrue(
                "${scale}x does not leave its prose minimum",
                budget.reservedHeightDp + budget.disclosureMaxHeightDp + budget.proseMinHeightDp <= 816f + 0.01f,
            )
            assertTrue(budget.disclosureMaxHeightDp >= 0f)
            assertTrue(budget.disclosureMaxHeightDp <= ReaderPagedLayoutPolicy.MAX_DISCLOSURE_BODY_DP)
            val fullProseMin = 21f * scale * 1.5f * ReaderPagedLayoutPolicy.MIN_PROSE_LINES
            val available = (816f - budget.reservedHeightDp).coerceAtLeast(0f)
            val expectedReserve = fullProseMin.coerceAtMost(
                (available - ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP).coerceAtLeast(0f),
            )
            assertEquals("prose reserve at ${scale}x", expectedReserve, budget.proseMinHeightDp, 0.01f)
            assertTrue("prose minimum must not shrink as text size grows at baseline", budget.proseMinHeightDp >= previousProse)
            previousProse = budget.proseMinHeightDp
        }
    }

    // --- widths -----------------------------------------------------------

    @Test
    fun narrowAndCompactViewportsWrapTheHeaderAndStillNav() {
        var previousBudget = 0
        for (width in listOf(320f, 360f, 392f, 600f)) {
            for (height in listOf(568f, 816f)) {
                for (scale in listOf(1f, 2f)) {
                    val budget = budget(width = width, height = height, fontScale = scale)
                    assertTrue(
                        "$width x $height at ${scale}x reserved too much",
                        budget.reservedHeightDp <= height,
                    )
                    assertTrue(
                        "$width x $height at ${scale}x pushed the nav row off screen",
                        budget.reservedHeightDp + budget.disclosureMaxHeightDp <= height + 0.01f,
                    )
                    assertTrue(
                        "cap below the floor and below the space left",
                        budget.disclosureMaxHeightDp >= min(
                            ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP,
                            (height - budget.reservedHeightDp).coerceAtLeast(0f),
                        ),
                    )
                }
            }
        }
        // A wider page is never a smaller budget for the same height and text.
        for (width in listOf(320f, 360f, 392f, 600f)) {
            val current = budget(width = width).charBudget
            assertTrue("charBudget should not shrink as the page widens", current >= previousBudget)
            previousBudget = current
        }
    }

    @Test
    fun aNarrowPageWrapsTheHeaderControlsAndCostsHeight() {
        val wide = budget(width = 600f, fontScale = 2f)
        val narrow = budget(width = 320f, fontScale = 2f)
        assertTrue(
            "wrapping should reserve more height: ${narrow.reservedHeightDp} vs ${wide.reservedHeightDp}",
            narrow.reservedHeightDp > wide.reservedHeightDp,
        )
        assertTrue(narrow.proseMinHeightDp > 0f)
    }

    // --- pagination budget ------------------------------------------------

    @Test
    fun theCharacterBudgetFollowsTheViewportAndStaysInsideItsClamp() {
        val portrait = budget(width = 392f, height = 816f)
        val landscape = budget(width = 816f, height = 392f)
        assertTrue(
            "a shorter page must hold fewer characters",
            landscape.charBudget < portrait.charBudget,
        )
        for (budget in listOf(portrait, landscape)) {
            assertTrue(
                "charBudget ${budget.charBudget} outside the clamp",
                budget.charBudget in ReaderPagedLayoutPolicy.MIN_CHAR_BUDGET..ReaderPagedLayoutPolicy.MAX_CHAR_BUDGET,
            )
        }
        val tablet = budget(width = 1200f, height = 1600f)
        assertEquals(ReaderPagedLayoutPolicy.MAX_CHAR_BUDGET, tablet.charBudget)
        val degenerate = budget(width = 200f, height = 200f)
        assertEquals(0f, degenerate.disclosureMaxHeightDp, 0.01f)
        assertTrue(degenerate.charBudget >= ReaderPagedLayoutPolicy.MIN_CHAR_BUDGET)
    }

    // --- rotation and content ---------------------------------------------

    @Test
    fun rotationKeepsNavigationAndTheBudgetNeverOverflows() {
        val portrait = budget(width = 392f, height = 816f)
        val landscape = budget(width = 816f, height = 392f)
        assertTrue(landscape.disclosureMaxHeightDp < portrait.disclosureMaxHeightDp)
        assertTrue(landscape.reservedHeightDp <= 392f + 0.01f)
        assertTrue(
            "landscape budget overflows: $landscape",
            landscape.reservedHeightDp + landscape.disclosureMaxHeightDp + landscape.proseMinHeightDp <= 392f + 0.01f,
        )
        assertNothingPushedOffScreen(landscape, 392f, openFlags = 7)
        assertNothingPushedOffScreen(portrait, 816f, openFlags = 7)
        // Coming back to portrait restores exactly the earlier budget.
        assertEquals(portrait, budget(width = 392f, height = 816f))
    }

    @Test
    fun longContentClipsToTheCapAndEmptyMetadataTakesNoRoom() {
        val budget = budget()
        val cap = budget.disclosureMaxHeightDp
        // Long bodies: the region is the cap, no more.
        assertEquals(cap, regionHeightDp(openFlags = 7, bodyHeightDp = 8000f, budget = budget), 0.01f)
        // Empty metadata: the region is only as tall as what it has to show.
        assertEquals(0f, regionHeightDp(openFlags = 7, bodyHeightDp = 0f, budget = budget), 0.01f)
        assertEquals(40f, regionHeightDp(openFlags = 7, bodyHeightDp = 40f, budget = budget), 0.01f)
        // Content never changes the budget itself.
        assertEquals(budget, budget())
    }

    // --- separation from disclosure state and theme -----------------------

    @Test
    fun disclosureStateIsNotAPaginationInputSoTogglingCannotRepaginate() {
        val base = budget()
        for (flags in 0..7) {
            var state = ReaderDisclosurePolicy.collapsed("lit:1")
            ReaderDisclosureSection.entries.forEach { section ->
                if ((flags and section.flag) != 0) state = state.toggle(section)
            }
            assertEquals(flags, state.openFlags)
            // Nothing in the policy reads the disclosure state, so the budget and
            // the pagination it produces are identical for every combination.
            assertEquals("flags $flags", base, budget())
        }
        // The budget function has no disclosure parameter or field input.
        val budgetMethods = ReaderPagedLayoutPolicy::class.java.methods.filter {
            it.name.startsWith("budget") && !it.isSynthetic
        }
        assertEquals(1, budgetMethods.size)
        assertTrue(
            budgetMethods.first().parameterTypes.none { ReaderDisclosureState::class.java.isAssignableFrom(it) },
        )
        assertTrue(
            ReaderPagedBudget::class.java.declaredFields.none {
                it.type == ReaderDisclosureState::class.java ||
                    it.name.lowercase().contains("disclosureopen")
            },
        )
    }

    @Test
    fun measuredChromeAndParagraphSpacingReplaceTheFirstFrameEstimates() {
        val measured = ReaderPagedLayoutPolicy.budget(
            viewportWidthDp = 392f,
            viewportHeightDp = 600f,
            fontScale = 1.5f,
            lineSpacing = 1.5f,
            marginDp = 20f,
            paragraphSpacingDp = 24f,
            titleHeightDp = 120f,
            disclosureHeaderHeightDp = 100f,
            bottomHeightDp = 80f,
        )
        // 100 dp is the measured FlowRow header; the policy adds its 14 dp group padding/gap.
        assertEquals(120f + 114f + 80f + 3f * 24f, measured.reservedHeightDp, 0.01f)
        assertTrue(measured.disclosureMaxHeightDp >= 0f)
        assertTrue(
            measured.reservedHeightDp + measured.disclosureMaxHeightDp + measured.proseMinHeightDp <= 600.01f,
        )
        val tighter = ReaderPagedLayoutPolicy.budget(
            viewportWidthDp = 392f,
            viewportHeightDp = 600f,
            fontScale = 1.5f,
            lineSpacing = 1.5f,
            marginDp = 20f,
            paragraphSpacingDp = 40f,
            titleHeightDp = 120f,
            disclosureHeaderHeightDp = 100f,
            bottomHeightDp = 80f,
        )
        assertTrue(tighter.reservedHeightDp > measured.reservedHeightDp)
        assertTrue(tighter.disclosureMaxHeightDp <= measured.disclosureMaxHeightDp)
    }

    @Test
    fun shortLandscapeKeepsTheNavigationRowInsideTheViewport() {
        val landscape = budget(width = 816f, height = 392f, fontScale = 1f)
        assertTrue(landscape.disclosureMaxHeightDp >= 0f)
        assertTrue(landscape.disclosureMaxHeightDp <= ReaderPagedLayoutPolicy.MAX_DISCLOSURE_BODY_DP)
        assertTrue(landscape.proseMinHeightDp >= 0f)
        assertTrue(
            landscape.reservedHeightDp + landscape.disclosureMaxHeightDp + landscape.proseMinHeightDp <= 392.01f,
        )
        assertTrue(
            "body floor should yield before overflowing",
            landscape.disclosureMaxHeightDp <= 392f - landscape.reservedHeightDp + 0.01f,
        )
    }

    @Test
    fun thePageThemeCannotReachThePagedBudget() {
        val fields = ReaderPagedBudget::class.java.declaredFields.map { it.name.lowercase() }
        for (banned in listOf("palette", "colour", "color", "theme", "dark", "light", "night")) {
            assertTrue("$banned reached the paged budget: $fields", fields.none { it.contains(banned) })
        }
    }

    @Test
    fun theBudgetIsDeterministicAndSurvivesNonsenseInput() {
        assertEquals(budget(), budget())
        val broken = ReaderPagedLayoutPolicy.budget(
            viewportWidthDp = Float.NaN,
            viewportHeightDp = Float.NaN,
            fontScale = Float.NaN,
            lineSpacing = Float.NaN,
            marginDp = Float.NaN,
        )
        assertTrue(broken.disclosureMaxHeightDp >= 0f)
        assertTrue(
            broken.charBudget in ReaderPagedLayoutPolicy.MIN_CHAR_BUDGET..ReaderPagedLayoutPolicy.MAX_CHAR_BUDGET,
        )
    }

    // --- anchors, first/middle/last page, chapter jump --------------------

    private fun blocks(): List<Block> = (0 until 12).map { index ->
        Block(
            ordinal = index.toLong(),
            chapterIndex = (index / 3).toLong(),
            text = "Paragraph $index " + "word ".repeat(38),
        )
    }

    private fun chapters(): List<Chapter> = (0 until 4).map { index ->
        Chapter(index = index.toLong(), title = "Chapter ${index + 1}", firstOrdinal = index * 3L, blockCount = 3L)
    }

    @Test
    fun anchorsSurviveThePolicyBudgetOnTheFirstMiddleAndLastPage() {
        val layout = paginateBlocks(
            blocks = blocks(),
            options = PaginationOptions(charBudget = budget().charBudget, paragraphGapChars = 10),
            expectedBlockCount = 12L,
        )
        assertTrue("expected several display pages", layout.displayPageCount > 1)

        val first = anchorForDisplayPage(layout, 0)
        assertEquals(0L, first?.ordinal)
        assertEquals(0, first?.utf16Offset)

        val middle = layout.displayPageCount / 2
        val last = layout.displayPageCount - 1
        for (pageIndex in listOf(0, middle, last)) {
            val anchor = anchorForDisplayPage(layout, pageIndex) ?: error("no anchor for page $pageIndex")
            assertEquals(
                "page $pageIndex must resolve back to itself",
                pageIndex,
                displayPageForAnchor(layout, anchor),
            )
        }
    }

    @Test
    fun aChapterJumpLandsOnAPageWhateverThePanelsShow() {
        val charBudget = budget().charBudget
        for (flags in 0..7) {
            // Same budget for every combination, so the same pages and the same
            // chapter-start anchors. Opening a panel cannot move the jump target.
            val layout = paginateBlocks(
                blocks = blocks(),
                options = PaginationOptions(charBudget = charBudget, paragraphGapChars = 10),
                expectedBlockCount = 12L,
            )
            chapters().forEach { chapter ->
                val page = displayPageForAnchor(layout, chapter.firstOrdinal, 0L)
                assertTrue("chapter ${chapter.index} has no page with flags $flags", page != null)
            }
        }
    }

    @Test
    fun aViewportChangeRepaginatesButEveryStoredAnchorStillResolves() {
        val portrait = paginateBlocks(
            blocks = blocks(),
            options = PaginationOptions(charBudget = budget(width = 392f, height = 816f).charBudget),
            expectedBlockCount = 12L,
        )
        val landscape = paginateBlocks(
            blocks = blocks(),
            options = PaginationOptions(charBudget = budget(width = 816f, height = 392f).charBudget),
            expectedBlockCount = 12L,
        )
        assertTrue(landscape.displayPageCount >= portrait.displayPageCount)
        // Every paragraph keeps an ordinal and resolves to some page after the change.
        blocks().forEach { block ->
            assertTrue(
                "ordinal ${block.ordinal} lost its page after rotation",
                displayPageForAnchor(landscape, block.ordinal, 0L) != null,
            )
        }
    }
}
