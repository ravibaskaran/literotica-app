package com.litapp.account

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.util.Properties
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BrowserHandoffCoreTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun storage(): FileStorage = FileStorage(temporary.root.toPath().resolve("handoff.properties"))

    private fun snapshot() = AccountRouteSnapshot(
        route = "Account",
        query = "tab=lists&filter=fiction",
        scrollPosition = 7,
        anchor = "list:3;work:fixture;block:12;offset:24",
    )

    @Test fun launch_persists_exact_return_snapshot_before_a_browser_plan_is_returned() {
        val storage = storage()
        val stateMachine = BrowserHandoffCore(storage)
        val snapshot = snapshot()
        val before = snapshot.encode()

        val plan = stateMachine.planLaunch(
            "https://handoff.fixture.invalid/story/one",
            snapshot,
            BrowserAvailability(
                defaultSupportsCustomTabs = true,
                alternateCustomTabsAvailable = true,
                defaultCanHandleUrl = true,
            ),
        )

        assertEquals(
            BrowserLaunchPlan.Open(
                "https://handoff.fixture.invalid/story/one",
                BrowserLaunchMode.CUSTOM_TAB,
                offerAlternateBrowser = true,
            ),
            plan,
        )
        assertArrayEquals(before, storage.read().returnSnapshot)
        assertEquals(
            BrowserReturn.Restore(snapshot),
            BrowserHandoffCore(storage()).restoreAfterReturn(),
        )
        assertArrayEquals(before, storage.read().returnSnapshot)
    }

    @Test fun chooser_default_browser_and_no_handler_fallbacks_keep_the_anchor() {
        val snapshot = snapshot()
        val target = "https://handoff.fixture.invalid/story/two"

        assertEquals(
            BrowserLaunchPlan.Open(target, BrowserLaunchMode.BROWSER_CHOOSER, false),
            BrowserHandoffCore(storage()).planLaunch(
                target, snapshot,
                BrowserAvailability(false, true, true),
            ),
        )
        assertEquals(
            BrowserLaunchPlan.Open(target, BrowserLaunchMode.DEFAULT_BROWSER, false),
            BrowserHandoffCore(storage()).planLaunch(
                target, snapshot,
                BrowserAvailability(false, false, true),
            ),
        )

        val noHandlerStorage = storage()
        val noHandler = BrowserHandoffCore(noHandlerStorage).planLaunch(
            target, snapshot,
            BrowserAvailability(false, false, false),
        )
        assertEquals(BrowserLaunchPlan.NoHandler(snapshot), noHandler)
        assertArrayEquals(snapshot.encode(), noHandlerStorage.read().returnSnapshot)
    }

    @Test fun return_restores_the_same_snapshot_and_cancel_clears_only_on_explicit_action() {
        val storage = storage()
        val core = BrowserHandoffCore(storage)
        val snapshot = snapshot()
        core.planLaunch(
            "https://handoff.fixture.invalid/story/three",
            snapshot,
            BrowserAvailability(true, false, true),
        )
        val persistedBefore = storage.read().returnSnapshot!!.copyOf()

        assertEquals(BrowserReturn.Restore(snapshot), BrowserHandoffCore(storage()).restoreAfterReturn())
        assertArrayEquals(persistedBefore, storage.read().returnSnapshot)
        assertEquals(BrowserReturn.Restore(snapshot), core.cancel())
        assertNull(storage.read().returnSnapshot)
        assertEquals(BrowserReturn.NoSnapshot, core.restoreAfterReturn())
    }

    @Test fun synthetic_challenge_pauses_only_its_target_and_one_retry_survives_recreation() {
        val fileStorage = storage()
        val targetA = "https://story-a.fixture.invalid/one"
        val targetB = "https://story-b.fixture.invalid/two"
        BrowserHandoffCore(fileStorage).recordSyntheticOutcome(
            targetA,
            SyntheticAccessOutcome.CONFIRMED_CHALLENGE,
        )

        assertTrue(BrowserHandoffCore(fileStorage).speculativeRequestsPaused(targetA))
        assertFalse(BrowserHandoffCore(fileStorage).speculativeRequestsPaused(targetB))
        assertEquals(
            RetryDecision.NOT_EXPLICIT,
            BrowserHandoffCore(fileStorage).retry(targetA, RetryTrigger.AUTOMATIC),
        )

        val afterRestart = BrowserHandoffCore(storage())
        assertEquals(RetryDecision.ALLOW_ONE_REQUEST,
            afterRestart.retry(targetA, RetryTrigger.EXPLICIT_USER_ACTION))
        assertEquals(RetryDecision.ALREADY_USED,
            BrowserHandoffCore(storage()).retry(targetA, RetryTrigger.EXPLICIT_USER_ACTION))
        assertEquals(RetryDecision.NOT_CHALLENGED,
            BrowserHandoffCore(storage()).retry(targetB, RetryTrigger.EXPLICIT_USER_ACTION))

        BrowserHandoffCore(fileStorage).recordSyntheticOutcome(
            targetB,
            SyntheticAccessOutcome.CONFIRMED_CHALLENGE,
        )
        assertEquals(RetryDecision.ALLOW_ONE_REQUEST,
            BrowserHandoffCore(storage()).retry(targetB, RetryTrigger.EXPLICIT_USER_ACTION))
        assertEquals(RetryDecision.ALREADY_USED,
            BrowserHandoffCore(storage()).retry(targetA, RetryTrigger.EXPLICIT_USER_ACTION))
    }

    @Test fun offline_copy_stays_available_and_without_one_only_back_to_library_is_offered() {
        val core = BrowserHandoffCore(storage())
        assertEquals(
            listOf(RecoveryAction.OPEN_WEBSITE, RecoveryAction.READ_SAVED_COPY, RecoveryAction.BACK_TO_LIBRARY),
            core.verificationActions(hasSavedCopy = true),
        )
        assertEquals(
            listOf(RecoveryAction.OPEN_WEBSITE, RecoveryAction.BACK_TO_LIBRARY),
            core.verificationActions(hasSavedCopy = false),
        )
        assertEquals(
            listOf(RecoveryAction.OPEN_WEBSITE, RecoveryAction.READ_SAVED_COPY, RecoveryAction.BACK_TO_LIBRARY),
            core.restrictedActions(hasSavedCopy = true),
        )
        assertEquals(
            listOf(RecoveryAction.BACK_TO_LIBRARY),
            core.restrictedActions(hasSavedCopy = false),
        )
    }

    @Test fun fixtureHandoffCannotPlanALiveDestination() {
        val storage = storage()
        val core = BrowserHandoffCore(storage)
        assertThrows(IllegalArgumentException::class.java) {
            core.planLaunch("https://www.literotica.com/my/", snapshot(), BrowserAvailability(true, false, true))
        }
        assertNull(storage.read().returnSnapshot)
    }

    @Test fun outcomesDoNotTouchSeparateLocalDataFixtures() {
        val files = listOf("downloads", "lists", "bookmarks", "notes", "history", "preferences").associateWith { name ->
            temporary.newFile("$name.fixture").apply { writeText("synthetic-$name") }
        }
        val before = files.mapValues { (_, file) -> file.readBytes() }
        val core = BrowserHandoffCore(storage())
        val target = "https://isolation.fixture.invalid/story"
        core.planLaunch(target, snapshot(), BrowserAvailability(true, false, true))
        core.restoreAfterReturn()
        core.cancel()
        core.planLaunch(target, snapshot(), BrowserAvailability(false, false, false))
        core.recordSyntheticOutcome(target, SyntheticAccessOutcome.CONFIRMED_CHALLENGE)
        core.retry(target, RetryTrigger.EXPLICIT_USER_ACTION)
        core.restrictedActions(hasSavedCopy = true)
        files.forEach { (name, file) -> assertArrayEquals(name, before.getValue(name), file.readBytes()) }
    }

    /** Test-only disk adapter verifies that the core contract survives process recreation. */
    private class FileStorage(private val file: Path) : HandoffStorage {
        override fun read(): HandoffPersistedState {
            if (!Files.exists(file)) return HandoffPersistedState()
            val properties = Properties().also { value ->
                Files.newInputStream(file).use(value::load)
            }
            return HandoffPersistedState(
                returnSnapshot = properties.getProperty("snapshot")?.let(::decode),
                challengedTargets = properties.getProperty("challenged").decodeTargets(),
                retriedTargets = properties.getProperty("retried").decodeTargets(),
            )
        }

        override fun write(state: HandoffPersistedState) {
            Files.createDirectories(file.parent)
            val properties = Properties().apply {
                state.returnSnapshot?.let { setProperty("snapshot", encode(it)) }
                setProperty("challenged", state.challengedTargets.encodeTargets())
                setProperty("retried", state.retriedTargets.encodeTargets())
            }
            val temp = Files.createTempFile(file.parent, "handoff-", ".tmp")
            try {
                Files.newOutputStream(temp).use { properties.store(it, "synthetic handoff state") }
                try {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
                }
            } finally {
                Files.deleteIfExists(temp)
            }
        }

        private fun encode(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)
        private fun decode(value: String) = Base64.getDecoder().decode(value)
        private fun Set<String>.encodeTargets(): String = sorted().joinToString(",") {
            Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray(Charsets.UTF_8))
        }
        private fun String?.decodeTargets(): Set<String> = this.orEmpty().takeIf(String::isNotEmpty)
            ?.split(',')
            ?.map { String(Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }
            ?.toSet()
            .orEmpty()
    }
}
