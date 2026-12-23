package com.litapp.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberToolsDirectoryTest {
    private val groups = memberToolGroups()
    private val rows = groups.flatMap { it.rows }

    private fun row(id: String): MemberToolRow =
        rows.firstOrNull { it.id == id } ?: error("Missing row $id")

    @Test
    fun directoryPassesValidationAndHasExpectedGroups() {
        assertEquals(listOf("creator", "settings", "support", "activity"), groups.map { it.id })
        assertEquals(
            listOf("Creator tools", "Settings", "Support & editorial", "Activity & following"),
            groups.map { it.title },
        )
        assertTrue(validateMemberTools(groups).isEmpty())
        assertEquals(validateMemberTools(groups), emptyList<String>())
    }

    @Test
    fun creatorToolsCoverPublishedDraftsPendingSentBackStatsAndSeries() {
        val expected = mapOf(
            "works_published" to BrowserDestination.WorksPublished,
            "works_drafts" to BrowserDestination.Account,
            "works_pending" to BrowserDestination.Account,
            "works_sent_back" to BrowserDestination.Account,
            "works_stats" to BrowserDestination.Account,
            "series_manage" to BrowserDestination.SeriesManage,
        )
        val creator = groups.first { it.id == "creator" }
        assertEquals(expected.keys, creator.rows.map { it.id }.toSet())
        expected.forEach { (id, destination) ->
            val tool = row(id)
            assertEquals(destination, tool.browserDestination)
            assertEquals("Website", tool.sourceLabel)
            assertTrue(tool.requiresSiteSignIn)
            assertTrue(tool.title.isNotBlank())
            assertTrue(tool.actionLabel.isNotBlank())
            assertTrue(tool.subtitle.contains("Opens website"))
        }
        assertTrue(row("series_manage").subtitle.contains("not Reader series progression"))
    }

    @Test
    fun creatorRowsNeverClaimNativeDraftOrStatsAccess() {
        val drafts = row("works_drafts")
        assertTrue(drafts.subtitle.contains("never opened or stored"))
        assertEquals(BrowserDestination.Account, drafts.browserDestination)

        val stats = row("works_stats")
        assertTrue(stats.subtitle.contains("never downloaded automatically"))
        assertEquals(BrowserDestination.Account, stats.browserDestination)

        val published = row("works_published")
        assertTrue(published.subtitle.contains("No native summary"))
        assertTrue(published.subtitle.contains("authorized published data"))

        listOf("works_drafts", "works_pending", "works_sent_back", "works_stats").forEach { id ->
            assertEquals(BrowserDestination.Account, row(id).browserDestination)
        }
    }

    @Test
    fun settingsSeparateProfileOptionsNotificationsAndLocalIndicators() {
        val settings = groups.first { it.id == "settings" }
        assertEquals(setOf("profile", "options", "notifications"), settings.rows.map { it.id }.toSet())
        assertEquals(BrowserDestination.Profile, row("profile").browserDestination)
        assertEquals(BrowserDestination.Account, row("options").browserDestination)
        assertEquals(BrowserDestination.Account, row("notifications").browserDestination)
        assertTrue(row("options").subtitle.contains("no direct route fragment"))
        assertTrue(row("notifications").subtitle.contains("Local new indicators"))
        assertTrue(row("notifications").subtitle.contains("do not change website settings"))
        assertTrue(row("profile").subtitle.contains("not copied into the app"))
        settings.rows.forEach { tool ->
            assertTrue(tool.requiresSiteSignIn)
            assertTrue(tool.subtitle.contains("Opens website"))
        }
    }

    @Test
    fun supportCoversEditorsHelpFaqAndFeedbackWithoutComposer() {
        val expected = mapOf(
            "editors_program" to BrowserDestination.EditorsProgram,
            "help" to BrowserDestination.Faq,
            "faq" to BrowserDestination.Faq,
            "feedback" to BrowserDestination.Account,
            "new_feedback" to BrowserDestination.Account,
            "my_feedback" to BrowserDestination.Account,
        )
        val support = groups.first { it.id == "support" }
        assertEquals(expected.keys, support.rows.map { it.id }.toSet())
        expected.forEach { (id, destination) ->
            assertEquals(destination, row(id).browserDestination)
            assertTrue(row(id).subtitle.contains("Opens website"))
            assertTrue(row(id).subtitle.contains("pinned browser") || row(id).subtitle.contains("Control Panel root"))
        }
        assertTrue(row("feedback").subtitle.contains("no composer is opened automatically"))
        assertTrue(row("feedback").subtitle.contains("never inspected"))
        assertTrue(row("new_feedback").subtitle.contains("never submitted"))
        assertTrue(row("my_feedback").subtitle.contains("never inspected"))
        assertTrue(row("editors_program").subtitle.contains("pinned browser"))
    }

    @Test
    fun activityHandoffCoversAllActivityAuthorsFollowingAndFollowers() {
        val expected = mapOf(
            "activity_all" to BrowserDestination.ActivityAll,
            "activity_works" to BrowserDestination.Account,
            "activity_my_activity" to BrowserDestination.Account,
            "activity_my_comments" to BrowserDestination.Account,
            "authors_activity_latest_works" to BrowserDestination.AuthorsActivity,
            "authors_activity_news_updates" to BrowserDestination.Account,
            "following" to BrowserDestination.Following,
            "followers" to BrowserDestination.Account,
        )
        val activity = activityHandoffGroup()
        assertEquals("activity", activity.id)
        assertEquals(expected.keys, activity.rows.map { it.id }.toSet())
        expected.forEach { (id, destination) ->
            val tool = activity.rows.first { it.id == id }
            assertEquals(destination, tool.browserDestination)
            assertEquals("Website", tool.sourceLabel)
            assertTrue(tool.requiresSiteSignIn)
            assertTrue(tool.subtitle.contains("Opens website"))
        }
    }

    @Test
    fun activityHandoffGroupIsIncludedInDirectory() {
        val fromDirectory = groups.first { it.id == "activity" }
        assertEquals(activityHandoffGroup(), fromDirectory)
    }

    @Test
    fun activityLabelsExplainNativeSubsetAndWebsiteFirstFollowing() {
        assertTrue(row("activity_all").subtitle.contains("native subset"))
        assertTrue(row("activity_all").subtitle.contains("Published Current/Archived"))
        listOf("following", "followers").forEach { id ->
            assertTrue(row(id).subtitle.contains("no follow or unfollow action"))
        }
        assertTrue(row("authors_activity_latest_works").subtitle.contains("not enabled without verified scope"))
        assertTrue(row("authors_activity_news_updates").subtitle.contains("unconfirmed"))
    }

    @Test
    fun helpAndFaqArePublicWhileAccountToolsRequireSiteSignIn() {
        val publicIds = setOf("help", "faq")
        publicIds.forEach { id ->
            val tool = row(id)
            assertFalse(tool.requiresSiteSignIn)
            assertEquals(BrowserDestination.Faq, tool.browserDestination)
            assertTrue(tool.subtitle.contains("no site sign-in required"))
        }
        rows.filterNot { it.id in publicIds }.forEach { tool ->
            assertTrue("Expected site sign-in for ${tool.id}", tool.requiresSiteSignIn)
        }
    }

    @Test
    fun allRowsUseApprovedEnumeratedDestinationsWithoutQueryOrCredentials() {
        rows.forEach { tool ->
            assertTrue(tool.browserDestination in BrowserDestination.entries)
            assertTrue(isApprovedBrowserDestination(tool.browserDestination.url))
            val uri = java.net.URI(tool.browserDestination.url)
            assertEquals("https", uri.scheme)
            assertEquals("www.literotica.com", uri.host)
            assertEquals(-1, uri.port)
            assertNull(uri.userInfo)
            assertNull(uri.rawQuery)
        }
    }

    @Test
    fun allRowsUseWebsiteSourceLabelAndNonBlankLabels() {
        rows.forEach { tool ->
            assertEquals("Website", tool.sourceLabel)
            assertEquals(tool.browserDestination.action, tool.actionLabel)
            assertTrue(tool.id.isNotBlank())
            assertTrue(tool.title.isNotBlank())
            assertTrue(tool.subtitle.isNotBlank())
            assertTrue(tool.actionLabel.isNotBlank())
        }
    }

    @Test
    fun rowIdsAreUniqueAcrossGroups() {
        val ids = rows.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.size >= 23)
    }

    @Test
    fun noTextContainsInterpolationUrlsQueriesOrSecrets() {
        val texts = groups.flatMap { group ->
            listOf(group.id, group.title) + group.rows.flatMap { tool ->
                listOf(tool.id, tool.title, tool.subtitle, tool.sourceLabel, tool.actionLabel)
            }
        }
        texts.forEach { text ->
            assertFalse(text, text.contains("{"))
            assertFalse(text, text.contains("}"))
            assertFalse(text, text.contains("https://", ignoreCase = true))
            assertFalse(text, text.contains("http://", ignoreCase = true))
            assertFalse(text, text.contains("token=", ignoreCase = true))
            assertFalse(text, text.contains("Bearer", ignoreCase = true))
            assertFalse(text, text.contains("eyJ", ignoreCase = true))
            assertFalse(text, text.contains("password", ignoreCase = true))
            assertFalse(text, text.contains("secret", ignoreCase = true))
        }
    }

    @Test
    fun validatorRejectsBlankFieldsDuplicatesAndUnsafeText() {
        val sample = groups.first().rows.first()
        assertTrue(validateMemberTools(emptyList()).isNotEmpty())
        assertTrue(validateMemberTools(listOf(MemberToolGroup(" ", " ", listOf(sample)))).isNotEmpty())
        assertTrue(
            validateMemberTools(
                listOf(MemberToolGroup("g", "Group", listOf(sample.copy(id = " ")))),
            ).any { it.contains("row id must not be blank") },
        )
        assertTrue(
            validateMemberTools(
                listOf(MemberToolGroup("g", "Group", listOf(sample.copy(title = " ", subtitle = " ")))),
            ).any { it.contains("title must not be blank") },
        )
        val duplicate = MemberToolGroup("g1", "Group", listOf(sample, sample))
        assertTrue(validateMemberTools(listOf(duplicate)).any { it.contains("duplicate row id") })
        val duplicateGroups = listOf(
            MemberToolGroup("g", "Group", listOf(sample)),
            MemberToolGroup("g", "Group", listOf(sample.copy(id = "other"))),
        )
        assertTrue(validateMemberTools(duplicateGroups).any { it.contains("duplicate group id") })
        listOf(
            sample.copy(subtitle = "Open {user} now"),
            sample.copy(subtitle = "Open https://evil.example/my/"),
            sample.copy(subtitle = "Open ?token=abc"),
            sample.copy(subtitle = "Bearer eyJsecret"),
        ).forEach { bad ->
            assertTrue(
                validateMemberTools(listOf(MemberToolGroup("g", "Group", listOf(bad))))
                    .any { it.contains("interpolation placeholders, URLs, queries or secrets") },
            )
        }
    }

    @Test
    fun unknownRoutesFallBackToControlPanelRootViaResolver() {
        listOf(null, "", "https://evil.example/my/", "https://www.literotica.com/my/?token=secret").forEach { url ->
            assertEquals(BrowserDestination.Account, resolveBrowserDestination(url))
        }
        val unobservedRoutes = listOf(
            "https://www.literotica.com/my/#/works/stories/drafts",
            "https://www.literotica.com/my/#/works/stories/pending",
            "https://www.literotica.com/my/#/works/stories/sent-back",
            "https://www.literotica.com/my/#/works/stories/stats",
            "https://www.literotica.com/my/#/options",
            "https://www.literotica.com/my/#/notifications",
            "https://www.literotica.com/my/#/followers",
            "https://www.literotica.com/my/#/activity/news",
            "https://www.literotica.com/my/#/feedback",
        )
        unobservedRoutes.forEach { url ->
            assertEquals(BrowserDestination.Account, resolveBrowserDestination(url))
            assertNull(browserDestinationFor(url))
        }
        listOf(
            "works_drafts",
            "works_pending",
            "works_sent_back",
            "works_stats",
            "options",
            "notifications",
            "activity_works",
            "activity_my_activity",
            "activity_my_comments",
            "authors_activity_news_updates",
            "followers",
            "feedback",
            "new_feedback",
            "my_feedback",
        ).forEach { id ->
            assertEquals(BrowserDestination.Account, row(id).browserDestination)
        }
    }
}
