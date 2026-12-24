package com.litapp.account

import com.litapp.core.MemberSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Narrow storage boundary matching TokenVault's read/save/clearDurably surface. */
interface MemberVaultBackend {
    fun read(): VaultReadOutcome
    fun save(session: MemberSession): VaultWriteOutcome
    fun clearDurably(): VaultClearOutcome

    /**
     * True when a prior logical sign-out left physical cleanup unfinished (a signed-out
     * marker with leftover encrypted keys) that persists across process restart.
     * Backends without persisted markers keep the default false.
     */
    fun hasPendingCleanup(): Boolean = false
}

/** Identifies one registered logout/invalidation; late completions must present the same token. */
data class VaultInvalidationToken(val epoch: Long)

sealed interface MemberVaultReadResult {
    data class Fresh(val outcome: VaultReadOutcome) : MemberVaultReadResult
    data object Stale : MemberVaultReadResult
}

sealed interface MemberVaultSaveResult {
    data class Saved(val pendingClearResolved: Boolean) : MemberVaultSaveResult
    data class Failed(
        val reason: VaultFailureReason,
        val pendingClearResolved: Boolean,
    ) : MemberVaultSaveResult
    data object Skipped : MemberVaultSaveResult
}

/**
 * Process-scoped serializer for vault read, save, invalidation and retry. Holds no Activity
 * or UI state; one instance is shared by every AppState lifecycle.
 *
 * Pending-clear rules:
 * - A pending clear exists after a Failed or Durable invalidation, or when the backend
 *   reports persisted pending cleanup (marker plus leftover keys) at construction.
 * - While pending, [read] returns Absent and [retryPendingClear] may finish cleanup.
 * - Only [VaultClearOutcome.Cleared] resolves pending during invalidation/retry; Durable
 *   keeps it pending because physical deletion is still owed.
 * - [save] with pending cleanup clears first, then writes under the current token. A
 *   Cleared pre-clear resolves pending before the save; a Durable pre-clear resolves only
 *   if the replacement save commits (a failed save rollback leaves the pending marker/blob).
 * - Pending epochs are owned by the current invalidation; stale retries skip once a newer
 *   invalidation or a committed save has replaced/resolved the pending epoch.
 */
class MemberVaultOwner(private val backend: MemberVaultBackend?) {
    private val mutex = Mutex()
    private val stateLock = Any()
    private var generation = 0L
    private var epoch = 0L
    private var pendingEpoch: Long? = null

    init {
        // A previous process may have ended after a Durable sign-out committed the marker
        // but before physical removal. Register that cleanup as pending so restore stays
        // Absent and retryPendingClear can finish it.
        val backendPending = try {
            backend?.hasPendingCleanup() == true
        } catch (e: Exception) {
            false
        }
        if (backendPending) {
            synchronized(stateLock) {
                epoch += 1
                pendingEpoch = epoch
            }
        }
    }

    val isAvailable: Boolean get() = backend != null

    /** Starts a restore or sign-in attempt; older read/save tokens become stale. */
    fun beginAttempt(): VaultOperationToken = synchronized(stateLock) {
        generation += 1
        VaultOperationToken(generation)
    }

    /**
     * Registers a pending invalidation synchronously (before any suspension) and advances the
     * lifecycle generation so older writes and clears cannot win.
     */
    fun beginInvalidation(): VaultInvalidationToken = synchronized(stateLock) {
        generation += 1
        epoch += 1
        pendingEpoch = epoch
        VaultInvalidationToken(epoch)
    }

    fun isCurrent(token: VaultOperationToken): Boolean = synchronized(stateLock) {
        orderingDecision(token, generation) == VaultOrderingDecision.Proceed
    }

    fun hasPendingClear(): Boolean = synchronized(stateLock) { pendingEpoch != null }

    /** True when the backend still holds a signed-out marker with leftover encrypted keys. */
    fun hasPersistedPendingCleanup(): Boolean = try {
        backend?.hasPendingCleanup() == true
    } catch (_: Exception) {
        false
    }

