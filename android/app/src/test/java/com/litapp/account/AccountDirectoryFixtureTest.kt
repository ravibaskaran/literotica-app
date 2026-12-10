package com.litapp.account

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDirectoryFixtureTest {
    private val root: Path = generateSequence(Paths.get(System.getProperty("user.dir")).toAbsolutePath()) { it.parent }
        .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
    private val sources = root.resolve("android/app/src/main")

    @Test fun directoryUsesOneBrowserExplanationAndNoAccountState() {
        val resources = Files.readString(sources.resolve("res/values/strings.xml"))
        val copy = Regex("""<string name="account_site_handling">([^<]+)</string>""")
            .findAll(resources).map { it.groupValues[1] }.toList()
        assertEquals(listOf("Managed on literotica.com in your default browser"), copy)
        assertTrue(resources.contains("""<string name="account_favorites_public">My Favorites is public. Other members can see the works you add.</string>"""))

        val screen = Files.readString(sources.resolve("java/com/litapp/ui/AccountDirectoryScreen.kt"))
        assertEquals(1, Regex("R\\.string\\.account_site_handling").findAll(screen).count())
        assertTrue(screen.contains("AccountDirectoryContent.pages.getValue(route)"))
        assertTrue(screen.contains("R.string.account_favorites_public"))
        assertTrue(screen.contains("DestinationRegistry.destinations"))
        // Local reading-list item IDs are not website account identifiers.
        val sessionAccess = Regex("""\b(CookieManager|CustomTabsCallback|addJavascriptInterface|evaluateJavascript|memberId|signedIn|lastVerified)\b""")
        val embeddedBrowser = Regex("""\bandroid\.webkit\b|\bWebView\s*\(""")
        val browserLaunch = Regex("""\b(ACTION_VIEW|startActivity)\b""")
        val entryScreen = sources.resolve("java/com/litapp/ui/BrowserEntryScreen.kt")
        Files.walk(sources.resolve("java")).use { files ->
            files.filter { Files.isRegularFile(it) && it.toString().endsWith(".kt") }.forEach { path ->
                val code = Files.readString(path)
                assertFalse("Unexpected session API in ${sources.relativize(path)}", sessionAccess.containsMatchIn(code))
                assertFalse("Embedded browser in ${sources.relativize(path)}", embeddedBrowser.containsMatchIn(code))
                if (path != entryScreen) {
                    assertFalse("Unexpected browser launch in ${sources.relativize(path)}", browserLaunch.containsMatchIn(code))
                }
            }
        }
        assertFalse(resources.contains("android.permission.INTERNET"))
        val manifest = Files.readString(sources.resolve("AndroidManifest.xml"))
        assertTrue(manifest.contains("""android:name="android.permission.INTERNET""""))
        assertTrue(manifest.contains("""android:name="android.permission.ACCESS_NETWORK_STATE""""))
        assertTrue(manifest.contains("""android:usesCleartextTraffic="false""""))
    }

    @Test fun browserEntryHasAnExplicitButtonAndNoLifecycleLaunch() {
        val entry = Files.readString(sources.resolve("java/com/litapp/ui/BrowserEntryScreen.kt"))
        assertTrue(entry.contains("onClick = {"))
        assertTrue(entry.contains("Intent.ACTION_VIEW"))
        assertTrue(entry.contains("Intent.CATEGORY_BROWSABLE"))
        val browserScreen = entry.substringAfter("fun BrowserEntryScreen")
        assertFalse(Regex("""\b(LaunchedEffect|DisposableEffect|SideEffect)\b""").containsMatchIn(browserScreen))
        assertFalse(browserScreen.contains("Open offline Library"))
        val root = Files.readString(sources.resolve("java/com/litapp/ui/Screens.kt"))
        assertTrue(root.contains("BrowserEntryScreen(BrowserDestination.Account, palette)"))
        assertTrue(root.contains("Route.Browse -> FixtureCatalogueScreen"))
        assertTrue(root.contains("Route.Search -> SearchScreen"))
        assertTrue(root.contains("Route.Library -> LibraryScreen"))
        assertFalse(root.contains("BrowserDestination.Browse"))
        assertFalse(root.contains("BrowserDestination.Search"))
    }

    @Test fun panelIsAlwaysInTheDirectoryAndUnverifiedLinksAreBreadcrumbs() {
        val entries = DestinationRegistry.destinations.associateBy { it.key }
        assertEquals("https://www.literotica.com/my/", entries.getValue(DestinationKey.CONTROL_PANEL).target.toString())
        assertTrue(entries.values.filter { it.target == null }.all { !it.breadcrumb.isNullOrBlank() })
        assertEquals("Account → My Favorites and Lists → Custom lists", entries.getValue(DestinationKey.LISTS).previewDetail)
    }

    @Test fun every_page_uses_registered_rows_and_keeps_device_lists_separate() {
        assertTrue(AccountDirectoryContent.validationErrors().toString(), AccountDirectoryContent.validationErrors().isEmpty())
        val lists = AccountDirectoryContent.pages.getValue(AccountDirectoryRoute.MEMBER_LISTS)
        assertTrue(lists.note!!.contains("stay separate"))
        assertTrue(lists.sections.flatMap { it.rows }.single { it.key == DestinationKey.MY_FAVORITES }.publicWarning)
    }
}
