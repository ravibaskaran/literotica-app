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
    fun creatorToolsCoverOnlyObservedPublishedAndSeriesRoutes() {
        val expected = mapOf(
            "works_published" to BrowserDestination.WorksPublished,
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
    fun hiddenCreatorSettingsSupportAndActivityRowsAreNotListed() {
        val hiddenIds = setOf(
            "works_drafts",
            "works_pending",
            "works_sent_back",
            "works_stats",
            "options",
            "notifications",
            "feedback",
            "new_feedback",
            "my_feedback",
            "activity_works",
            "activity_my_activity",
            "activity_my_comments",
            "authors_activity_news_updates",
            "followers",
        )
        hiddenIds.forEach { id ->
            assertTrue("Expected $id to be hidden", rows.none { it.id == id })
        }
        assertTrue(row("works_published").subtitle.contains("No native summary"))
        assertTrue(row("works_published").subtitle.contains("authorized published data"))
    }

    @Test
    fun settingsExposeOnlyObservedProfileRoute() {
        val settings = groups.first { it.id == "settings" }
        assertEquals(setOf("profile"), settings.rows.map { it.id }.toSet())
        assertEquals(BrowserDestination.Profile, row("profile").browserDestination)
        assertTrue(row("profile").subtitle.contains("not copied into the app"))
        settings.rows.forEach { tool ->
            assertTrue(tool.requiresSiteSignIn)
            assertTrue(tool.subtitle.contains("Opens website"))
        }
    }

    @Test
    fun supportCoversNamedEditorsAndSinglePublicHelpFaqDestination() {
        val expected = mapOf(
            "editors_program" to BrowserDestination.EditorsProgram,
            "help_faq" to BrowserDestination.Faq,
        )
        val support = groups.first { it.id == "support" }
        assertEquals(expected.keys, support.rows.map { it.id }.toSet())
        expected.forEach { (id, destination) ->
            assertEquals(destination, row(id).browserDestination)
            assertTrue(row(id).subtitle.contains("Opens website"))
            assertTrue(row(id).subtitle.contains("pinned browser"))
        }
        assertTrue(row("editors_program").subtitle.contains("pinned browser"))
        val faqRows = rows.filter { it.browserDestination == BrowserDestination.Faq }
        assertEquals(1, faqRows.size)
        assertEquals("Help & FAQ", faqRows.single().title)
    }

    @Test
    fun activityHandoffCoversNamedAllActivityAuthorsLatestWorksAndFollowingOnly() {
        val expected = mapOf(
            "activity_all" to BrowserDestination.ActivityAll,
            "authors_activity_latest_works" to BrowserDestination.AuthorsActivity,
            "following" to BrowserDestination.Following,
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
        assertTrue(row("activity_all").subtitle.contains("Published Current/Archive"))
        assertTrue(row("following").subtitle.contains("no follow or unfollow action"))
        assertTrue(row("authors_activity_latest_works").subtitle.contains("not enabled without verified scope"))
    }

    @Test
    fun helpAndFaqArePublicWhileAccountToolsRequireSiteSignIn() {
        val publicIds = setOf("help_faq")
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
    fun allRowsUseNamedApprovedEnumeratedDestinationsWithoutQueryOrCredentials() {
        rows.forEach { tool ->
            assertTrue(tool.browserDestination in BrowserDestination.entries)
            assertTrue(tool.browserDestination != BrowserDestination.Account)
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
            assertFalse(tool.actionLabel.contains("control panel", ignoreCase = true))
            assertFalse(tool.subtitle.contains("control panel", ignoreCase = true))
        }
    }

    @Test
    fun rowIdsAreUniqueAcrossGroups() {
        val ids = rows.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.size >= 8)
        val destinations = rows.map { it.browserDestination }
        assertEquals(destinations.size, destinations.distinct().size)
    }

    @Test
    fun lean01DirectoryParityCoversEverySupportedWebsiteDestinationOnce() {
        val collectionDestinations = setOf(BrowserDestination.Lists, BrowserDestination.FavoriteStories)
        val expectedWebsiteTools = BrowserDestination.entries
            .filter { it != BrowserDestination.Account && it !in collectionDestinations }
            .toSet()
        assertEquals(expectedWebsiteTools, rows.map { it.browserDestination }.toSet())
        collectionDestinations.forEach { destination ->
            assertTrue(isApprovedBrowserDestination(destination.url))
            assertTrue(browserDestinationRequiresSiteSignIn(destination))
        }
        assertTrue(browserDestinationRequiresSiteSignIn(BrowserDestination.ActivityAll))
        assertTrue(browserDestinationRequiresSiteSignIn(BrowserDestination.Profile))
        assertFalse(browserDestinationRequiresSiteSignIn(BrowserDestination.Faq))
    }

    @Test
    fun mx03ToolLabelsShowActualDestinationAndSeparateWebsiteSignInRequirement() {
        rows.forEach { tool ->
            val label = memberToolHandoffLabel(tool)
            assertEquals(tool.browserDestination.title, label.destinationTitle)
            assertTrue(label.destinationSummary.contains(tool.browserDestination.title))
            assertTrue(label.destinationSummary.contains("literotica.com"))
            assertEquals(tool.requiresSiteSignIn, label.signInRequirement == WEBSITE_SIGN_IN_REQUIRED_LABEL)
            assertTrue(label.visibleSourceLabel.contains(tool.browserDestination.title))
            assertTrue(label.visibleSourceLabel.contains(label.signInRequirement))
            assertTrue(label.spokenLabel.contains(tool.title))
            assertTrue(label.spokenLabel.contains(tool.actionLabel))
            assertTrue(label.spokenLabel.contains(tool.browserDestination.action))
            assertTrue(label.spokenLabel.contains(tool.browserDestination.title))
            assertTrue(label.spokenLabel.contains(label.signInRequirement))
            assertTrue(label.spokenLabel.contains(tool.subtitle))
        }
        assertTrue(row("following").title.contains("Following"))
        assertTrue(row("authors_activity_latest_works").title.contains("Authors Activity"))
        assertTrue(WEBSITE_TOOLS_ENTRY_SUBTITLE.contains("Following"))
        assertTrue(WEBSITE_TOOLS_ENTRY_SUBTITLE.contains("Website sign-in is separate"))
        assertEquals("Website tools", WEBSITE_TOOLS_SECTION_TITLE)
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
    fun validatorRejectsBlankFieldsDuplicatesUnsafeTextAndGenericAccountFallback() {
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
        assertTrue(
            validateMemberTools(
                listOf(
                    MemberToolGroup(
                        "g",
                        "Group",
                        listOf(sample.copy(browserDestination = BrowserDestination.Account)),
                    ),
                ),
            ).any { it.contains("generic account fallback") },
        )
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
        val duplicateDestination = sample.copy(id = "other")
        assertTrue(
            validateMemberTools(listOf(MemberToolGroup("g", "Group", listOf(sample, duplicateDestination))))
                .any { it.contains("duplicates browser destination") },
        )
        assertTrue(
            validateMemberTools(
                listOf(MemberToolGroup("g", "Group", listOf(sample.copy(requiresSiteSignIn = false)))),
            ).any { it.contains("site sign-in label must match") },
        )
        assertTrue(
            validateMemberTools(
                listOf(MemberToolGroup("g", "Group", listOf(sample.copy(actionLabel = "Wrong action")))),
            ).any { it.contains("actionLabel must match") },
        )
    }

    @Test
    fun unknownRoutesAndGenericAccountRootDoNotResolveToAFallback() {
        listOf(
            null,
            "",
            "https://evil.example/my/",
            "https://www.literotica.com/my/?token=secret",
            BrowserDestination.Account.url,
        ).forEach { url ->
            assertNull(resolveBrowserDestination(url))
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
            assertNull(resolveBrowserDestination(url))
            assertNull(browserDestinationFor(url))
        }
    }
}