    suspend fun read(token: VaultOperationToken): MemberVaultReadResult {
        if (!isCurrent(token)) return MemberVaultReadResult.Stale
        val vault = backend ?: return MemberVaultReadResult.Fresh(VaultReadOutcome.Absent)
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!isCurrent(token)) return@withLock MemberVaultReadResult.Stale
                // A pending logout keeps the vault logically signed out until it is cleared or
                // replaced by a new sign-in save.
                if (synchronized(stateLock) { pendingEpoch != null }) {
                    return@withLock MemberVaultReadResult.Fresh(VaultReadOutcome.Absent)
                }
                val outcome = vault.read()
                if (isCurrent(token)) {
                    MemberVaultReadResult.Fresh(outcome)
                } else {
                    MemberVaultReadResult.Stale
                }
            }
        }
    }

    suspend fun save(session: MemberSession, token: VaultOperationToken): MemberVaultSaveResult {
        if (!isCurrent(token)) return MemberVaultSaveResult.Skipped
        val vault = backend ?: return MemberVaultSaveResult.Skipped
        return withContext(NonCancellable + Dispatchers.IO) {
            mutex.withLock {
                if (!isCurrent(token)) return@withLock MemberVaultSaveResult.Skipped
                val pending = synchronized(stateLock) { pendingEpoch }
                var pendingResolved = false
                var cleanupStillPending = false
                if (pending != null) {
                    val cleared = vault.clearDurably()
                    if (!cleared.isDurableSuccess()) {
                        val reason = (cleared as? VaultClearOutcome.Failed)?.reason
                            ?: VaultFailureReason.StorageInaccessible
                        return@withLock MemberVaultSaveResult.Failed(
                            reason = reason,
                            pendingClearResolved = false,
                        )
                    }
                    if (cleared is VaultClearOutcome.Cleared) {
                        // Physical deletion committed; the pending cleanup is complete.
                        synchronized(stateLock) {
                            if (pendingEpoch == pending) {
                                pendingEpoch = null
                                pendingResolved = true
                            }
                        }
                    } else {
                        // Durable only wrote the signed-out marker. The pending clear stays
                        // registered until the replacement save actually commits, or the
                        // save fails and the rollback leaves the old marker/blob pending.
                        cleanupStillPending = true
                    }
                }
                // A newer sign-in/logout invalidates this write; leave any newer pending clear intact.
                if (!isCurrent(token)) return@withLock MemberVaultSaveResult.Skipped
                when (val write = vault.save(session)) {
                    VaultWriteOutcome.Saved -> {
                        if (cleanupStillPending) {
                            // The committed save replaced the stale record and cleared the marker,
                            // so the pending cleanup is resolved by replacement.
                            synchronized(stateLock) {
                                if (pendingEpoch == pending) {
                                    pendingEpoch = null
                                    pendingResolved = true
                                }
                            }
                        }
                        synchronized(stateLock) { epoch += 1 }
                        if (isCurrent(token)) {
                            MemberVaultSaveResult.Saved(pendingResolved)
                        } else {
                            // The write committed while a newer attempt/invalidation raced.
                            // Roll it back under the same mutex so a stale candidate cannot be restored.
                            val rollback = try {
                                vault.clearDurably()
                            } catch (_: Exception) {
                                null
                            }
                            if (rollback !is VaultClearOutcome.Cleared) {
                                synchronized(stateLock) {
                                    if (pendingEpoch == null) {
                                        epoch += 1
                                        pendingEpoch = epoch
                                    }
                                }
                            }
                            MemberVaultSaveResult.Skipped
                        }
                    }
                    is VaultWriteOutcome.Failed -> {
                        // On a Durable fallback the rollback restores the signed-out marker and
                        // stale blob, so pendingClearResolved stays false and retry remains.
                        if (isCurrent(token)) {
                            MemberVaultSaveResult.Failed(write.reason, pendingResolved)
                        } else {
                            MemberVaultSaveResult.Skipped
                        }
                    }
                }
            }
        }
    }

    suspend fun invalidate(): VaultClearOutcome? = completeInvalidation(beginInvalidation())

    /**
     * Cancellation-safe durable clear for a registered invalidation. A completion whose epoch
     * was already resolved or replaced is skipped so it cannot clear a newer account.
     *
     * Pending cleanup resolves only on [VaultClearOutcome.Cleared] (physical deletion).
     * [VaultClearOutcome.Durable] keeps the pending flag so retry remains available;
     * [VaultClearOutcome.Failed] also keeps it.
     */
    suspend fun completeInvalidation(token: VaultInvalidationToken): VaultClearOutcome? {
        val vault = backend
        if (vault == null) {
            synchronized(stateLock) {
                if (pendingEpoch == token.epoch) pendingEpoch = null
            }
            return null
        }
        return withContext(NonCancellable + Dispatchers.IO) {
            mutex.withLock {
                val stillPending = synchronized(stateLock) { pendingEpoch == token.epoch }
                if (!stillPending) return@withLock null
                val outcome = vault.clearDurably()
                synchronized(stateLock) {
                    if (pendingEpoch == token.epoch) {
                        pendingEpoch = if (outcome is VaultClearOutcome.Cleared) null else token.epoch
                    }
                }
                outcome
            }
        }
    }

    suspend fun retryPendingClear(): VaultClearOutcome? {
        val pending = synchronized(stateLock) { pendingEpoch } ?: return null
        return completeInvalidation(VaultInvalidationToken(pending))
    }
}

/** Process singleton so recreated Activities share one vault ordering boundary. */
internal object MemberVaultOwnerRegistry {
    private val lock = Any()
    private var owner: MemberVaultOwner? = null

    fun forProcess(createBackend: () -> MemberVaultBackend?): MemberVaultOwner =
        synchronized(lock) {
            owner ?: MemberVaultOwner(createBackend()).also { owner = it }
        }

    internal fun resetForTests() {
        synchronized(lock) { owner = null }
    }
}
