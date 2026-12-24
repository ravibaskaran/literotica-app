package com.litapp.account

/**
 * In-memory sign-in form state. Passwords never leave this object except for the
 * explicit submit call, and visibility returns to masked after every terminal action.
 */
data class CredentialFormState(
    val username: String = "",
    val password: String = "",
    val obscurePassword: Boolean = true,
) {
    /** Keep the transient password out of logs and debug output. */
    override fun toString(): String =
        "CredentialFormState(username=$username, password=<redacted>, obscurePassword=$obscurePassword)"
}

internal fun CredentialFormState.afterPasswordSubmit(): CredentialFormState =
    copy(password = "", obscurePassword = true)

internal fun CredentialFormState.afterSubmitFailure(): CredentialFormState =
    copy(obscurePassword = true)

internal fun CredentialFormState.afterCancel(): CredentialFormState =
    copy(password = "", obscurePassword = true)

internal fun CredentialFormState.togglePasswordVisibility(): CredentialFormState =
    copy(obscurePassword = !obscurePassword)

/** Password keyboards stay in password mode even while the user explicitly reveals text. */
internal fun passwordKeyboardIsSensitive(obscure: Boolean): Boolean = true
