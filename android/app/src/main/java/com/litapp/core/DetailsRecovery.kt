package com.litapp.core

/** The user-initiated operation a Details retry must preserve. */
enum class DetailsRecoveryAction { CheckAvailability, Download }

/**
 * Chooses the recovery action without letting an older failed download job steal a
 * remembered availability-check intent for the same work.
 */
internal fun chooseDetailsRecoveryAction(
    rememberedAction: DetailsRecoveryAction,
    rememberedWorkId: String?,
    currentWorkId: String,
    hasFailedJob: Boolean,
): DetailsRecoveryAction = when {
    rememberedAction == DetailsRecoveryAction.CheckAvailability &&
        (rememberedWorkId == null || rememberedWorkId == currentWorkId) ->
        DetailsRecoveryAction.CheckAvailability
    hasFailedJob -> DetailsRecoveryAction.Download
    rememberedAction == DetailsRecoveryAction.CheckAvailability -> DetailsRecoveryAction.CheckAvailability
    else -> DetailsRecoveryAction.Download
}
