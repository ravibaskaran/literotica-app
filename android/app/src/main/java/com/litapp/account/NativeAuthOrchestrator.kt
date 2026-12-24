package com.litapp.account

import com.litapp.core.LiveResult
import com.litapp.core.MemberSession
import kotlinx.coroutines.CancellationException

/** Production seam around the pinned auth transport; tests inject a fake without network. */
internal interface NativeAuthTransport {
    suspend fun login(username: String, password: String): LiveResult<MemberSession>
}

/**
 * Independent identity verifier seam. Production has no approved verifier and must stay
 * fail-closed; tests may inject a verifier only for the approved-contract code path.
 */
internal interface NativeIdentityVerifier {
    suspend fun verify(candidate: MemberSession, generation: Long): IdentityConfirmationOutcome
}

internal object FailClosedNativeIdentityVerifier : NativeIdentityVerifier {
    override suspend fun verify(candidate: MemberSession, generation: Long): IdentityConfirmationOutcome =
        IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.NoApprovedContract)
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
    ) : NativeAuthOutcome
    data object Stale : NativeAuthOutcome
}

/**
 * Actual sign-in orchestration used by AppState: gate -> transport -> activation candidate
 * checks -> independent verification -> current-generation promotion -> optional persistence.
 * No candidate is promoted or saved before verification, and SessionOnly never touches the vault.
 */
internal class NativeAuthOrchestrator(
    private val transport: NativeAuthTransport?,
    private val verifier: NativeIdentityVerifier = FailClosedNativeIdentityVerifier,
    private val vaultOwner: MemberVaultOwner? = null,
    private val gate: () -> MemberLoginPolicy,
    private val nowEpochSeconds: () -> Long = { System.currentTimeMillis() / 1000L },
) {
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
        val persistenceAllowed = memberPersistenceAllowed(loginPolicy, persistOptIn)
        // Every attempt advances the vault ordering generation, even without opt-in, so an
        // older in-flight save cannot commit after a newer account switch.
        val vaultToken = vaultOwner?.beginAttempt()

        val loginResult = try {
            client.login(username, password)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return NativeAuthOutcome.Failure("Could not sign in. Try again.")
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
        val candidate = when (loginResult) {
            is LiveResult.Ok -> loginResult.value
            is LiveResult.ChallengeRequired -> return NativeAuthOutcome.Challenge(
                verifyUrl = loginResult.verifyUrl,
                message = loginResult.message,
            )
            is LiveResult.Unauthorized -> return NativeAuthOutcome.Failure(loginResult.message)
            is LiveResult.Offline -> return NativeAuthOutcome.Failure(loginResult.message)
            is LiveResult.RateLimited -> return NativeAuthOutcome.Failure(loginResult.message)
            is LiveResult.NotFound -> return NativeAuthOutcome.Failure(loginResult.message)
            is LiveResult.Unavailable -> return NativeAuthOutcome.Failure(loginResult.message)
        }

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

        val verificationOutcome = try {
            verifier.verify(candidate, generation)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ServiceUnavailable)
        }
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale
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
        if (!promote(candidate, generation)) return NativeAuthOutcome.Stale
        if (!isCurrent(generation)) return NativeAuthOutcome.Stale

        if (!persistentCapable) {
            return NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.NotPersisted)
        }
        if (!persistOptIn) {
            return NativeAuthOutcome.Verified(candidate, NativeAuthPersistence.OptedOut)
        }
        val owner = vaultOwner
        val token = vaultToken
        if (owner == null || token == null) {
            return NativeAuthOutcome.Verified(
                candidate,
                NativeAuthPersistence.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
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
        return NativeAuthOutcome.Verified(candidate, persistence)
    }
}
