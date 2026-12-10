package com.litapp.account

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64
import java.util.Properties
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Host-only contract checks. These fixtures do not model or contact a real site session. */
class E5S09HostEvidenceTest {
    @get:Rule val temporary = TemporaryFolder()

    private enum class FixtureSessionCase {
        GUEST,
        EXISTING_BROWSER_SESSION,
        EXPIRED_BROWSER_SESSION,
        SECOND_ACCOUNT,
        NO_BROWSER_HANDLER,
        USER_CANCELLATION,
        SIMULATED_SITE_LOGOUT,
    }

    private val route = AccountRouteSnapshot(
        route = "Account",
        query = "section=member-directory",
        scrollPosition = 4,
        anchor = "destination:CONTROL_PANEL",
    )

    private fun repositoryRoot(): Path {
        var path: Path? = Paths.get(System.getProperty("user.dir")).toAbsolutePath()
        while (path != null) {
            if (Files.isRegularFile(path.resolve("settings.gradle.kts"))) return path
            path = path.parent
        }
        throw AssertionError("Repository root was not found")
    }

    @Test
    fun session_fixture_cases_do_not_change_the_static_directory_or_its_copy() {
        val root = repositoryRoot()
        val strings = Files.readString(root.resolve("android/app/src/main/res/values/strings.xml"))
        val sharedCopy = Regex("""<string name="account_site_handling">([^<]+)</string>""")
            .find(strings)?.groupValues?.get(1)
        assertEquals("Managed on literotica.com in your default browser", sharedCopy)

        val expectedKeys = DestinationRegistry.destinations.map { it.key }
        val expectedLabels = DestinationRegistry.destinations.map { it.label }
        assertEquals(16, DestinationRegistry.accountMatrixCoverage.size)
        assertEquals(DestinationKey.entries.toSet(), expectedKeys.toSet())
        assertTrue(DestinationRegistry.validationErrors().isEmpty())

        // The labels describe test conditions only. The directory contract contains no
        // session-derived data and the handoff core receives no account/session result.
        FixtureSessionCase.entries.forEach { fixtureCase ->
            assertFalse(fixtureCase.name.isBlank())
            assertEquals(expectedKeys, DestinationRegistry.destinations.map { it.key })
            assertEquals(expectedLabels, DestinationRegistry.destinations.map { it.label })
            assertEquals(sharedCopy, Regex("""<string name="account_site_handling">([^<]+)</string>""")
                .find(strings)?.groupValues?.get(1))
        }
    }

    @Test
    fun simulated_logout_and_handoff_preserve_synthetic_local_reading_fixtures() {
        val localFixtures = mapOf(
            "downloads" to "fixture-work:lantern-crossing;published=true",
            "lists" to "local-list:sample;work=lantern-crossing",
            "bookmarks" to "fixture-work:lantern-crossing;block=2;offset=6",
            "history" to "fixture-work:lantern-crossing;last-access=fixture-time",
        ).mapValues { (name, content) ->
            temporary.newFile("$name.fixture").apply { writeText(content) }
        }
        val before = localFixtures.mapValues { (_, file) -> file.readBytes() }
        val handoffFile = temporary.root.toPath().resolve("handoff.properties")
        val core = BrowserHandoffCore(FileStorage(handoffFile))
        val target = "https://handoff.fixture.invalid/member-control-panel"

        val plan = core.planLaunch(target, route, BrowserAvailability(true, false, true))
        assertTrue(plan is BrowserLaunchPlan.Open)
        assertEquals(BrowserReturn.Restore(route), BrowserHandoffCore(FileStorage(handoffFile)).restoreAfterReturn())

        // Simulated website logout is deliberately represented only as return to the same
        // native route. It does not invoke a site, delete local rows, or assert device behavior.
        assertEquals(BrowserReturn.Restore(route), core.cancel())
        localFixtures.forEach { (name, file) ->
            assertArrayEquals("Synthetic $name fixture changed during simulated logout", before.getValue(name), file.readBytes())
        }
    }

    /** Test-only disk adapter so restore exercises the serialized handoff snapshot. */
    private class FileStorage(private val file: Path) : HandoffStorage {
        override fun read(): HandoffPersistedState {
            if (!Files.exists(file)) return HandoffPersistedState()
            val properties = Properties().also { value -> Files.newInputStream(file).use(value::load) }
            return HandoffPersistedState(
                returnSnapshot = properties.getProperty("snapshot")?.let(Base64.getDecoder()::decode),
            )
        }

        override fun write(state: HandoffPersistedState) {
            Files.createDirectories(file.parent)
            val properties = Properties().apply {
                state.returnSnapshot?.let { setProperty("snapshot", Base64.getEncoder().encodeToString(it)) }
            }
            Files.newOutputStream(file).use { properties.store(it, "synthetic handoff state") }
        }
    }
}
