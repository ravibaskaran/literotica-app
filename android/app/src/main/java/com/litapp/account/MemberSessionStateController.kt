package com.litapp.account

import com.litapp.core.MemberSession

/** Why a verified in-process session is not persisted in the vault. */
internal enum class MemberMemoryPersistence {
    SessionOnly,
    OptedOut,
    SaveFailed,
}

/**
 * Result of restoring the process-scoped session for Activity recreation.
 * A quarantined session stays held for the process but is never promoted to Verified
 * or used for private reads; only a fresh verified sign-in can recover it.
 */
internal sealed interface MemberSessionRestore {
    data class Verified(
        val session: MemberSession,
        val persistence: MemberMemoryPersistence = MemberMemoryPersistence.SessionOnly,
        val presence: MemberCredentialPresence = MemberCredentialPresence.Absent,
    ) : MemberSessionRestore

    data class Quarantined(
        val session: MemberSession,
        val presence: MemberCredentialPresence = MemberCredentialPresence.Absent,
    ) : MemberSessionRestore

    data object Absent : MemberSessionRestore
}

/**
 * Production owner of SessionOnly (B) process memory and its quarantine state. AppState
 * delegates lifecycle events here so a section 401, expired credential, sign-out, removal,
 * account switch or recreation cannot revive a rejected B session as Verified.
 */
internal class MemberSessionStateController(
    private val memory: MemberSessionMemory = MemberSessionMemory(),
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val lock = Any()
    private var quarantined = false
    private var persistence = MemberMemoryPersistence.SessionOnly
    private var presence = MemberCredentialPresence.Absent

    /** Stores an in-process session only after the current generation verified it. */
    fun rememberVerified(
        session: MemberSession,
        persistence: MemberMemoryPersistence = MemberMemoryPersistence.SessionOnly,
        presence: MemberCredentialPresence = MemberCredentialPresence.Absent,
    ) {
        synchronized(lock) {
            if (!isValidRestoredSession(session) ||
                checkActivationCandidate(session, nowEpochSeconds()) != ActivationCandidateCheck.Eligible
            ) {
                clear()
                return
            }
            memory.store(session)
            quarantined = false
            this.persistence = persistence
            this.presence = presence
        }
    }

    /** Rotation/recreation restore within this process. Expired or unusable memory is cleared. */
    fun restoreForRotation(): MemberSessionRestore {
        synchronized(lock) {
            val session = memory.current()
            if (session == null || !isValidRestoredSession(session)) {
                clear()
                return MemberSessionRestore.Absent
            }
            if (checkActivationCandidate(session, nowEpochSeconds()) != ActivationCandidateCheck.Eligible) {
                clear()
                return MemberSessionRestore.Absent
            }
            return if (quarantined) {
                MemberSessionRestore.Quarantined(session, presence)
            } else {
                MemberSessionRestore.Verified(session, persistence, presence)
            }
        }
    }

    /**
     * Section-level 401/rejection quarantine. A late callback from a previous account or
     * credential cannot quarantine the currently held session.
     */
    fun onSectionRejected(session: MemberSession?): Boolean {
        val target = session ?: return false
        synchronized(lock) {
            val current = memory.current() ?: return false
            if (current.userId != target.userId || current.jwt != target.jwt) return false
            quarantined = true
            return true
        }
    }

    /** Expiry or confirmed credential invalidation clears the held B session. */
    fun onExpired(session: MemberSession? = null): Boolean = clearMatching(session)

    fun onLogout() = clear()

    fun onAccountSwitch() = clear()

    fun clear() {
        synchronized(lock) {
            memory.clear()
            quarantined = false
            persistence = MemberMemoryPersistence.SessionOnly
            presence = MemberCredentialPresence.Absent
        }
    }

    fun isQuarantined(): Boolean = synchronized(lock) { quarantined }

    private fun clearMatching(session: MemberSession?): Boolean {
        synchronized(lock) {
            if (session != null) {
                val current = memory.current()
                if (current == null || current.userId != session.userId || current.jwt != session.jwt) {
                    return false
                }
            }
            memory.clear()
            quarantined = false
            persistence = MemberMemoryPersistence.SessionOnly
            presence = MemberCredentialPresence.Absent
            return true
        }
    }
}

/** Process singleton: recreated Activities share one B memory and quarantine boundary. */
internal object MemberSessionStateRegistry {
    private val lock = Any()
    private var controller: MemberSessionStateController? = null

    fun forProcess(): MemberSessionStateController = synchronized(lock) {
        controller ?: MemberSessionStateController(
            memory = MemberSessionMemoryRegistry.memory(),
        ).also { controller = it }
    }

    /** Simulates process death in tests; real process death drops this singleton naturally. */
    internal fun resetForTests() {
        synchronized(lock) {
            controller = null
            MemberSessionMemoryRegistry.resetForTests()
        }
    }
}
