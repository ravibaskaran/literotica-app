package com.litapp.account

import com.litapp.core.DEFAULT_AUTH_ORIGIN
import com.litapp.core.FreshAuthAttemptToken
import com.litapp.core.FreshAuthTransportResult
import com.litapp.core.FreshIssuanceProof
import com.litapp.core.MemberReadAcceptance
import com.litapp.core.MemberSession
import com.litapp.core.newFreshAuthAttemptToken
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Production seam around the pinned auth transport; tests inject a fake without network. */
internal interface NativeAuthTransport {
    suspend fun exchangeFresh(
        username: String,
        password: String,
        generation: Long,
        attempt: FreshAuthAttemptToken,
    ): FreshAuthTransportResult

    suspend fun verifyMemberRead(jwt: String): MemberReadAcceptance
}

internal sealed interface NativeAuthPersistence {
    /** Session-only (B): capability has no approved persistence; no vault call is performed. */
    data object NotPersisted : NativeAuthPersistence
    /** Persistent capability available, but the user did not opt in; no vault call is performed. */
    data object OptedOut : NativeAuthPersistence
    /** Only a confirmed committed vault write reports Saved. */
    data class Saved(val pendingClearResolved: Boolean) : NativeAuthPersistence
    data class Failed(
        val reason: VaultFailureReason,
        val pendingClearResolved: Boolean,
    ) : NativeAuthPersistence
}

internal sealed interface NativeAuthOutcome {
    data class Blocked(val message: String) : NativeAuthOutcome
    data class Challenge(val verifyUrl: String, val message: String) : NativeAuthOutcome
    data class Failure(val message: String) : NativeAuthOutcome
    data class Unconfirmed(val decision: IdentityDecision) : NativeAuthOutcome
    data class Rejected(val decision: IdentityDecision) : NativeAuthOutcome
    data class Verified(
        val session: MemberSession,
        val persistence: NativeAuthPersistence,
        val proof: FreshIssuanceProof,
    ) : NativeAuthOutcome
    data object Stale : NativeAuthOutcome
}

/** Held-session recheck via member read only; never starts fresh login or replays a password. */
internal sealed interface NativeMemberRecheckOutcome {
    data class Verified(val session: MemberSession) : NativeMemberRecheckOutcome
    data class Unconfirmed(val decision: IdentityDecision) : NativeMemberRecheckOutcome
    data class Rejected(val decision: IdentityDecision) : NativeMemberRecheckOutcome
    data class Challenge(val verifyUrl: String, val message: String) : NativeMemberRecheckOutcome
    data class Failure(val message: String) : NativeMemberRecheckOutcome
    data class Blocked(val message: String) : NativeMemberRecheckOutcome
    data object Stale : NativeMemberRecheckOutcome
}

/**
 * Actual sign-in orchestration used by AppState: gate -> fresh login adapter(generation) ->
 * activation candidate checks -> proof binding validation -> member read acceptance ->
 * current-generation promotion -> optional persistence. Fresh issuance can only promote
 * with the attempt-bound proof and an accepted session-dependent member read; SessionOnly
 * never touches the vault.
 */
