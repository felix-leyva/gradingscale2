package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Email/password and Google account over a Firebase SDK, for Android, iOS and web. */
internal class SdkAccountService(
    private val gateway: AccountGateway,
    marker: SignedInAccountDao,
    scope: CoroutineScope,
) : AccountService {
    private val state = SdkAccountState(gateway, marker, scope)

    /** One SDK conversation at a time. Sign-out does not wait for it. */
    private val calls = Mutex()

    override val session = state.session
    override val canSignInWithGoogle = gateway.canSignInWithGoogle

    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> =
        authenticate(email, password, emptyPassword = AccountError.WeakPassword, gateway::createUser)

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> =
        authenticate(email, password, emptyPassword = AccountError.WrongCredentials, gateway::signIn)

    override suspend fun signInWithGoogle(): Either<ProviderSignInError, Account> =
        if (canSignInWithGoogle) {
            completeSignIn(SdkFailureCodes::providerErrorOf, ProviderSignInError::Failed, gateway::signInWithGoogle)
        } else {
            super.signInWithGoogle()
        }

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> =
        queued { since -> asSignedIn(since) { gateway.sendConfirmationEmail() } }

    override suspend fun reload(): Either<AccountError, Account> = queued { since ->
        either {
            asSignedIn(since) { gateway.reload() }.bind()
            asSignedIn(since) { gateway.idToken(forceRefresh = true) }.bind()
            state.reloaded(since).bind()
        }
    }

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = either {
        val address = email.trim()
        ensure(address.isNotEmpty()) { AccountError.InvalidEmail }
        gateway.sendPasswordReset(address).onLeft { failure ->
            if (failure.code != "user-not-found") raise(SdkFailureCodes.errorOf(failure))
        }
    }

    override suspend fun signOut(): Either<AccountError, Unit> {
        state.awaitRestore()
        return state.signOut()
    }

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = queued { since ->
        asSignedIn(since) { uid -> gateway.idToken(forceRefresh).map { AccountIdToken(uid, it) } }
    }

    private suspend fun authenticate(
        email: String,
        password: String,
        emptyPassword: AccountError,
        call: suspend (String, String) -> Either<SdkFailure, Unit>,
    ): Either<AccountError, Account> = either {
        val address = email.trim()
        ensure(address.isNotEmpty()) { AccountError.InvalidEmail }
        ensure(password.isNotEmpty()) { emptyPassword }
        completeSignIn(SdkFailureCodes::errorOf, { it }) { call(address, password) }.bind()
    }

    private suspend fun <E> completeSignIn(
        errorOf: (SdkFailure) -> E,
        overtakenErrorOf: (AccountError) -> E,
        call: suspend () -> Either<SdkFailure, Unit>,
    ): Either<E, Account> = queued { since ->
        // The SDK finishes a sign-in even if the caller leaves; stay until a later sign-out has undone it
        withContext(NonCancellable) {
            call().mapLeft(errorOf).flatMap { state.signedIn(since).mapLeft(overtakenErrorOf) }
        }
    }

    /** [since] is read before queueing, so a sign-out also reaches a call which is still waiting. */
    private suspend fun <T> queued(block: suspend (since: Int) -> T): T {
        val since = state.generation
        state.awaitRestore()
        return calls.withLock { block(since) }
    }

    /** A call for the signed-in user; its answer is dropped if the user changed meanwhile. */
    private suspend fun <T> asSignedIn(
        since: Int,
        call: suspend (uid: String) -> Either<SdkFailure, T>,
    ): Either<AccountError, T> {
        val uid = gateway.currentUser?.uid ?: return state.missingUserError().left()
        return call(uid).fold(
            ifLeft = { signedInError(since, uid, it).left() },
            ifRight = { if (state.isSameUser(since, uid)) it.right() else AccountError.NotSignedIn.left() },
        )
    }

    private suspend fun signedInError(since: Int, uid: String, failure: SdkFailure): AccountError = when {
        failure.code == SdkFailureCodes.NO_USER -> state.missingUserError()
        !SdkFailureCodes.endsSession(failure) -> SdkFailureCodes.errorOf(failure)
        state.expire(since, uid) -> AccountError.SessionExpired
        else -> AccountError.NotSignedIn
    }
}
