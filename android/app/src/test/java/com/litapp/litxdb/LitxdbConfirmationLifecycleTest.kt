package com.litapp.litxdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SYNTHETIC_READER_A = "synthetic-reader-a"
private const val SYNTHETIC_READER_B = "synthetic-reader-b"

private class LifecycleDurable {
    var savedScope: String? = null
    val values: MutableMap<String, String> = mutableMapOf()
    private var nextScopeId = 0

    fun newScope(): String = "opaque-${++nextScopeId}"
}

private class LifecycleTermsStore(
    private val durable: LifecycleDurable,
) : LitXdbTermsStore {
    var failWrite = false
    var failClear = false

    override fun read(scopeKey: String): String? = durable.values[scopeKey]

    override fun write(scopeKey: String, value: String): Boolean {
        if (failWrite) return false
        durable.values[scopeKey] = value
        return true
    }

    override fun clear(scopeKey: String): Boolean {
        if (failClear) return false
        durable.values.remove(scopeKey)
        return true
    }
}

private class LifecycleScopeStore(
    private val durable: LifecycleDurable,
) : LitxdbScopeStore {
    var failWrite = false

    override fun readScope(): String? = durable.savedScope

    override fun writeScope(scopeKey: String): Boolean {
        if (failWrite) return false
        durable.savedScope = scopeKey
        return true
    }
}

private class RecordingLocalOnlyMechanism : LitXdbAgeHandoffMechanism {
    override val mode: LitXdbAgeHandoffMode = LitXdbAgeHandoffMode.LocalOnly
    var calls = 0

    override fun conveyOnlyAffirmative(): LitXdbAgeHandoffResult {
        calls += 1
        return LitXdbAgeHandoffResult.LocalOnly
    }
}

private enum class LifecycleTransition(val rotatesScope: Boolean) {
    SavedLoginRestored(false),
    SessionExpired(false),
    FreshSignInVerified(true),
    ActiveSignOut(true),
    LocalRemoval(true),
}

/**
 * Pure mirror of AppState's LitXDB lifecycle over the production terms policy,
 * repository, handoff controller and scope-key persistence. Synthetic identities
 * are labels only and are never stored.
 */
private class LifecycleHarness(
    val durable: LifecycleDurable = LifecycleDurable(),
) {
    val termsStore = LifecycleTermsStore(durable)
    val scopeStore = LifecycleScopeStore(durable)
    private val scopeKeys = LitxdbScopeKeys(scopeStore) { durable.newScope() }
    private val mechanism = RecordingLocalOnlyMechanism()
    val handoff = LitxdbAgeHandoffController(
        initialMechanism = mechanism,
        networkPolicyApproved = true,
        providerEnabled = true,
    )
    var scopeKey: String? = null
        private set
    var identity: String = "guest"
    var lastRestoreOutcome: LitxdbActivationOutcome? = null
        private set
    private var repository: LitXdbTermsRepository? = null

    val status: LitXdbTermsStatus
        get() {
            val repo = repository ?: return LitXdbTermsStatus.MISSING
            val key = scopeKey ?: return LitXdbTermsStatus.MISSING
            val base = LitXdbTermsPolicy.status(runCatching { termsStore.read(key) }.getOrNull())
            return if (!repo.isAllowed && base == LitXdbTermsStatus.CONFIRMED) {
                LitXdbTermsStatus.MISSING
            } else {
                base
            }
        }

    val isAllowed: Boolean
        get() = repository?.isAllowed == true

    val handoffCalls: Int
        get() = mechanism.calls

    fun open() {
        val key = scopeKeys.currentScope()
        scopeKey = key
        if (key == null) {
            repository = null
            lastRestoreOutcome = handoff.restore(LitXdbTermsStatus.MISSING)
            return
        }
        repository = LitXdbTermsRepository(termsStore, key)
        lastRestoreOutcome = handoff.restore(status)
    }

    fun confirm(): Boolean = repository?.confirm() == true

    fun explicitSelect(): LitxdbActivationOutcome =
        handoff.activateFromExplicitSelection(status)

    fun withdraw(): LitXdbWithdrawalOutcome {
        val outcome = repository?.withdrawOutcome() ?: LitXdbWithdrawalOutcome.UNSAVED
        handoff.withdraw()
        return outcome
    }

    fun transition(transition: LifecycleTransition, newIdentity: String = identity) {
        identity = when (transition) {
            LifecycleTransition.ActiveSignOut,
            LifecycleTransition.LocalRemoval,
            -> "guest"
            else -> newIdentity
        }
        if (!transition.rotatesScope) return
        handoff.onUserChanged()
        val previous = scopeKey
        val next = scopeKeys.rotateScope()
        if (next == null) {
            if (previous != null) {
                val old = LitXdbTermsRepository(termsStore, previous)
                old.withdrawOutcome()
                repository = old
                scopeKey = previous
            }
            return
        }
        scopeKey = next
        if (previous != null && previous != next && !termsStore.clear(previous)) {
            LitXdbTermsRepository(termsStore, previous).withdrawOutcome()
        }
        repository = LitXdbTermsRepository(termsStore, next)
    }
}