internal class NativeAuthOrchestrator(
    private val transport: NativeAuthTransport?,
    private val vaultOwner: MemberVaultOwner? = null,
    private val gate: () -> MemberLoginPolicy,
    private val expectedAuthOrigin: String = DEFAULT_AUTH_ORIGIN,
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val attemptCounter = AtomicLong(0L)
    private val pendingAttempt = AtomicReference<FreshAuthAttemptToken?>(null)

    /** Explicit user cancel/logout invalidates any in-flight fresh attempt. */
    fun cancelPendingAttempt() {
        pendingAttempt.set(null)
    }

    suspend fun attemptSignIn(
        username: String,
        password: String,
        generation: Long,
        persistOptIn: Boolean = false,
        isCurrent: (Long) -> Boolean,
        promote: (MemberSession, Long) -> Boolean,
    ): NativeAuthOutcome {
        val loginPolicy = gate()
        if (loginPolicy.mode == NativeAuthMode.Unavailable ||
            !loginPolicy.canShowCredentialForm ||
            !loginPolicy.canCallLoginNetwork
        ) {
            return NativeAuthOutcome.Blocked(loginPolicy.explanation)
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
        val client = transport ?: return NativeAuthOutcome.Failure("Sign in is unavailable right now.")

        val persistentCapable = loginPolicy.mode == NativeAuthMode.Persistent && loginPolicy.canSaveToken
        // SessionOnly (B) never touches the vault owner. Persistent attempts still advance the
        // ordering generation even without opt-in so an older in-flight save cannot commit later.
        val vaultToken = if (persistentCapable) vaultOwner?.beginAttempt() else null
        val normalizedUsername = username.trim()
        val attemptToken = newFreshAuthAttemptToken(
            attemptId = attemptCounter.incrementAndGet(),
            generation = generation,
            expectedOrigin = expectedAuthOrigin,
            username = normalizedUsername,
            password = password,
        )
        pendingAttempt.set(attemptToken)
        try {
        val loginResult = try {
            client.exchangeFresh(normalizedUsername, password, generation, attemptToken)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return NativeAuthOutcome.Failure("Could not sign in. Try again.")
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
        val issued = when (loginResult) {
            is FreshAuthTransportResult.Issued -> loginResult
            is FreshAuthTransportResult.ChallengeRequired -> return NativeAuthOutcome.Challenge(
                verifyUrl = loginResult.verifyUrl,
                message = loginResult.message,
            )
            is FreshAuthTransportResult.Rejected -> return NativeAuthOutcome.Failure(loginResult.message)
            is FreshAuthTransportResult.Failure -> return NativeAuthOutcome.Failure(loginResult.message)
            is FreshAuthTransportResult.Offline -> return NativeAuthOutcome.Failure(loginResult.message)
            is FreshAuthTransportResult.RateLimited -> return NativeAuthOutcome.Failure(loginResult.message)
            is FreshAuthTransportResult.Unavailable -> return NativeAuthOutcome.Failure(loginResult.message)
        }
        val candidate = issued.session
        when (checkActivationCandidate(candidate, nowEpochSeconds())) {
            ActivationCandidateCheck.Eligible -> Unit
            ActivationCandidateCheck.MissingExpiry,
            ActivationCandidateCheck.MalformedExpiry,
            -> return NativeAuthOutcome.Failure("Sign-in response is missing a valid expiry. Sign in again.")
            ActivationCandidateCheck.Expired -> return NativeAuthOutcome.Failure("Sign-in session expired. Sign in again.")
            ActivationCandidateCheck.InvalidToken,
            ActivationCandidateCheck.InvalidSubject,
            -> return NativeAuthOutcome.Failure("Could not verify this sign-in. Try again.")
        }
        when (validateFreshIssuanceProof(
            proof = issued.proof,
            attempt = attemptToken,
            expectedOrigin = expectedAuthOrigin,
            expectedGeneration = generation,
            currentGeneration = generation,
            candidate = candidate,
        )) {
            FreshProofValidation.Valid -> Unit
            FreshProofValidation.WrongAttempt,
            FreshProofValidation.WrongGeneration,
            FreshProofValidation.StaleGeneration,
            -> return NativeAuthOutcome.Stale
            FreshProofValidation.Missing,
            FreshProofValidation.WrongOrigin,
            FreshProofValidation.CredentialMismatch,
            FreshProofValidation.SessionMismatch,
            -> return NativeAuthOutcome.Failure("Could not verify this sign-in. Try again.")
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale

        val memberRead = try {
            client.verifyMemberRead(candidate.jwt)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            MemberReadAcceptance.Unavailable("Could not verify this session.")
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
        val verificationOutcome = when (memberRead) {
            is MemberReadAcceptance.Challenge -> return NativeAuthOutcome.Challenge(
                verifyUrl = memberRead.verifyUrl,
                message = memberRead.message,
            )
            else -> classifyMemberReadAcceptance(memberRead, candidate.userId)
        }
        val promotion = decideCandidatePromotion(
            candidate = candidate,
            nowEpochSeconds = nowEpochSeconds(),
            resultGeneration = generation,
            currentGeneration = generation,
            identityOutcome = verificationOutcome,
            mode = loginPolicy.mode,
            persistOptIn = persistOptIn,
            canSaveToken = loginPolicy.canSaveToken,
        )
        if (!promotion.promoted) {
            return when (promotion.denial) {
                CandidatePromotionDenial.StaleGeneration -> NativeAuthOutcome.Stale
                CandidatePromotionDenial.CandidateNotEligible ->
                    NativeAuthOutcome.Failure("Sign-in session expired. Sign in again.")
                CandidatePromotionDenial.AccountMismatch ->
                    NativeAuthOutcome.Rejected(
                        decideMemberVerification(
                            MemberVerificationOrigin.FreshSignIn,
                            IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.AccountMismatch),
                            loginPolicy,
                        ),
                    )
                CandidatePromotionDenial.ModeUnavailable ->
                    NativeAuthOutcome.Blocked(loginPolicy.explanation)
                CandidatePromotionDenial.IdentityNotConfirmed -> {
                    val decision = decideMemberVerification(
                        MemberVerificationOrigin.FreshSignIn,
                        verificationOutcome,
                        loginPolicy,
                    )
                    if (verificationOutcome is IdentityConfirmationOutcome.Rejected) {
                        NativeAuthOutcome.Rejected(decision)
                    } else {
                        NativeAuthOutcome.Unconfirmed(decision)
                    }
                }
                null -> NativeAuthOutcome.Failure("Could not verify this sign-in. Try again.")
            }
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
        if (pendingAttempt.get() !== attemptToken) return NativeAuthOutcome.Stale
        if (!promote(candidate, generation)) return NativeAuthOutcome.Stale
        pendingAttempt.compareAndSet(attemptToken, null)
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale

        if (!persistentCapable) {
            return NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.NotPersisted, issued.proof)
        }
        if (!persistOptIn) {
            return NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.OptedOut, issued.proof)
        }
        val owner = vaultOwner
        val token = vaultToken
        if (owner == null || token == null) {
            return NativeAuthOutcome.Verified(
                candidate,
                NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
                issued.proof,
            )
        }
        val saveResult = try {
            owner.save(candidate, token)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return NativeAuthOutcome.Verified(
                candidate,
                NativeAuthPersistence.Failed(VaultFailureReason.Unknown, pendingClearResolved = false),
                issued.proof,
            )
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
        val persistence = when (saveResult) {
            is MemberVaultSaveResult.Saved -> NativeAuthPersistence.Saved(saveResult.pendingClearResolved)
            is MemberVaultSaveResult.Failed -> NativeAuthPersistence.Failed(
                saveResult.reason,
                saveResult.pendingClearResolved,
            )
            MemberVaultSaveResult.Skipped -> NativeAuthPersistence.Failed(
                VaultFailureReason.StorageInaccessible,
                pendingClearResolved = false,
            )
        }
        return NativeAuthOutcome.Verified(candidate, persistence, issued.proof)
        } finally {
            pendingAttempt.compareAndSet(attemptToken, null)
        }
    }

    /**
     * Foreground retry and policy-approved cold restore recheck a held session through the
     * session-dependent member read. Never performs fresh login or replays a password.
     * Cold restore fails closed unless [memberVerificationCapability] approves it, and
     * FreshSignIn must use [attemptSignIn].
     */
    suspend fun recheckHeldSession(
        session: MemberSession,
        generation: Long,
        origin: MemberVerificationOrigin,
        isCurrent: (Long) -> Boolean,
    ): NativeMemberRecheckOutcome {
        val loginPolicy = gate()
        if (!isCurrent(generation)) return NativeMemberRecheckOutcome.Stale
        if (origin == MemberVerificationOrigin.FreshSignIn) {
            val decision = decideMemberVerification(
                origin,
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
                loginPolicy,
                retryBound = 0,
            )
            return NativeMemberRecheckOutcome.Unconfirmed(decision)
        }
        if (!memberVerificationCapability(origin, loginPolicy).canVerify) {
            val decision = decideMemberVerification(
                origin,
                IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract),
                loginPolicy,
                retryBound = 0,
            )
            return NativeMemberRecheckOutcome.Unconfirmed(decision)
        }
        val candidateCheck = checkActivationCandidate(session, nowEpochSeconds())
        if (candidateCheck != ActivationCandidateCheck.Eligible) {
            // AUTH68: an unusable local record is not proof of server revocation. Keep a local
            // expiry, a missing expiry and a malformed expiry apart from a refused session.
            val reason = when (candidateCheck) {
                ActivationCandidateCheck.Expired,
                ActivationCandidateCheck.MissingExpiry,
                ActivationCandidateCheck.MalformedExpiry,
                -> IdentityRejectedReason.SessionExpiredLocally
                else -> IdentityRejectedReason.RevokedCredentials
            }
            val decision = decideMemberVerification(
                origin,
                IdentityConfirmationOutcome.Rejected(reason),
                loginPolicy,
                retryBound = 0,
            )
            return NativeMemberRecheckOutcome.Rejected(decision)
        }
        val client = transport ?: return NativeMemberRecheckOutcome.Failure("Session check is unavailable right now.")
        val memberRead = try {
            client.verifyMemberRead(session.jwt)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return NativeMemberRecheckOutcome.Failure("Could not verify this session. Try again.")
        }
        if (!isCurrent(generation)) return NativeMemberRecheckOutcome.Stale
        return when (memberRead) {
            is MemberReadAcceptance.Accepted -> NativeMemberRecheckOutcome.Verified(session)
            is MemberReadAcceptance.Challenge -> NativeMemberRecheckOutcome.Challenge(
                verifyUrl = memberRead.verifyUrl,
                message = memberRead.message,
            )
            else -> {
                val outcome = classifyMemberReadAcceptance(memberRead, session.userId)
                val decision = decideMemberVerification(origin, outcome, loginPolicy)
                if (outcome is IdentityConfirmationOutcome.Rejected) {
                    NativeMemberRecheckOutcome.Rejected(decision)
                } else {
                    NativeMemberRecheckOutcome.Unconfirmed(decision)
                }
            }
        }
    }
}
