package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The ID token of the stored sign-in, renewed when it is old or refused. Every call must have its turn in the queue of
 * the service. The clock is the wall clock because a monotonic one may stop while the computer sleeps.
 */
internal class RestTokens(
    private val api: AuthRestApi,
    private val state: AccountState,
    private val clock: Clock,
) {
    suspend fun current(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = current(forceRefresh, saysNoUser = false)

    /** [saysNoUser]: the server has just said it for the ID token; the renewal may then only call the token invalid. */
    private suspend fun current(forceRefresh: Boolean, saysNoUser: Boolean): Either<AccountError, AccountIdToken> {
        val before = state.snapshot
        val account = before.account
        val refreshToken = account?.refreshToken ?: return state.missingTokenError.left()
        val usable = before.idToken?.takeUnless { forceRefresh || it.expiresAt - clock.now() <= REFRESH_MARGIN }
        return usable?.idToken?.right() ?: refresh(before, account.uid, refreshToken, saysNoUser)
    }

    suspend fun <T> withIdToken(call: suspend (String) -> Either<AuthRestFailure, T>): Either<AccountError, T> =
        send(call).mapLeft { it.error }

    /** An ID token the server no longer takes is renewed once; only the renewal can end the session. */
    suspend fun <T> send(call: suspend (String) -> Either<AuthRestFailure, T>): Either<AuthRestFailure, T> =
        current(forceRefresh = false).fold(
            ifLeft = { noToken(it).left() },
            ifRight = { token ->
                val first = call(token.value)
                val code = first.leftOrNull()?.code
                if (code !in STALE_ID_TOKEN_CODES) {
                    first
                } else {
                    current(forceRefresh = true, saysNoUser = code == AuthRestErrors.NO_USER).fold({ noToken(it).left() }, { call(it.value) })
                }
            },
        )

    fun cached(uid: String, idToken: String, expiresIn: String) = AccountState.CachedToken(
        idToken = AccountIdToken(uid, idToken),
        expiresAt = clock.now() + (expiresIn.toLongOrNull() ?: 0).seconds,
    )

    private fun noToken(error: AccountError) = AuthRestFailure(code = "NO_TOKEN", error = error)

    private suspend fun refresh(
        before: AccountState.Snapshot,
        uid: String,
        refreshToken: String,
        saysNoUser: Boolean,
    ): Either<AccountError, AccountIdToken> = api.refresh(refreshToken).fold(
        ifLeft = {
            // A disabled account exists, whatever was said before.
            val isGone = it.code == AuthRestErrors.NO_USER || saysNoUser && it.error != AccountError.UserDisabled
            if (it.code in AuthRestErrors.REJECTED_REFRESH_CODES) state.expire(before, isGone) else it.error.left()
        },
        ifRight = { state.renew(before, it.refreshToken, cached(uid, it.idToken, it.expiresIn)) },
    )

    private companion object {
        val REFRESH_MARGIN = 5.minutes
        val STALE_ID_TOKEN_CODES = setOf("INVALID_ID_TOKEN", "TOKEN_EXPIRED", AuthRestErrors.NO_USER)
    }
}
