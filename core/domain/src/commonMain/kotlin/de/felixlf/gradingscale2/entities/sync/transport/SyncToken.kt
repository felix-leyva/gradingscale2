package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.network.AccountService

/**
 * The only way a transport gets a token (§13.1): from the teacher's account, never an anonymous one, and only for
 * [uid], so that nobody's rows are sent into another account.
 */
suspend fun AccountService.syncToken(uid: String, forceRefresh: Boolean = false): Either<TransportError, AccountIdToken> = either {
    val token = idToken(forceRefresh).mapLeft(::transportError).bind()
    ensure(token.uid == uid) { TransportError.OtherAccount }
    token
}

private fun transportError(error: AccountError): TransportError = when (error) {
    AccountError.Offline, AccountError.TooManyAttempts, is AccountError.Unexpected -> TransportError.Unreachable
    AccountError.NotSignedIn,
    AccountError.SessionExpired,
    AccountError.UserDisabled,
    AccountError.WrongCredentials,
    AccountError.EmailInUse,
    AccountError.InvalidEmail,
    AccountError.WeakPassword,
    AccountError.NotATestAccount,
    -> TransportError.SignInNeeded
}
