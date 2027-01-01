package com.litapp.ui

/**
 * RD68 pure layout policy for the paged reader.
 *
 * The device defect: each of the three RD67 disclosure bodies carried its own
 * `heightIn(max = 220.dp)`, so with Tags, Story details and Chapters open the
 * header could claim 660 dp plus titles, the weighted prose area collapsed and
 * the Previous/page/Next row was pushed past the bottom of the screen. This
 * policy replaces the three independent budgets with one aggregate cap plus a
 * prose reservation. The Compose caller measures the actual paged column, title
 * block, disclosure header and bottom navigation block with `onSizeChanged` and
 * passes them in; the estimates below are only the first-frame fallback.
 *
 * Deliberately not an input: which panels are open. The region is capped
 * whatever its contents, so opening or closing a panel can never change
 * [ReaderPagedBudget.charBudget]. That is what keeps expansion and collapse
 * from repaginating the work, moving the current display page, writing reading
 * progress or restarting narration.
 *
 * When measured chrome leaves less than one full body line plus the bounded
 * disclosure floor, [ReaderPagedBudget.useScrollFallback] is true. The paged
 * screen then renders the column as one bounded scroll container (expanded
 * bodies inline, no nested scroll) rather than a fixed paged layout with a
 * zero-height prose or disclosure area. The fallback decision depends only on
 * the viewport, typography and measured chrome, never on disclosure state.
 */
internal object ReaderPagedLayoutPolicy {

    /** Aggregate cap for every expanded disclosure body together, replacing the old per-body 220 dp. */
    const val MAX_DISCLOSURE_BODY_DP = 224f

    /** Smallest region that still shows a scrollable body on a very short viewport. */
    const val MIN_DISCLOSURE_BODY_DP = 48f

    /** Prose lines the header tries to leave on screen when the viewport allows it. */
    const val MIN_PROSE_LINES = 4

    /** A fixed paged column needs at least one complete body line plus the disclosure floor. */
    const val MIN_PAGED_PROSE_LINES = 1

    /** Clamp on the character budget. The lower bound is deliberately small for large text. */
    const val MIN_CHAR_BUDGET = 40
    const val MAX_CHAR_BUDGET = 1800

    private const val BASE_TEXT_SP = ReaderSettings.BASE_TEXT_SP
    private const val MIN_FONT_SCALE = 0.1f
    private const val MAX_FONT_SCALE = 8f
    private const val MIN_LINE_SPACING = 0.5f
    private const val MAX_LINE_SPACING = 6f
    private const val MAX_MARGIN_DP = 512f
    private const val MAX_PARAGRAPH_SPACING_DP = 256f
    private const val MAX_VIEWPORT_DP = 10_000f

    // First-frame chrome estimates. Measured values replace these in Screens.kt.
    private const val TITLE_BLOCK_DP = 76f
    private const val TITLE_LINE_DP = 36f
    private const val HEADER_CHIP_DP = 48f
    private const val HEADER_ROW_GAP_DP = 6f
    private const val DISCLOSURE_GROUP_CHROME_DP = 14f // 4 top + 6 spacing + 4 bottom
    private const val NAV_ROW_DP = 56f
    private const val BLOCK_GAP_COUNT = 3f // title block, disclosure group, prose and bottom block

    private const val CHIP_CHAR_DP = 7.2f // 13 sp semibold advance, about 0.55 em
    private const val CHIP_PADDING_DP = 24f // 12 dp horizontal padding either side
    private const val CHIP_GLYPH_DP = 18f // + / minus glyph plus 6 dp spacing
    private const val CHIP_GAP_DP = 8f
    private const val AVG_CHAR_EM = 0.46f

    /**
     * One deterministic budget for the paged column.
     *
     * [viewportHeightDp] is the actual available height of the paged column when
     * measured; [titleHeightDp], [disclosureHeaderHeightDp] and [bottomHeightDp]
     * are the measured px-to-dp heights of the non-prose blocks. Their null
     * defaults use conservative estimates so the pure tests and first frame still
     * work without a layout pass. [paragraphSpacingDp] is the reader's column
     * spacing and is multiplied by the three gaps between the four blocks.
     */
    fun budget(
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        fontScale: Float,
        lineSpacing: Float,
        marginDp: Float,
        paragraphSpacingDp: Float = 18f,
        titleHeightDp: Float? = null,
        disclosureHeaderHeightDp: Float? = null,
        bottomHeightDp: Float? = null,
    ): ReaderPagedBudget {
        val width = viewportWidthDp.takeIf { it.isFinite() && it > 0f }
            ?.coerceAtMost(MAX_VIEWPORT_DP) ?: 1f
        val height = viewportHeightDp.takeIf { it.isFinite() && it > 0f }
            ?.coerceAtMost(MAX_VIEWPORT_DP) ?: 1f
        val scale = fontScale.takeIf { it.isFinite() && it > 0f }
            ?.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE) ?: 1f
        val spacing = lineSpacing.takeIf { it.isFinite() && it > 0f }
            ?.coerceIn(MIN_LINE_SPACING, MAX_LINE_SPACING) ?: 1.5f
        val margin = marginDp.takeIf { it.isFinite() }?.coerceIn(0f, MAX_MARGIN_DP) ?: 20f
        val paragraph = paragraphSpacingDp.takeIf { it.isFinite() }
            ?.coerceIn(0f, MAX_PARAGRAPH_SPACING_DP) ?: 18f
        val contentWidthDp = (width - margin * 2f).coerceAtLeast(1f)