private fun assertNoSensitivePersistence(
    durable: LifecycleDurable,
    vararg syntheticIdentities: String,
) {
    val forbidden = syntheticIdentities.map { it.lowercase() } +
        listOf("age=", "dob=", "birth", "password", "jwt", "token", "credential")
    durable.values.values.forEach { value ->
        val lower = value.lowercase()
        forbidden.forEach { term ->
            assertFalse("persisted value leaked $term: $value", lower.contains(term))
        }
    }
    durable.savedScope?.let { scope ->
        syntheticIdentities.forEach { identity ->
            assertFalse("scope leaked synthetic identity", scope.contains(identity))
        }
    }
}

class LitxdbConfirmationLifecycleTest {
    @Test
    fun case01_guestConfirmationSurvivesRestart() {
        val durable = LifecycleDurable()
        val first = LifecycleHarness(durable)
        first.open()
        assertEquals(LitXdbTermsStatus.MISSING, first.status)
        assertTrue(first.confirm())
        assertEquals(LitXdbTermsStatus.CONFIRMED, first.status)
        assertTrue(first.isAllowed)

        val restarted = LifecycleHarness(durable)
        restarted.open()
        assertEquals(first.scopeKey, restarted.scopeKey)
        assertEquals(LitXdbTermsStatus.CONFIRMED, restarted.status)
        assertTrue(restarted.isAllowed)
        assertFalse(restarted.lastRestoreOutcome!!.active)
        assertFalse(restarted.lastRestoreOutcome!!.pending)
        assertEquals(0, restarted.handoffCalls)

        val selected = restarted.explicitSelect()
        assertTrue(selected.active)
        assertEquals(LitXdbAgeHandoffResult.LocalOnly, selected.result)
        assertFalse(selected.conveyed)
        assertEquals(0, restarted.handoffCalls)
        assertNoSensitivePersistence(durable)
    }

    @Test
    fun case02_guestConfirmationIsNotInheritedAfterFreshSignIn() {
        val harness = LifecycleHarness()
        harness.open()
        assertTrue(harness.confirm())
        val guestScope = harness.scopeKey!!

        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)

