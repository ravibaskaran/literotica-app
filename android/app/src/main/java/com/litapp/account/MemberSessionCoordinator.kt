package com.litapp.account

import com.litapp.core.MemberSession

/**
 * Pure session/request coordinator (P6-08.2): owns generation, single
 * verification ownership, quarantine, account-scoped loaded markers and the
 * optional pending route. AppState mirrors observable fields into Compose state
 * and calls this object for every lifecycle and late-callback decision.
 */
internal class MemberSessionCoordinator {
    var generation: Long = 0L
        private set
    private var verificationInFlight: Boolean = false
    private var verificationGeneration: Long = -1L
    private var listsLoadedGeneration: Long = -1L

    var current: MemberSession? = null
        private set
    var status: MemberSessionStatus = MemberSessionStatus.SignedOut
        private set
    var quarantined: Boolean = false
        private set
    var pendingRoute: PendingMemberRoute? = null
        private set
    var resumedRoute: PendingMemberRoute? = null
        private set

    fun isCurrent(resultGeneration: Long): Boolean =
        !isStaleMemberResult(resultGeneration, generation)

    /** Invalidates all older callbacks; used for sign-in, logout and confirmed rejection. */
    fun nextGeneration(): Long {
        generation += 1
        verificationInFlight = false
        verificationGeneration = -1L
        listsLoadedGeneration = -1L
        return generation
    }

    fun resetLocal(status: MemberSessionStatus) {
        nextGeneration()
        markCleared(status)
    }

    /** Clears ownership without changing generation (callers bump generation explicitly). */
    fun markCleared(status: MemberSessionStatus) {
        current = null
        this.status = status
        quarantined = false
        verificationInFlight = false
        verificationGeneration = -1L
        listsLoadedGeneration = -1L
        pendingRoute = null
        resumedRoute = null
    }

    /** Accepts a validated restored session; returns null when the record is unusable. */
    fun beginRestore(session: MemberSession): Long? {
        if (!isValidRestoredSession(session)) return null
        val next = nextGeneration()
        current = session
        status = MemberSessionStatus.Verifying
        quarantined = false
        resumedRoute = null
        return next
    }

    /** Begins sign-in ownership and clears any previous account's pending route. */
    fun beginSignIn(): Long {
        val next = nextGeneration()
        resumedRoute = null
        pendingRoute = null
        return next
    }

    fun acceptSignedIn(session: MemberSession, generation: Long): Boolean {
        if (!isCurrent(generation) || !isValidRestoredSession(session)) return false
        current = session
        status = MemberSessionStatus.Verifying
        quarantined = false
        return true
    }

    /** Single owner of verification: concurrent or stale requests do not start a second check. */
    fun beginVerification(resultGeneration: Long): Boolean {
        if (!isCurrent(resultGeneration)) return false
        if (verificationInFlight && verificationGeneration == resultGeneration) return false
        verificationInFlight = true
        verificationGeneration = resultGeneration
        if (current != null) status = MemberSessionStatus.Verifying
        return true
    }

    fun finishVerification(resultGeneration: Long) {
        if (verificationGeneration == resultGeneration) {
            verificationInFlight = false
            verificationGeneration = -1L
        }
    }

    fun isVerificationInFlight(): Boolean = verificationInFlight

    fun applyCheckOutcome(resultGeneration: Long, outcome: MemberCheckOutcome): MemberSessionStatus? {
        if (!isCurrent(resultGeneration)) return null
        finishVerification(resultGeneration)
        val session = current
        return when (outcome) {
            MemberCheckOutcome.Ok -> {
                status = MemberSessionStatus.Verified
                quarantined = false
                consumePendingRoute(resultGeneration)
                status
            }
            MemberCheckOutcome.Unauthorized -> {
                resetLocal(MemberSessionStatus.ExpiredOrRevoked)
                memberSessionStatusFromCoordinator()
            }
            is MemberCheckOutcome.Challenge -> {
                status = MemberSessionStatus.ChallengeRequired
                quarantined = true
                status
            }
            MemberCheckOutcome.Offline,
            MemberCheckOutcome.NotFound,
            MemberCheckOutcome.Unavailable,
            -> {
                status = MemberSessionStatus.Unavailable
                quarantined = true
                status
            }
            MemberCheckOutcome.RateLimited -> {
                status = MemberSessionStatus.RateLimited
                quarantined = true
                status
            }
        }.also {
            if (session == null && outcome == MemberCheckOutcome.Ok) {
                status = MemberSessionStatus.SignedOut
            }
        }
    }

    private fun memberSessionStatusFromCoordinator(): MemberSessionStatus = status

    fun markRejected(resultGeneration: Long): Boolean {
        if (!isCurrent(resultGeneration)) return false
        quarantined = true
        status = MemberSessionStatus.Verifying
        return true
    }

    /**
     * Quarantine further data requests after a section-level offline/challenge/rate-limit/service
     * error while keeping the currently verified session visible so prior rows stay on screen.
     */
    fun quarantineDataFailure(resultGeneration: Long): Boolean {
        if (!isCurrent(resultGeneration) || current == null) return false
        quarantined = true
        return true
    }

    fun canRequestData(): Boolean =
        current != null && canUseMemberCredentials(status, quarantined)

    fun sessionForDataRequest(resultGeneration: Long): MemberSession? {
        if (!isCurrent(resultGeneration) || !canRequestData()) return null
        return current
    }

    fun listsAreLoaded(resultGeneration: Long): Boolean =
        isCurrent(resultGeneration) && listsLoadedGeneration == resultGeneration

    fun markListsLoaded(resultGeneration: Long) {
        if (isCurrent(resultGeneration)) listsLoadedGeneration = resultGeneration
    }

    fun invalidateLists() {
        listsLoadedGeneration = -1L
    }

    fun requestRoute(section: AccountSection, listId: Int? = null) {
        val pending = PendingMemberRoute(section, current?.userId, listId)
        if (canRequestData()) {
            resumedRoute = pending
            pendingRoute = null
        } else {
            pendingRoute = pending
        }
    }

    fun discardPendingRoute() {
        pendingRoute = null
    }

    fun clearResumedRoute() {
        resumedRoute = null
    }

    private fun consumePendingRoute(resultGeneration: Long) {
        val pending = pendingRoute ?: return
        pendingRoute = null
        if (pendingRouteResumes(pending, resultGeneration, current?.userId ?: -1L)) {
            resumedRoute = pending
        }
    }

    private fun pendingRouteResumes(
        pending: PendingMemberRoute,
        resultGeneration: Long,
        verifiedUserId: Long,
    ): Boolean = shouldResumePendingRoute(
        pending = pending,
        resultGeneration = resultGeneration,
        currentGeneration = generation,
        verifiedUserId = verifiedUserId,
        status = status,
    )
}
