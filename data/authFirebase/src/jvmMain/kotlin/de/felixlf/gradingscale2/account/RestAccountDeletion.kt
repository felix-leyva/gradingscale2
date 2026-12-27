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

    /**
     * The token which the sign-in page handed back after Google. [before] is older than the wait for the browser. Any
     * account may have been chosen there, so only one with the same uid confirms, and nothing else is stored.
     */
    suspend fun confirmWithToken(before: AccountState.Snapshot, refreshToken: String): Either<ConfirmSignInError, Unit> = either {
        val now = state.snapshot
        val uid = now.account?.takeIf { it.refreshToken != null && it.uid == before.account?.uid }?.uid
        ensure(uid != null && now.generation == before.generation) { ConfirmSignInError.Failed(state.missingTokenError) }
        val tokens = api.refresh(refreshToken).getOrElse { raise(chosenAccountError(it)) }
        val chosen = api.lookup(tokens.idToken).getOrElse { raise(chosenAccountError(it)) }
        if (chosen.localId != uid) raise(otherAccountError())
        state.renew(before, tokens.refreshToken, cached(uid, tokens.idToken, tokens.expiresIn))
            .mapLeft(ConfirmSignInError::Failed)
            .bind()
    }

    /** The page removes an account which its sign-in has just created, so its token is refused: that is another one too. */
    private suspend fun chosenAccountError(failure: AuthRestFailure): ConfirmSignInError =
        if (failure.code in AuthRestErrors.REJECTED_REFRESH_CODES) otherAccountError() else ConfirmSignInError.Failed(failure.error)

    /** The own account may be the one that is gone, and then Google made a new one: only the own token tells. */
    private suspend fun otherAccountError(): ConfirmSignInError =
        renewToken().leftOrNull()?.let(ConfirmSignInError::Failed) ?: ConfirmSignInError.OtherAccount

    /**
     * These answers are about the address; whether the session has ended too, only its own token tells. If it cannot be
     * renewed, for example offline, nothing is known, so that error is the answer.
     */
    private suspend fun ownSessionError(failure: AuthRestFailure): AccountError? =
        if (failure.code in MAYBE_MISSING_ACCOUNT_CODES) renewToken().leftOrNull() else null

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
        return if (isStale) renewAndDelete(before, uid, refreshToken) else answer.goneIfUnknownUser()
    }

    private suspend fun renewAndDelete(
        before: AccountState.Snapshot,
        uid: String,
        refreshToken: String,
    ): Either<DeleteAccountError, Unit> = api.refresh(refreshToken).fold(
        ifLeft = { renewalRejected(before, it) },
        ifRight = { renewed ->
            state.renew(before, renewed.refreshToken, cached(uid, renewed.idToken, renewed.expiresIn))
                .mapLeft(DeleteAccountError::Refused)
                .flatMap { api.delete(it.value).goneIfUnknownUser() }
        },
    )

    /** A changed password revokes the sign-in too, so only "no such user" proves that the account is gone. */
    private suspend fun renewalRejected(before: AccountState.Snapshot, failure: AuthRestFailure): Either<DeleteAccountError, Unit> {
        if (failure.code == NO_USER_CODE || failure.code !in AuthRestErrors.REJECTED_REFRESH_CODES) {
            return failure.left().goneIfUnknownUser()
        }
        val expired = state.expire(before)
        return if (failure.error == AccountError.UserDisabled) {
            DeleteAccountError.Refused(failure.error).left()
        } else {
            expired.mapLeft(DeleteAccountError::Unclear)
        }
    }

    private fun Either<AuthRestFailure, Unit>.goneIfUnknownUser(): Either<DeleteAccountError, Unit> =
        if (leftOrNull()?.code == NO_USER_CODE) Unit.right() else mapLeft(AuthRestErrors::deleteErrorOf)

    private companion object {
        const val NO_USER_CODE = "USER_NOT_FOUND"
        val STALE_ID_TOKEN_CODES = setOf("INVALID_ID_TOKEN", "TOKEN_EXPIRED")

        /** With enumeration protection the server says INVALID_LOGIN_CREDENTIALS also for an account that is gone. */
        val MAYBE_MISSING_ACCOUNT_CODES = setOf("EMAIL_NOT_FOUND", "USER_NOT_FOUND", "USER_DISABLED", "INVALID_LOGIN_CREDENTIALS")
    }
}
