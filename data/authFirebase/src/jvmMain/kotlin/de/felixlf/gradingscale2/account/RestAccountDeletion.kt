package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Confirming the sign-in and deleting the account on desktop. Every call must have its turn in the queue of the service. */
internal class RestAccountDeletion(
    private val api: AuthRestApi,
    private val state: AccountState,
    private val cached: (uid: String, idToken: String, expiresIn: String) -> AccountState.CachedToken,
    /** Ends the session if the server rejects its refresh token. */
    private val renewToken: suspend () -> Either<AccountError, AccountIdToken>,
) {
    suspend fun confirm(password: String): Either<ConfirmSignInError, Unit> = either {
        ensure(password.isNotEmpty()) { ConfirmSignInError.Failed(AccountError.WrongCredentials) }
        val before = state.snapshot
        val account = before.account?.takeIf { it.refreshToken != null } ?: raise(ConfirmSignInError.Failed(state.missingTokenError))
        val response = api.signInWithPassword(account.email.orEmpty(), password)
            .getOrElse { raise(ConfirmSignInError.Failed(ownSessionError(it) ?: it.error)) }
        ensure(response.localId == account.uid) { ConfirmSignInError.OtherAccount }
        state.renew(before, response.refreshToken, cached(account.uid, response.idToken, response.expiresIn))
            .mapLeft(ConfirmSignInError::Failed)
            .bind()
    }

    /** These answers are about the address; whether the session has ended too, only its own token tells. */
    private suspend fun ownSessionError(failure: AuthRestFailure): AccountError? =
        if (failure.code in MISSING_ACCOUNT_CODES) renewToken().leftOrNull()?.takeIf { it == AccountError.SessionExpired } else null

    /** Not cancellable: the server deletes the account even if the caller leaves, and the session has to follow. */
    suspend fun delete(uid: String): Either<DeleteAccountError, Unit> = withContext(NonCancellable) {
        val before = state.snapshot
        val refreshToken = before.account?.refreshToken
        when {
            refreshToken == null -> DeleteAccountError.Refused(state.missingTokenError).left()
            before.account.uid != uid -> DeleteAccountError.Refused(AccountError.NotSignedIn).left()
            else -> deleteOnServer(before, uid, refreshToken).onRight { state.forget(before) }
        }
    }

    /** Not over the token renewal of the service, which would end the session of a deleted account as expired. */
    private suspend fun deleteOnServer(
        before: AccountState.Snapshot,
        uid: String,
        refreshToken: String,
    ): Either<DeleteAccountError, Unit> {
        val answer = before.idToken?.let { api.delete(it.idToken.value) }
        val isStale = answer == null || answer.leftOrNull()?.code in STALE_ID_TOKEN_CODES
        return if (isStale) renewAndDelete(before, uid, refreshToken) else answer.goneIf(NO_USER_CODES)
    }

    private suspend fun renewAndDelete(
        before: AccountState.Snapshot,
        uid: String,
        refreshToken: String,
    ): Either<DeleteAccountError, Unit> = api.refresh(refreshToken).fold(
        ifLeft = { it.left().goneIf(AuthRestErrors.REJECTED_REFRESH_CODES - "USER_DISABLED") },
        ifRight = { renewed ->
            state.renew(before, renewed.refreshToken, cached(uid, renewed.idToken, renewed.expiresIn))
                .mapLeft(DeleteAccountError::Refused)
                .flatMap { api.delete(it.value).goneIf(NO_USER_CODES) }
        },
    )

    private fun Either<AuthRestFailure, Unit>.goneIf(codes: Set<String>): Either<DeleteAccountError, Unit> =
        if (leftOrNull()?.code in codes) Unit.right() else mapLeft(AuthRestErrors::deleteErrorOf)

    private companion object {
        val NO_USER_CODES = setOf("USER_NOT_FOUND")
        val STALE_ID_TOKEN_CODES = setOf("INVALID_ID_TOKEN", "TOKEN_EXPIRED")
        val MISSING_ACCOUNT_CODES = setOf("EMAIL_NOT_FOUND", "USER_NOT_FOUND", "USER_DISABLED")
    }
}
