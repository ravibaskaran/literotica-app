package com.litapp.account

/**
 * Account-scoped Member Hub sections (P6-03.1). Local Library is intentionally not a
 * section here: it stays a separate device surface and is never gated or cleared by
 * member section state.
 */
internal enum class MemberHubSection {
    Identity,
    Activity,
    Collections,
    Following,
    WebTools,
}

internal enum class MemberSectionLoadState {
    SignedOut,
    Loading,
    Unverified,
    Ready,
    Empty,
    Failed,
    Paused,
}

internal data class MemberSectionState(
    val section: MemberHubSection,
    val state: MemberSectionLoadState,
    val sourceLabel: String,
    val errorMessage: String? = null,
    val canRetry: Boolean = false,
    /** Known count only; null when unknown, loading, failed, paused or signed out. */
    val count: Int? = null,
)

internal data class MemberHubModel(
    val sections: Map<MemberHubSection, MemberSectionState>,
    val identityVerified: Boolean,
)

private val NATIVE_HUB_SECTIONS: Set<MemberHubSection> = setOf(
    MemberHubSection.Identity,
    MemberHubSection.Activity,
    MemberHubSection.Collections,
)

private const val OFFLINE_SECTION_MESSAGE = "Offline. Reconnect before loading member sections."
private const val CHALLENGE_SECTION_MESSAGE = "Manual verification required on Literotica before member content can load."
private const val UNVERIFIED_SECTION_MESSAGE = "Confirm your session to load member content."

/** Labels the data source honestly: native app reads versus website/browser handoff. */
internal fun sectionSourceLabel(section: MemberHubSection): String = when (section) {
    MemberHubSection.Identity -> "Native · app session"
    MemberHubSection.Activity -> "Native · published stories"
    MemberHubSection.Collections -> "Native · website lists (read-only)"
    MemberHubSection.Following -> "Website · opens in browser"
    MemberHubSection.WebTools -> "Website · opens in browser"
}

/**
 * True only for a native section when the account is signed in and verified and no
 * offline or manual-challenge block is active. Browser/website sections never return
 * true because they make no native request.
 */
internal fun sectionCanRequest(
    section: MemberHubSection,
    signedIn: Boolean,
    verified: Boolean,
    offline: Boolean = false,
    challenge: Boolean = false,
): Boolean = signedIn &&
    verified &&
    !offline &&
    !challenge &&
    section in NATIVE_HUB_SECTIONS

/** Retrying one section only affects that section; browser-only sections have nothing to retry. */
internal fun retrySection(section: MemberHubSection): List<MemberHubSection> =
    if (section in NATIVE_HUB_SECTIONS) listOf(section) else emptyList()

internal fun buildMemberHubModel(
    signedIn: Boolean,
    verified: Boolean,
    sessionStatus: MemberSessionStatus,
    activityLoading: Boolean,
    activityError: String?,
    activityCount: Int,
    listsLoading: Boolean,
    listsError: String?,
    listsCount: Int,
    offline: Boolean = false,
    challenge: Boolean = false,
): MemberHubModel {
    if (!signedIn) {
        return MemberHubModel(
            sections = MemberHubSection.entries.associateWith { section ->
                MemberSectionState(
                    section = section,
                    state = MemberSectionLoadState.SignedOut,
                    sourceLabel = sectionSourceLabel(section),
                )
            },
            identityVerified = false,
        )
    }

    val verifying = sessionStatus == MemberSessionStatus.Restoring ||
        sessionStatus == MemberSessionStatus.Verifying
    val challengeBlocked = challenge || sessionStatus == MemberSessionStatus.ChallengeRequired

    fun paused(section: MemberHubSection, message: String): MemberSectionState =
        MemberSectionState(
            section = section,
            state = MemberSectionLoadState.Paused,
            sourceLabel = sectionSourceLabel(section),
            errorMessage = message,
            canRetry = false,
            count = null,
        )

    fun gatedState(section: MemberHubSection): MemberSectionState? {
        if (offline && section != MemberHubSection.Identity) {
            return paused(section, OFFLINE_SECTION_MESSAGE)
        }
        if (!verified) {
            return when {
                offline -> paused(section, OFFLINE_SECTION_MESSAGE)
                challengeBlocked -> paused(section, CHALLENGE_SECTION_MESSAGE)
                verifying -> MemberSectionState(
                    section = section,
                    state = MemberSectionLoadState.Loading,
                    sourceLabel = sectionSourceLabel(section),
                    canRetry = false,
                    count = null,
                )
                else -> MemberSectionState(
                    section = section,
                    state = MemberSectionLoadState.Unverified,
                    sourceLabel = sectionSourceLabel(section),
                    errorMessage = UNVERIFIED_SECTION_MESSAGE,
                    canRetry = false,
                    count = null,
                )
            }
        }
        if (challengeBlocked && (section == MemberHubSection.Activity || section == MemberHubSection.Collections)) {
            return paused(section, CHALLENGE_SECTION_MESSAGE)
        }
        return null
    }

    fun loadedSection(
        section: MemberHubSection,
        loading: Boolean,
        error: String?,
        count: Int,
    ): MemberSectionState {
        gatedState(section)?.let { return it }
        val label = sectionSourceLabel(section)
        val trimmedError = error?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            loading -> MemberSectionState(
                section = section,
                state = MemberSectionLoadState.Loading,
                sourceLabel = label,
                canRetry = false,
                count = null,
            )
            trimmedError != null -> MemberSectionState(
                section = section,
                state = MemberSectionLoadState.Failed,
                sourceLabel = label,
                errorMessage = trimmedError,
                canRetry = sectionCanRequest(section, signedIn = true, verified = true),
                count = null,
            )
            else -> {
                val knownCount = count.coerceAtLeast(0)
                MemberSectionState(
                    section = section,
                    state = if (knownCount > 0) MemberSectionLoadState.Ready else MemberSectionLoadState.Empty,
                    sourceLabel = label,
                    canRetry = false,
                    count = knownCount,
                )
            }
        }
    }

    fun websiteSection(section: MemberHubSection): MemberSectionState =
        gatedState(section) ?: MemberSectionState(
            section = section,
            state = MemberSectionLoadState.Ready,
            sourceLabel = sectionSourceLabel(section),
            canRetry = false,
            count = null,
        )

    val sections = mapOf(
        MemberHubSection.Identity to (gatedState(MemberHubSection.Identity) ?: MemberSectionState(
            section = MemberHubSection.Identity,
            state = MemberSectionLoadState.Ready,
            sourceLabel = sectionSourceLabel(MemberHubSection.Identity),
            canRetry = false,
            count = null,
        )),
        MemberHubSection.Activity to loadedSection(
            MemberHubSection.Activity,
            activityLoading,
            activityError,
            activityCount,
        ),
        MemberHubSection.Collections to loadedSection(
            MemberHubSection.Collections,
            listsLoading,
            listsError,
            listsCount,
        ),
        MemberHubSection.Following to websiteSection(MemberHubSection.Following),
        MemberHubSection.WebTools to websiteSection(MemberHubSection.WebTools),
    )

    return MemberHubModel(sections = sections, identityVerified = verified)
}
