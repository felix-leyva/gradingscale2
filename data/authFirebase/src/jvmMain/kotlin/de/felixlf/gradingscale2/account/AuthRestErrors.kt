package de.felixlf.gradingscale2.account

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import kotlinx.serialization.json.Json
import java.io.IOException

/** Never keeps or logs a server message or an exception message: both can quote what was sent. */
internal object AuthRestErrors {
    private val json = Json { ignoreUnknownKeys = true }
    private val serverCode = Regex("^[A-Z0-9_]+$")

    /** The only code which proves that the account is gone: the others also come for a sign-in that was revoked. */
    const val NO_USER = "USER_NOT_FOUND"

    /** The only refresh answers which prove that the stored refresh token is useless. */
    val REJECTED_REFRESH_CODES = setOf("TOKEN_EXPIRED", "USER_DISABLED", NO_USER, "INVALID_REFRESH_TOKEN")

    /** A 429 or 5xx says nothing about the account, whatever its body claims. */
    fun rejected(status: Int, body: String): AuthRestFailure {
        val isAboutTheRequest = status in 400..499 && status != 429
        val code = codeOf(body)?.takeIf { isAboutTheRequest } ?: "HTTP_$status"
        return AuthRestFailure(code, errorFor(code))
    }

    fun failed(cause: Throwable): AuthRestFailure = if (cause is IOException) {
        AuthRestFailure("OFFLINE", AccountError.Offline)
    } else {
        unexpected(cause::class.simpleName ?: "UNKNOWN")
    }

    fun unexpected(code: String): AuthRestFailure = AuthRestFailure(code, AccountError.Unexpected(code))

    /** For an answer which does not say that the account is gone. */
    fun deleteErrorOf(failure: AuthRestFailure): DeleteAccountError = when {
        failure.code == "CREDENTIAL_TOO_OLD_LOGIN_AGAIN" -> DeleteAccountError.NeedsFreshSignIn

        failure.error == AccountError.UserDisabled || failure.error == AccountError.TooManyAttempts ->
            DeleteAccountError.Refused(failure.error)

        else -> DeleteAccountError.Unclear(failure.error)
    }

    /** The message is the code, sometimes followed by ` : text`. */
    private fun codeOf(body: String): String? =
        Either.catch { json.decodeFromString(ErrorResponse.serializer(), body).error.message }
            .getOrNull()
            ?.substringBefore(':')
            ?.trim()
            ?.takeIf(serverCode::matches)

    private fun errorFor(code: String): AccountError = when (code) {
        "INVALID_LOGIN_CREDENTIALS", "EMAIL_NOT_FOUND", "INVALID_PASSWORD" -> AccountError.WrongCredentials
        "EMAIL_EXISTS" -> AccountError.EmailInUse
        "INVALID_EMAIL" -> AccountError.InvalidEmail
        "WEAK_PASSWORD", "PASSWORD_DOES_NOT_MEET_REQUIREMENTS" -> AccountError.WeakPassword
        "USER_DISABLED" -> AccountError.UserDisabled
        "TOO_MANY_ATTEMPTS_TRY_LATER", "RESET_PASSWORD_EXCEED_LIMIT", "HTTP_429" -> AccountError.TooManyAttempts
        else -> AccountError.Unexpected(code)
    }
}
