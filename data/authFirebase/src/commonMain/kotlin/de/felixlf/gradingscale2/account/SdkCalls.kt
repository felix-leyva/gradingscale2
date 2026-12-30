package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One SDK conversation at a time. Sign-out does not wait for it. */
internal class SdkCalls(
    private val gateway: AccountGateway,
    private val state: SdkAccountState,
) {
    private val calls = Mutex()

    /** [since] is read before queueing, so a sign-out also reaches a call which is still waiting. */
    suspend fun <T> queued(block: suspend (since: Int) -> T): T {
        val since = state.generation
        state.awaitRestore()
        return calls.withLock { block(since) }
    }

    /** A call for the signed-in user; its answer is dropped if the user changed meanwhile. */
    suspend fun <T> asSignedIn(
        since: Int,
        call: suspend (uid: String) -> Either<SdkFailure, T>,
    ): Either<AccountError, T> = asSignedIn(since, onFailure = { uid, failure -> signedInError(since, uid, failure) }, { it }, call)

    /** As above, for a call with errors of its own. */
    suspend fun <E, T> asSignedIn(
        since: Int,
        onFailure: suspend (uid: String, SdkFailure) -> E,
        onLostUser: (AccountError) -> E,
        call: suspend (uid: String) -> Either<SdkFailure, T>,
    ): Either<E, T> {
        val uid = state.currentUser?.uid ?: return onLostUser(state.missingUserError()).left()
        return call(uid).fold(
            ifLeft = { onFailure(uid, it).left() },
            ifRight = { if (state.isSameUser(since, uid)) it.right() else onLostUser(AccountError.NotSignedIn).left() },
        )
    }

    private suspend fun signedInError(since: Int, uid: String, failure: SdkFailure): AccountError = when {
        failure.code == SdkFailureCodes.NO_USER -> state.missingUserError()
        !SdkFailureCodes.endsSession(failure) -> SdkFailureCodes.errorOf(failure)
        state.expire(since, uid, isGone = isGoneAfter(failure)) -> AccountError.SessionExpired
        else -> AccountError.NotSignedIn
    }

    /**
     * Whether the account is gone, asked in the last moment in which the SDK still has the user. The [failure] of a token
     * renewal does not say it: Android answers `INVALID_REFRESH_TOKEN` for a deleted account, which can also mean "revoked".
     * Only if the SDK has dropped the user already, as iOS does, [failure] itself is the server's word.
     */
    private suspend fun isGoneAfter(failure: SdkFailure): Boolean =
        when (gateway.reload().leftOrNull()?.code) {
            SdkFailureCodes.USER_NOT_FOUND -> true
            SdkFailureCodes.NO_USER -> failure.code == SdkFailureCodes.USER_NOT_FOUND
            else -> false
        }
}