        val bodyLineDp = BASE_TEXT_SP * scale * spacing
        val proseMinFull = bodyLineDp * MIN_PROSE_LINES
        val titleEstimate = TITLE_BLOCK_DP + (scale - 1f).coerceAtLeast(0f) * TITLE_LINE_DP
        val titleDp = titleHeightDp
            ?.takeIf { it.isFinite() && it >= 0f }
            ?.coerceAtMost(MAX_VIEWPORT_DP)
            ?: titleEstimate
        val headerEstimate = headerControlHeightDp(contentWidthDp, scale) + DISCLOSURE_GROUP_CHROME_DP
        val measuredHeaderDp = disclosureHeaderHeightDp
            ?.takeIf { it.isFinite() && it >= 0f }
            ?.coerceAtMost(MAX_VIEWPORT_DP)
        // The FlowRow always contains at least one 48 dp header row, even if a
        // transient measurement reports 0 during the first layout pass.
        val headerDp = if (measuredHeaderDp != null) {
            measuredHeaderDp.coerceAtLeast(HEADER_CHIP_DP) + DISCLOSURE_GROUP_CHROME_DP
        } else {
            headerEstimate
        }
        val bottomDp = (
            bottomHeightDp
                ?.takeIf { it.isFinite() && it >= 0f }
                ?.coerceAtMost(MAX_VIEWPORT_DP)
                ?: NAV_ROW_DP
            ).coerceAtLeast(NAV_ROW_DP)
        val reserved = titleDp + headerDp + bottomDp + BLOCK_GAP_COUNT * paragraph

        // Navigation and the headers always fit: the paged column height is the
        // only upper bound. Prose gets its minimum when it fits, then the
        // disclosure floor, then everything else; navigation is never pushed out.
        // If even one full prose line plus the disclosure floor does not fit, the
        // screen must use the bounded scrolling fallback instead of clipping.
        val availableForProseAndBody = (height - reserved).coerceAtLeast(0f)
        val minimumPagedProse = bodyLineDp * MIN_PAGED_PROSE_LINES
        val useScrollFallback = availableForProseAndBody < minimumPagedProse + MIN_DISCLOSURE_BODY_DP
        val proseReserve = if (useScrollFallback) {
            0f
        } else {
            proseMinFull.coerceAtMost(
                (availableForProseAndBody - MIN_DISCLOSURE_BODY_DP).coerceAtLeast(0f),
            )
        }
        val disclosureMaxHeightDp = if (useScrollFallback) {
            0f
        } else {
            (availableForProseAndBody - proseReserve).coerceIn(0f, MAX_DISCLOSURE_BODY_DP)
        }

        val charsPerLine = contentWidthDp / (BASE_TEXT_SP * scale * AVG_CHAR_EM)
        val proseHeightForChars = (availableForProseAndBody - disclosureMaxHeightDp)
            .coerceAtLeast(bodyLineDp)
        val proseLines = (proseHeightForChars / bodyLineDp).coerceAtLeast(1f)
        val charBudget = (charsPerLine * proseLines).toInt().coerceIn(MIN_CHAR_BUDGET, MAX_CHAR_BUDGET)

        return ReaderPagedBudget(
            disclosureMaxHeightDp = disclosureMaxHeightDp,
            proseMinHeightDp = proseReserve,
            reservedHeightDp = reserved,
            charBudget = charBudget,
            useScrollFallback = useScrollFallback,
        )
    }

    /**
     * Height the three header controls take: one row when they fit, more when a
     * larger text scale or a narrow width makes the FlowRow wrap. Includes the
     * + / minus glyph and the internal 6 dp gap so a narrow page does not
     * underestimate the row count.
     */
    private fun headerControlHeightDp(contentWidthDp: Float, fontScale: Float): Float {
        var rows = 1
        var used = 0f
        ReaderDisclosureSection.entries.forEach { section ->
            val chipDp = section.title.length * CHIP_CHAR_DP * fontScale + CHIP_PADDING_DP + CHIP_GLYPH_DP
            val needed = if (used <= 0f) chipDp else used + CHIP_GAP_DP + chipDp
            if (used > 0f && needed > contentWidthDp) {
                rows += 1
                used = chipDp
            } else {
                used = needed
            }
        }
        return rows * HEADER_CHIP_DP + (rows - 1) * HEADER_ROW_GAP_DP
    }
}

/**
 * What the paged header and the pagination pass both need, from one measured
 * viewport and measured chrome. Priority ladder: navigation/header fit, then
 * prose minimum when it fits, then the disclosure floor.
 *
 * While [useScrollFallback] is false, [reservedHeightDp] plus
 * [disclosureMaxHeightDp] plus [proseMinHeightDp] never exceeds the paged
 * column height, [proseMinHeightDp] is at least one full body line, and
 * [disclosureMaxHeightDp] is at least
 * [ReaderPagedLayoutPolicy.MIN_DISCLOSURE_BODY_DP] (and at most
 * [ReaderPagedLayoutPolicy.MAX_DISCLOSURE_BODY_DP]). When it is true the
 * column cannot hold the reserved chrome plus a usable prose/disclosure pair:
 * [proseMinHeightDp] and [disclosureMaxHeightDp] are 0, [reservedHeightDp] may
 * exceed the column height, and the caller must use the bounded scrolling
 * fallback.
 */
internal data class ReaderPagedBudget(
    /** Aggregate cap for all expanded disclosure bodies; 0 in the scrolling fallback. */
    val disclosureMaxHeightDp: Float,
    /** Space the header guarantees for reading text while paged; 0 in the scrolling fallback. */
    val proseMinHeightDp: Float,
    /** Measured or estimated title, disclosure header, bottom nav and three column gaps. */
    val reservedHeightDp: Float,
    /** Characters per display page, for [com.litapp.core.PaginationOptions]. */
    val charBudget: Int,
    /** True when measured chrome leaves no usable fixed prose/disclosure area. */
    val useScrollFallback: Boolean = false,
)
