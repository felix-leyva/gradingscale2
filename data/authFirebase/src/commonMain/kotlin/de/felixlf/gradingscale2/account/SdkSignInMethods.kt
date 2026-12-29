package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** The ways to sign in to the current user of a Firebase SDK. */
internal class SdkSignInMethods(
    private val gateway: AccountGateway,
    private val state: SdkAccountState,
    private val calls: SdkCalls,
) {
    suspend fun read(): Either<AccountError, ImmutableList<SignInMethod>> = calls.queued { since ->
        calls.asSignedIn(since) { gateway.reload() }.flatMap { state.reloaded(since) }.map { current() }
    }

    suspend fun addPassword(password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> = calls.queued { since ->
        send(since) {
            val email = state.currentUser?.email ?: return@send SdkFailure("no-email").left()
            gateway.addPassword(email, password)
        }
    }

    /** Nothing here may suspend before the call: the browser opens a pop-up only during the click. */
    suspend fun addGoogle(): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        calls.queued { since -> send(since, gateway::addGoogle) }

    /** Asks the server first: another device may have removed the other way meanwhile. */
    suspend fun remove(provider: AccountProvider): Either<ChangeSignInError, ImmutableList<SignInMethod>> = calls.queued { since ->
        either {
            calls.asSignedIn(since) { gateway.reload() }.mapLeft(ChangeSignInError::Failed).bind()
            val methods = current()
            val isThere = methods.any { it.provider == provider }
            ensure(!isThere || methods.size > 1) { ChangeSignInError.LastMethod }
            send(since) { if (isThere) gateway.removeSignInMethod(provider) else Unit.right() }.bind()
        }
    }

    /** Not cancellable: the server changes the account even if the caller leaves, and the session has to follow. */
    private suspend fun send(
        since: Int,
        call: suspend () -> Either<SdkFailure, Unit>,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> = withContext(NonCancellable) {
        calls.asSignedIn(
            since = since,
            onFailure = { _, failure -> errorOf(since, failure) },
            onLostUser = ChangeSignInError::Failed,
            call = { call().fold({ if (SdkFailureCodes.isAlreadyChanged(it)) Unit.right() else it.left() }, { it.right() }) },
        ).flatMap { state.reloaded(since).mapLeft(ChangeSignInError::Failed) }.map { current() }
    }

    /**
     * "No such user" or "disabled" can be about the Google account that was chosen, so only a refused own token ends
     * the session.
     */
    private suspend fun errorOf(since: Int, failure: SdkFailure): ChangeSignInError {
        val mayBeOwnAccount = failure.code == SdkFailureCodes.NO_USER || SdkFailureCodes.mayConcernOwnAccount(failure)
        val ownError = if (mayBeOwnAccount) calls.asSignedIn(since) { gateway.idToken(forceRefresh = true) }.leftOrNull() else null
        return ownError?.let(ChangeSignInError::Failed) ?: SdkFailureCodes.changeErrorOf(failure)
    }

    private fun current(): ImmutableList<SignInMethod> = state.currentUser?.methods.orEmpty().toImmutableList()
}
