package com.litapp.account

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.URI

/** Reader state needed to restore the exact place after an external browser handoff. */
internal data class AccountRouteSnapshot(
    val route: String,
    val query: String?,
    val scrollPosition: Int,
    val anchor: String?,
) {
    init {
        require(route.isNotBlank())
        require(scrollPosition >= 0)
    }

    internal fun encode(): ByteArray = ByteArrayOutputStream().use { bytes ->
        DataOutputStream(bytes).use { output ->
            output.writeInt(FORMAT_VERSION)
            output.writeUTF(route)
            output.writeNullable(query)
            output.writeInt(scrollPosition)
            output.writeNullable(anchor)
        }
        bytes.toByteArray()
    }

    companion object {
        private const val FORMAT_VERSION = 1

        internal fun decode(bytes: ByteArray): AccountRouteSnapshot =
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                require(input.readInt() == FORMAT_VERSION)
                val snapshot = AccountRouteSnapshot(
                    route = input.readUTF(),
                    query = input.readNullable(),
                    scrollPosition = input.readInt(),
                    anchor = input.readNullable(),
                )
                require(input.available() == 0)
                snapshot
            }
    }
}

private fun DataOutputStream.writeNullable(value: String?) {
    writeBoolean(value != null)
    if (value != null) writeUTF(value)
}

private fun DataInputStream.readNullable(): String? = if (readBoolean()) readUTF() else null

/** Capability facts are supplied by the caller. This core never discovers or launches a browser. */
internal data class BrowserAvailability(
    val defaultSupportsCustomTabs: Boolean,
    val alternateCustomTabsAvailable: Boolean,
    val defaultCanHandleUrl: Boolean,
)

internal enum class BrowserLaunchMode { CUSTOM_TAB, BROWSER_CHOOSER, DEFAULT_BROWSER }

internal sealed interface BrowserLaunchPlan {
    data class Open(
        val target: String,
        val mode: BrowserLaunchMode,
        val offerAlternateBrowser: Boolean,
    ) : BrowserLaunchPlan

    data class NoHandler(val restore: AccountRouteSnapshot) : BrowserLaunchPlan
}

internal sealed interface BrowserReturn {
    data class Restore(val snapshot: AccountRouteSnapshot) : BrowserReturn
    data object NoSnapshot : BrowserReturn
}

internal enum class SyntheticAccessOutcome { CONFIRMED_CHALLENGE }
internal enum class RetryTrigger { EXPLICIT_USER_ACTION, AUTOMATIC }
internal enum class RetryDecision { ALLOW_ONE_REQUEST, NOT_EXPLICIT, NOT_CHALLENGED, ALREADY_USED }
internal enum class RecoveryAction { OPEN_WEBSITE, READ_SAVED_COPY, BACK_TO_LIBRARY }

/** Only these local navigation facts are durable. No browser, account, or request result is kept. */
internal data class HandoffPersistedState(
    val returnSnapshot: ByteArray? = null,
    val challengedTargets: Set<String> = emptySet(),
    val retriedTargets: Set<String> = emptySet(),
)

/** The platform adapter owns durability; this core owns only the state contract. */
internal interface HandoffStorage {
    fun read(): HandoffPersistedState
    fun write(state: HandoffPersistedState)
}

/**
 * Pure state decisions for the fixture handoff flow. The caller launches a browser only after
 * receiving [BrowserLaunchPlan.Open], which is returned after the route snapshot is persisted.
 */
internal class BrowserHandoffCore(private val storage: HandoffStorage) {
    @Synchronized
    fun planLaunch(
        target: String,
        snapshot: AccountRouteSnapshot,
        browsers: BrowserAvailability,
    ): BrowserLaunchPlan {
        requireFixtureTarget(target)
        val state = storage.read()
        storage.write(state.copy(returnSnapshot = snapshot.encode()))

        return when {
            browsers.defaultSupportsCustomTabs -> BrowserLaunchPlan.Open(
                target,
                BrowserLaunchMode.CUSTOM_TAB,
                offerAlternateBrowser = browsers.alternateCustomTabsAvailable,
            )
            browsers.alternateCustomTabsAvailable -> BrowserLaunchPlan.Open(
                target,
                BrowserLaunchMode.BROWSER_CHOOSER,
                offerAlternateBrowser = false,
            )
            browsers.defaultCanHandleUrl -> BrowserLaunchPlan.Open(
                target,
                BrowserLaunchMode.DEFAULT_BROWSER,
                offerAlternateBrowser = false,
            )
            else -> BrowserLaunchPlan.NoHandler(snapshot)
        }
    }

    /** Activity resume is only a restore signal. It never changes account or verification state. */
    @Synchronized
    fun restoreAfterReturn(): BrowserReturn = storage.read().returnSnapshot
        ?.let { BrowserReturn.Restore(AccountRouteSnapshot.decode(it)) }
        ?: BrowserReturn.NoSnapshot

    /** Explicit cancellation restores the route to the caller, then removes the pending snapshot. */
    @Synchronized
    fun cancel(): BrowserReturn {
        val state = storage.read()
        val snapshot = state.returnSnapshot?.let(AccountRouteSnapshot::decode)
        storage.write(state.copy(returnSnapshot = null))
        return snapshot?.let(BrowserReturn::Restore) ?: BrowserReturn.NoSnapshot
    }

    /** Called only with an injected synthetic result; there is no transport or site integration. */
    @Synchronized
    fun recordSyntheticOutcome(target: String, outcome: SyntheticAccessOutcome) {
        requireFixtureTarget(target)
        when (outcome) {
            SyntheticAccessOutcome.CONFIRMED_CHALLENGE -> {
                val state = storage.read()
                storage.write(state.copy(challengedTargets = state.challengedTargets + target))
            }
        }
    }

    @Synchronized
    fun speculativeRequestsPaused(target: String): Boolean = target in storage.read().challengedTargets

    /** A challenged target gets one explicit retry; the budget is durable and keyed by target. */
    @Synchronized
    fun retry(target: String, trigger: RetryTrigger): RetryDecision {
        requireFixtureTarget(target)
        if (trigger != RetryTrigger.EXPLICIT_USER_ACTION) return RetryDecision.NOT_EXPLICIT
        val state = storage.read()
        if (target !in state.challengedTargets) return RetryDecision.NOT_CHALLENGED
        if (target in state.retriedTargets) return RetryDecision.ALREADY_USED
        storage.write(state.copy(retriedTargets = state.retriedTargets + target))
        return RetryDecision.ALLOW_ONE_REQUEST
    }

    fun verificationActions(hasSavedCopy: Boolean): List<RecoveryAction> = buildList {
        add(RecoveryAction.OPEN_WEBSITE)
        if (hasSavedCopy) add(RecoveryAction.READ_SAVED_COPY)
        add(RecoveryAction.BACK_TO_LIBRARY)
    }

    fun restrictedActions(hasSavedCopy: Boolean): List<RecoveryAction> =
        if (hasSavedCopy) listOf(
            RecoveryAction.OPEN_WEBSITE,
            RecoveryAction.READ_SAVED_COPY,
            RecoveryAction.BACK_TO_LIBRARY,
        ) else listOf(RecoveryAction.BACK_TO_LIBRARY)

    private fun requireFixtureTarget(target: String) {
        val uri = runCatching { URI(target) }.getOrNull()
        require(uri?.scheme == "https" && uri.host?.endsWith(".invalid") == true &&
            uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null) {
            "Only static HTTPS fixture destinations are eligible"
        }
    }
}
