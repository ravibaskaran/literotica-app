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

        val screen = Files.readString(sources.resolve("java/com/litapp/ui/AccountDirectoryScreen.kt"))
        assertEquals(1, Regex("R\\.string\\.account_site_handling").findAll(screen).count())
        assertTrue(screen.contains("DestinationRegistry.destinations"))
        assertFalse(Regex("WebView|CookieManager|CustomTabsCallback|ACTION_VIEW|startActivity|memberId|signedIn|lastVerified")
            .containsMatchIn(screen))
        assertFalse(resources.contains("android.permission.INTERNET"))
        val manifest = Files.readString(sources.resolve("AndroidManifest.xml"))
        assertFalse(manifest.contains("android.permission.INTERNET"))
    }

    @Test fun panelIsAlwaysInTheDirectoryAndUnverifiedLinksAreBreadcrumbs() {
        val entries = DestinationRegistry.destinations.associateBy { it.key }
        assertEquals("https://www.literotica.com/my/", entries.getValue(DestinationKey.CONTROL_PANEL).target.toString())
        assertTrue(entries.values.filter { it.target == null }.all { !it.breadcrumb.isNullOrBlank() })
        assertEquals("Account → My Favorites and Lists", entries.getValue(DestinationKey.LISTS).previewDetail)
    }
}
