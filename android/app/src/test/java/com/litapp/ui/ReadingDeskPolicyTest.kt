package com.litapp.ui

import com.litapp.data.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingDeskPolicyTest {

    // ---- Synopses: plain text only, no null-like or markup-only content ----

    @Test
    fun clean_keeps_plain_text_and_decodes_entities() {
        assertEquals("A quiet story & more.", StorySynopsisPolicy.clean("  A quiet story &amp; more.  "))
    }

    @Test
    fun clean_strips_markup_and_collapses_whitespace() {
        assertEquals("Hello world again.", StorySynopsisPolicy.clean("<p>Hello <b>world</b>\n\n again.</p>"))
    }

    @Test
    fun clean_rejects_null_blank_markup_only_and_null_like() {
        assertEquals("", StorySynopsisPolicy.clean(null))
        assertEquals("", StorySynopsisPolicy.clean(""))
        assertEquals("", StorySynopsisPolicy.clean("   \n\t "))
        assertEquals("", StorySynopsisPolicy.clean("<div><br/></div>"))
        assertEquals("", StorySynopsisPolicy.clean("null"))
        assertEquals("", StorySynopsisPolicy.clean(" NULL "))
        assertEquals("", StorySynopsisPolicy.clean("undefined"))
        assertEquals("", StorySynopsisPolicy.clean("..."))
    }

    @Test
    fun preview_short_text_is_not_expandable() {
        val preview = StorySynopsisPolicy.preview("A short summary.")
        assertFalse(preview.expandable)
        assertEquals("A short summary.", preview.short)
    }

    @Test
    fun preview_long_text_cuts_at_word_boundary_and_marks_expandable() {
        val text = (1..80).joinToString(" ") { "word$it" }
        val preview = StorySynopsisPolicy.preview(text, limit = 30)
        assertTrue(preview.expandable)
        assertTrue(preview.short.endsWith("\u2026"))
        assertTrue(preview.short.length <= 31)
        assertEquals(text, preview.full)
        assertFalse(preview.short.contains("word99"))
    }

    // ---- Reliable duration only ----

    @Test
    fun duration_absent_for_zero_or_unknown_word_counts() {
        assertNull(StoryDurationPolicy.label(0))
        assertNull(StoryDurationPolicy.label(-5))
    }

    @Test
    fun duration_label_derives_from_word_count() {
        val label = StoryDurationPolicy.label(6000)
        assertTrue(label != null && label.startsWith("about ") && label.endsWith(" min"))
    }

    // ---- Disclosure reducer ----

    @Test
    fun toggle_opens_one_work_and_switching_collapses_previous() {
        val base = StoryDisclosureState(listKey = "search|q1")
        val a = base.toggle("lit:story-a")
        assertTrue(a.isOpen("lit:story-a"))
        assertFalse(a.isOpen("lit:story-b"))
        val b = a.toggle("lit:story-b")
        assertFalse(b.isOpen("lit:story-a"))
        assertTrue(b.isOpen("lit:story-b"))
        assertNull(b.toggle("lit:story-b").openWorkId)
    }

    @Test
    fun toggle_same_work_twice_closes() {
        val open = StoryDisclosureState("l").toggle("w")
        val closed = open.toggle("w")
        assertNull(closed.openWorkId)
        assertEquals(closed, closed.collapse())
    }

    @Test
    fun same_title_different_ids_open_only_the_selected_id() {
        val state = StoryDisclosureState("l").toggle("lit:id-2")
        assertFalse(state.isOpen("lit:id-1"))
        assertTrue(state.isOpen("lit:id-2"))
    }

    @Test
    fun page_append_keeps_open_row_but_replaced_list_key_closes() {
        val state = StoryDisclosureState("search|same").toggle("w1")
        assertEquals(state, state.replacedBy("search|same"))
        assertEquals(StoryDisclosureState("search|new"), state.replacedBy("search|new"))
    }

    @Test
    fun removed_or_expired_work_closes_panel() {
        val state = StoryDisclosureState("l").toggle("w1")
        assertEquals(state, state.retainExisting(setOf("w1", "w2")))
        assertNull(state.retainExisting(setOf("w2")).openWorkId)
    }

    @Test
    fun list_key_includes_route_list_query_page_and_session_but_not_raw_query_text() {
        val key = StoryDisclosureState.listKey("Search", "results", "private query words", page = 2, sessionGeneration = 4L)
        assertTrue(key.startsWith("Search|results|q"))
        assertTrue(key.endsWith("|p2|s4"))
        assertFalse(key.contains("private"))
        assertEquals(key, StoryDisclosureState.listKey("Search", "results", "  PRIVATE query words ", page = 2, sessionGeneration = 4L))
        assertTrue(key != StoryDisclosureState.listKey("Search", "results", "other", page = 2, sessionGeneration = 4L))
        assertTrue(key != StoryDisclosureState.listKey("Search", "results", "private query words", page = 3, sessionGeneration = 4L))
        assertTrue(key != StoryDisclosureState.listKey("Search", "results", "private query words", page = 2, sessionGeneration = 5L))
    }

    // ---- Semantics and labels ----

    @Test
    fun info_button_names_title_and_expanded_state() {
        assertEquals("Story info, Salt Water, collapsed", StorySelectorPolicy.infoLabel("Salt Water", false))
        assertEquals("Story info, Salt Water, expanded", StorySelectorPolicy.infoLabel(" Salt Water ", true))
        assertEquals("Collapsed", StorySelectorPolicy.infoState(false))
        assertEquals("Expanded", StorySelectorPolicy.infoState(true))
    }

    @Test
    fun read_label_uses_true_author_and_optional_duration() {
        assertEquals("Dawn by Mira, about 5 min. Read story.", StorySelectorPolicy.openLabel("Dawn", "Mira", "about 5 min"))
        assertEquals("Dawn. Read story.", StorySelectorPolicy.openLabel("Dawn", "", null))
        assertEquals("Dawn by Mira, about 5 min. Resume story.", StorySelectorPolicy.openLabel("Dawn", "Mira", "about 5 min", "Resume"))
    }

    @Test
    fun metadata_line_omits_missing_parts() {
        assertEquals("Poems \u00b7 about 2 min", StorySelectorPolicy.metadataLine("Poems", "about 2 min"))
        assertEquals("Poems", StorySelectorPolicy.metadataLine("Poems", null))
        assertEquals("about 2 min", StorySelectorPolicy.metadataLine("", "about 2 min"))
        assertEquals("", StorySelectorPolicy.metadataLine("  ", null))
    }

    @Test
    fun primary_action_label_resumes_only_when_requested() {
        assertEquals("Read", StorySelectorPolicy.primaryActionLabel(false))
        assertEquals("Resume", StorySelectorPolicy.primaryActionLabel(true))
    }

    @Test
    fun reading_status_drives_lead_and_row_action_labels_without_changing_info_label() {
        assertEquals("Resume", StorySelectorPolicy.primaryActionLabel(ReadingStatus.InProgress))
        assertEquals("Read", StorySelectorPolicy.primaryActionLabel(ReadingStatus.Unread))
        assertEquals("Read", StorySelectorPolicy.primaryActionLabel(ReadingStatus.Completed))
        assertEquals(
            "Harbor Light by Mira, about 7 min. Resume story.",
            StorySelectorPolicy.openLabel(
                "Harbor Light",
                "Mira",
                "about 7 min",
                StorySelectorPolicy.primaryActionLabel(ReadingStatus.InProgress),
            ),
        )
        assertEquals(
            "Quiet Meadow. Read story.",
            StorySelectorPolicy.openLabel(
                "  Quiet Meadow  ",
                "   ",
                null,
                StorySelectorPolicy.primaryActionLabel(ReadingStatus.Unread),
            ),
        )
        assertEquals(
            "Story info, Harbor Light, expanded",
            StorySelectorPolicy.infoLabel("Harbor Light", true),
        )
    }

    @Test
    fun reconcile_other_list_family_sync_keeps_origin_panel_open() {
        val search = StoryDisclosureState("Search|results|q1|p0|s0").toggle("w1")
        assertTrue(search.reconcile("Details|similar|q2|p0|s0", setOf("w9")).isOpen("w1"))
        assertEquals("Search|results|q1|p0|s0", search.reconcile("Details|similar|q2|p0|s0", setOf("w9")).listKey)
        val library = StoryDisclosureState("Library|downloads").toggle("w1")
        assertTrue(library.reconcile("Library|shelf:LongReads", setOf("w2")).isOpen("w1"))
        val accountList = StoryDisclosureState("AccountList|list:5|s1").toggle("w1")
        assertTrue(accountList.reconcile("AccountList|list:6|s1", setOf("w1")).isOpen("w1"))
    }

    @Test
    fun meta_text_dedupes_identical_duration_and_keeps_distinct_status() {
        assertEquals(
            "Author \u00b7 about 106 min",
            StorySelectorPolicy.metaText("Author", "about 106 min", "about 106 min"),
        )
        assertEquals(
            "Author \u00b7 about 106 min \u00b7 In progress \u00b7 5 min left",
            StorySelectorPolicy.metaText("Author", "about 106 min", "In progress \u00b7 5 min left"),
        )
        assertEquals(
            "Author \u00b7 Completed \u00b7 On this device \u00b7 Contest winner",
            StorySelectorPolicy.metaText("Author", null, "Completed", saved = true, winner = true),
        )
        assertEquals(
            "Author \u00b7 about 5 min",
            StorySelectorPolicy.metaText("Author", "about 5 min", "  "),
        )
    }

    @Test
    fun meta_text_preserves_coincidentally_equal_independent_fields() {
        assertEquals(
            "Author \u00b7 Author",
            StorySelectorPolicy.metaText("Author", null, "Author"),
        )
        assertEquals(
            "Author \u00b7 Author \u00b7 On this device \u00b7 Contest winner",
            StorySelectorPolicy.metaText("Author", null, "Author", saved = true, winner = true),
        )
        assertEquals(
            "Author \u00b7 about 106 min",
            StorySelectorPolicy.metaText("Author", "about 106 min", "about 106 min"),
        )
    }

    @Test
    fun density_policy_uses_spine_in_compact_and_jacket_in_spacious() {
        assertFalse(StoryRowDensityPolicy.usesJacket(LayoutDensity.Compact))
        assertTrue(StoryRowDensityPolicy.usesSpine(LayoutDensity.Compact))
        assertTrue(StoryRowDensityPolicy.usesJacket(LayoutDensity.Spacious))
        assertFalse(StoryRowDensityPolicy.usesSpine(LayoutDensity.Spacious))
    }

    @Test
    fun offline_hit_disclosure_keys_same_work_ordinals_separately_and_closes_on_query_change() {
        val queryKey = StoryDisclosureState.listKey("Offline", "hits", query = "harbor lantern")
        val workId = "lit:harbor-story"
        val firstHit = "$workId:0"
        val secondHit = "$workId:1"

        val openFirst = StoryDisclosureState(queryKey).toggle(firstHit)
        assertTrue(openFirst.isOpen(firstHit))
        assertFalse(openFirst.isOpen(secondHit))
        assertFalse(openFirst.isOpen(workId))

        val openSecond = openFirst.toggle(secondHit)
        assertFalse(openSecond.isOpen(firstHit))
        assertTrue(openSecond.isOpen(secondHit))

        val replacedKey = StoryDisclosureState.listKey("Offline", "hits", query = "quiet meadow")
        assertTrue(replacedKey != queryKey)
        assertNull(openSecond.reconcile(replacedKey, setOf(firstHit, secondHit)).openWorkId)
    }

    @Test
    fun offline_hits_list_key_hashes_query_without_query_text() {
        val key = StoryDisclosureState.listKey("Offline", "hits", query = "  Harbor Lantern  ")
        assertTrue(Regex("Offline\\|hits\\|q\\d+\\|p0\\|s0").matches(key))
        assertFalse(key.contains("Harbor", ignoreCase = true))
        assertFalse(key.contains("Lantern", ignoreCase = true))
        assertEquals(key, StoryDisclosureState.listKey("Offline", "hits", query = "harbor lantern"))
        assertTrue(key != StoryDisclosureState.listKey("Offline", "hits", query = "quiet meadow"))
    }

    @Test
    fun reconcile_same_family_replacement_closes_but_append_keeps() {
        val state = StoryDisclosureState("Search|results|q1|p0|s0").toggle("w1")
        assertTrue(state.reconcile("Search|results|q1|p0|s0", setOf("w1", "w2")).isOpen("w1"))
        assertNull(state.reconcile("Search|results|q2|p0|s0", setOf("w1")).openWorkId)
        assertNull(state.reconcile("Search|results|q1|p0|s0", setOf("w2")).openWorkId)
        val library = StoryDisclosureState("Library|downloads").toggle("w1")
        assertNull(library.reconcile("Library|downloads", setOf("w2")).openWorkId)
    }

    @Test
    fun extra_metric_omits_blank_and_duplicate_duration_only() {
        assertNull(StorySelectorPolicy.extraMetric(null, "about 5 min"))
        assertNull(StorySelectorPolicy.extraMetric("   ", "about 5 min"))
        assertNull(StorySelectorPolicy.extraMetric("about 5 min", " about 5 min "))
        assertEquals("Most read", StorySelectorPolicy.extraMetric("  Most read  ", "about 5 min"))
        assertEquals("Author", StorySelectorPolicy.extraMetric("Author", null))
        assertEquals("Completed", StorySelectorPolicy.extraMetric("Completed", "about 5 min"))
    }

    @Test
    fun lead_meta_uses_true_author_and_reliable_duration_and_omits_blanks() {
        assertEquals("Mira \u00b7 about 7 min", StorySelectorPolicy.leadMeta("  Mira  ", " about 7 min "))
        assertEquals("Mira", StorySelectorPolicy.leadMeta("Mira", null))
        assertEquals("about 7 min", StorySelectorPolicy.leadMeta("   ", "about 7 min"))
        assertEquals("", StorySelectorPolicy.leadMeta("   ", null))
        assertEquals("", StorySelectorPolicy.leadMeta("", "  "))
    }

    @Test
    fun meta_text_omits_all_empty_fields_and_trims_author_duration_and_extra() {
        assertEquals("", StorySelectorPolicy.metaText("   ", null, "  "))
        assertEquals(
            "Mira \u00b7 about 5 min \u00b7 Most read",
            StorySelectorPolicy.metaText("  Mira  ", "  about 5 min  ", "  Most read  "),
        )
        assertEquals(
            "Mira \u00b7 about 5 min",
            StorySelectorPolicy.metaText("  Mira  ", " about 5 min ", "  about 5 min  "),
        )
    }
}