        assertNotEquals(guestScope, harness.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, harness.status)
        assertFalse(harness.isAllowed)
        assertFalse(harness.durable.values.containsKey(guestScope))
        assertFalse(harness.handoff.isActive)
        assertEquals(0, harness.handoffCalls)
        assertNoSensitivePersistence(harness.durable, SYNTHETIC_READER_A)
    }

    @Test
    fun case03_savedLoginRestorationPreservesSameUsersConfirmation() {
        val durable = LifecycleDurable()
        val first = LifecycleHarness(durable)
        first.open()
        first.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertTrue(first.confirm())
        val scope = first.scopeKey

        val restored = LifecycleHarness(durable)
        restored.identity = SYNTHETIC_READER_A
        restored.open()
        assertEquals(scope, restored.scopeKey)
        assertEquals(LitXdbTermsStatus.CONFIRMED, restored.status)
        assertTrue(restored.isAllowed)
        assertFalse(restored.lastRestoreOutcome!!.active)
        restored.transition(LifecycleTransition.SavedLoginRestored, SYNTHETIC_READER_A)
        assertEquals(scope, restored.scopeKey)
        assertEquals(LitXdbTermsStatus.CONFIRMED, restored.status)
        assertEquals(0, restored.handoffCalls)
        assertNoSensitivePersistence(durable, SYNTHETIC_READER_A)
    }

    @Test
    fun case04_sameAccountFreshReauthenticationRotatesWithoutIdentityLink() {
        val harness = LifecycleHarness()
        harness.open()
        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertTrue(harness.confirm())
        val oldScope = harness.scopeKey!!
        assertEquals(LitXdbTermsStatus.CONFIRMED, harness.status)

        harness.transition(LifecycleTransition.SessionExpired, SYNTHETIC_READER_A)
        assertEquals(oldScope, harness.scopeKey)
        assertEquals(LitXdbTermsStatus.CONFIRMED, harness.status)

        // Opaque local scope cannot be linked to an account, so every fresh sign-in rotates.
        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertNotEquals(oldScope, harness.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, harness.status)
        assertFalse(harness.isAllowed)
        assertFalse(harness.durable.values.containsKey(oldScope))
        assertFalse(harness.handoff.isActive)
        assertEquals(0, harness.handoffCalls)
        assertNoSensitivePersistence(harness.durable, SYNTHETIC_READER_A)
    }

    @Test
    fun case05_expiredSessionThenSameAccountLoginRequiresReconfirmation() {
        val durable = LifecycleDurable()
        val restored = LifecycleHarness(durable)
        restored.open()
        restored.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertTrue(restored.confirm())
        val oldScope = restored.scopeKey

        val afterExpiry = LifecycleHarness(durable)
        afterExpiry.identity = SYNTHETIC_READER_A
        afterExpiry.open()
        afterExpiry.transition(LifecycleTransition.SavedLoginRestored, SYNTHETIC_READER_A)
        assertEquals(LitXdbTermsStatus.CONFIRMED, afterExpiry.status)
        afterExpiry.transition(LifecycleTransition.SessionExpired, SYNTHETIC_READER_A)
        assertEquals(oldScope, afterExpiry.scopeKey)
        assertEquals(LitXdbTermsStatus.CONFIRMED, afterExpiry.status)

        afterExpiry.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertNotEquals(oldScope, afterExpiry.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, afterExpiry.status)
        assertFalse(afterExpiry.isAllowed)
        assertFalse(afterExpiry.durable.values.containsKey(oldScope))
        assertFalse(afterExpiry.handoff.isActive)
        assertEquals(0, afterExpiry.handoffCalls)
        assertNoSensitivePersistence(durable, SYNTHETIC_READER_A)
    }

    @Test
    fun case06_explicitLogoutAndLocalRemovalRotateScope() {
        val active = LifecycleHarness()
        active.open()
        active.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertTrue(active.confirm())
        val activeScope = active.scopeKey!!

        active.transition(LifecycleTransition.ActiveSignOut)
        assertNotEquals(activeScope, active.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, active.status)
        assertFalse(active.isAllowed)
        assertFalse(active.durable.values.containsKey(activeScope))
        assertFalse(active.handoff.isActive)
        assertEquals(0, active.handoffCalls)
        assertNoSensitivePersistence(active.durable, SYNTHETIC_READER_A)

        val local = LifecycleHarness()
        local.open()
        local.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_B)
        assertTrue(local.confirm())
        val memberScope = local.scopeKey!!

        local.transition(LifecycleTransition.LocalRemoval)
        assertNotEquals(memberScope, local.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, local.status)
        assertFalse(local.isAllowed)
        assertFalse(local.durable.values.containsKey(memberScope))
        assertFalse(local.handoff.isActive)
        assertEquals(0, local.handoffCalls)
        assertNoSensitivePersistence(local.durable, SYNTHETIC_READER_B)
    }

    @Test
    fun case07_differentAccountLoginDoesNotInheritPreviousConfirmation() {
        val harness = LifecycleHarness()
        harness.open()
        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertTrue(harness.confirm())
        val firstScope = harness.scopeKey!!

        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_B)
        assertNotEquals(firstScope, harness.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, harness.status)
        assertFalse(harness.isAllowed)
        assertFalse(harness.durable.values.containsKey(firstScope))
        assertEquals(0, harness.handoffCalls)
        assertNoSensitivePersistence(harness.durable, SYNTHETIC_READER_A, SYNTHETIC_READER_B)
    }

    @Test
    fun case08_upgradeWithUnchangedNoticeVersionPreservesConfirmation() {
        val durable = LifecycleDurable()
        val scope = durable.newScope()
        durable.savedScope = scope
        durable.values[scope] = LitXdbTermsPolicy.encode(LitXdbTermsPolicy.accept())
        val upgraded = LifecycleHarness(durable)

        upgraded.open()

        assertEquals(scope, upgraded.scopeKey)
        assertEquals(LitXdbTermsStatus.CONFIRMED, upgraded.status)
        assertTrue(upgraded.isAllowed)
        assertFalse(upgraded.lastRestoreOutcome!!.active)
        assertEquals(0, upgraded.handoffCalls)
    }

    @Test
    fun case09_upgradeWithChangedNoticeVersionRequiresExplicitReconfirmation() {
        val durable = LifecycleDurable()
        val scope = durable.newScope()
        durable.savedScope = scope
        val previousNotice = LitXdbTermsRecord(
            confirmed = true,
            noticeVersion = LITXDB_NOTICE_VERSION - 1,
        )
        durable.values[scope] = LitXdbTermsPolicy.encode(previousNotice)
        val upgraded = LifecycleHarness(durable)

        upgraded.open()

        assertEquals(scope, upgraded.scopeKey)
        assertEquals(LitXdbTermsStatus.NEEDS_RECONFIRMATION, upgraded.status)
        assertFalse(upgraded.isAllowed)
        val availability = litxdbProviderAvailability(
            termsStatus = upgraded.status,
            mode = LocalOnlyLitxdbAgeHandoff.mode,
            networkPolicyApproved = true,
            providerEnabled = true,
        )
        assertTrue(availability is LitxdbProviderAvailability.Disabled)
        val disabled = availability as LitxdbProviderAvailability.Disabled
        assertEquals(LitxdbDisabledReason.TermsRequired, disabled.reason)
        assertTrue(disabled.message.contains("updated", ignoreCase = true))
        assertFalse(upgraded.explicitSelect().active)
        assertEquals(0, upgraded.handoffCalls)

        assertTrue(upgraded.confirm())
        assertEquals(LitXdbTermsStatus.CONFIRMED, upgraded.status)
        assertEquals(
            LITXDB_NOTICE_VERSION,
            LitXdbTermsPolicy.decode(durable.values[scope])?.noticeVersion,
        )
        assertTrue(upgraded.explicitSelect().active)
    }

    @Test
    fun case10_explicitWithdrawalClearsAndStaysDeniedAcrossRestart() {
        val durable = LifecycleDurable()
        val harness = LifecycleHarness(durable)
        harness.open()
        assertTrue(harness.confirm())
        val scope = harness.scopeKey!!

        assertEquals(LitXdbWithdrawalOutcome.CLEARED, harness.withdraw())
        assertEquals(LitXdbTermsStatus.MISSING, harness.status)
        assertFalse(harness.isAllowed)
        assertFalse(harness.handoff.isActive)
        assertNull(durable.values[scope])
        assertFalse(harness.explicitSelect().active)
        assertEquals(0, harness.handoffCalls)

        val restarted = LifecycleHarness(durable)
        restarted.open()
        assertEquals(LitXdbTermsStatus.MISSING, restarted.status)
        assertFalse(restarted.isAllowed)
        assertEquals(0, restarted.handoffCalls)
    }

    @Test
    fun case11_failedLocalPersistenceFailsClosed() {
        // Confirmation write failure: no eligible confirmation in process or after restart.
        val durable = LifecycleDurable()
        val writeFail = LifecycleHarness(durable)
        writeFail.open()
        writeFail.termsStore.failWrite = true
        assertFalse(writeFail.confirm())
        assertEquals(LitXdbTermsStatus.MISSING, writeFail.status)
        assertFalse(writeFail.isAllowed)
        assertFalse(writeFail.explicitSelect().active)
        assertEquals(0, writeFail.handoffCalls)
        val afterWriteFail = LifecycleHarness(durable)
        afterWriteFail.open()
        assertEquals(LitXdbTermsStatus.MISSING, afterWriteFail.status)
        assertFalse(afterWriteFail.isAllowed)

        // Initial scope write failure: no unpersisted scope is adopted.
        val scopeDurable = LifecycleDurable()
        val scopeFail = LifecycleHarness(scopeDurable)
        scopeFail.scopeStore.failWrite = true
        scopeFail.open()
        assertNull(scopeFail.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, scopeFail.status)
        assertFalse(scopeFail.isAllowed)
        assertFalse(scopeFail.confirm())
        assertFalse(scopeFail.explicitSelect().active)
        assertNull(scopeDurable.savedScope)
        assertTrue(scopeDurable.values.isEmpty())

        // Rotation write failure: deny the previous scope instead of inheriting it.
        val rotateDurable = LifecycleDurable()
        val rotateFail = LifecycleHarness(rotateDurable)
        rotateFail.open()
        assertTrue(rotateFail.confirm())
        val oldScope = rotateFail.scopeKey!!
        rotateFail.scopeStore.failWrite = true
        rotateFail.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertEquals(LitXdbTermsStatus.MISSING, rotateFail.status)
        assertFalse(rotateFail.isAllowed)
        assertFalse(rotateFail.handoff.isActive)
        assertEquals(0, rotateFail.handoffCalls)
        assertFalse(rotateDurable.values.containsKey(oldScope))
        val afterRotateFail = LifecycleHarness(rotateDurable)
        afterRotateFail.open()
        assertEquals(LitXdbTermsStatus.MISSING, afterRotateFail.status)
        assertFalse(afterRotateFail.isAllowed)
        assertNoSensitivePersistence(rotateDurable, SYNTHETIC_READER_A)

        // Withdrawal persistence failure: deny in process and offer no active handoff.
        val withdrawDurable = LifecycleDurable()
        val withdrawFail = LifecycleHarness(withdrawDurable)
        withdrawFail.open()
        assertTrue(withdrawFail.confirm())
        withdrawFail.termsStore.failClear = true
        withdrawFail.termsStore.failWrite = true
        assertEquals(LitXdbWithdrawalOutcome.UNSAVED, withdrawFail.withdraw())
        assertEquals(LitXdbTermsStatus.MISSING, withdrawFail.status)
        assertFalse(withdrawFail.isAllowed)
        assertFalse(withdrawFail.explicitSelect().active)
        assertFalse(withdrawFail.handoff.isActive)
        assertEquals(0, withdrawFail.handoffCalls)
    }

    @Test
    fun case12_rotationWithClearFailureTombstonesOldScopeWithoutLeakingToNewScope() {
        val durable = LifecycleDurable()
        val harness = LifecycleHarness(durable)
        harness.open()
        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_A)
        assertTrue(harness.confirm())
        val previous = harness.scopeKey!!

        harness.termsStore.failClear = true
        harness.transition(LifecycleTransition.FreshSignInVerified, SYNTHETIC_READER_B)
        val next = harness.scopeKey!!
        assertNotEquals(previous, next)
        assertEquals(LitXdbTermsStatus.MISSING, harness.status)
        assertFalse(harness.isAllowed)
        assertEquals(LitXdbTermsStatus.DECLINED, LitXdbTermsPolicy.status(durable.values[previous]))
        assertFalse(LitXdbTermsRepository(harness.termsStore, previous).isAllowed)
        assertNull(durable.values[next])
        assertFalse(harness.handoff.isActive)
        assertEquals(0, harness.handoffCalls)

        val restarted = LifecycleHarness(durable)
        restarted.open()
        assertEquals(next, restarted.scopeKey)
        assertEquals(LitXdbTermsStatus.MISSING, restarted.status)
        assertFalse(restarted.isAllowed)
        assertFalse(restarted.explicitSelect().active)
        assertEquals(0, restarted.handoffCalls)
        assertNoSensitivePersistence(durable, SYNTHETIC_READER_A, SYNTHETIC_READER_B)
    }
}
