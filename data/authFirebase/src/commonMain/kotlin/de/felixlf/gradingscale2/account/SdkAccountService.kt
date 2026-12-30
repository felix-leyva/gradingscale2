package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.LoginState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Email/password and Google account over a Firebase SDK, for Android, iOS and web. */
internal class SdkAccountService(
    private val gateway: AccountGateway,
    marker: SignedInAccountDao,
    scope: CoroutineScope,
) : AccountService {
    private val state = SdkAccountState(gateway, marker, scope)
    private val calls = SdkCalls(gateway, state)
    private val deletion = SdkAccountDeletion(gateway, state, calls)
    private val login = SdkLoginState(gateway, state)
    private val methods = SdkSignInMethods(gateway, state, calls)

    init {
        // For an account from before, and for a sign-in which ends after its call did, as one in a browser tab can.
        // Outside [calls]: a click on Google's button must not wait behind it on web.
        scope.launch {
            gateway.changes.collect {
                state.awaitRestore()
                removeProfile()
            }
        }
    }

    override val session = state.session
    override val canSignInWithGoogle = gateway.canSignInWithGoogle
    override val canAddGoogle = gateway.canSignInWithGoogle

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
        calls.queued { since -> calls.asSignedIn(since) { gateway.sendConfirmationEmail() } }

    override suspend fun reload(): Either<AccountError, Account> = calls.queued { since ->
        either {
            calls.asSignedIn(since) { gateway.reload() }.bind()
            calls.asSignedIn(since) { gateway.idToken(forceRefresh = true) }.bind()
            val account = state.reloaded(since).bind()
            removeProfile()
            account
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

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = calls.queued { since ->
        calls.asSignedIn(since) { uid -> gateway.idToken(forceRefresh).map { AccountIdToken(uid, it) } }
    }

    override suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> = deletion.confirm(proof)

    override suspend fun deleteAccount(uid: String): Either<DeleteAccountError, Unit> = deletion.delete(uid)

    override suspend fun signInMethods(): Either<AccountError, ImmutableList<SignInMethod>> = methods.read()

    override suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        if (password.isEmpty()) ChangeSignInError.Failed(AccountError.WeakPassword).left() else methods.addPassword(uid, password)

    override suspend fun addGoogle(uid: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        if (canAddGoogle) methods.addGoogle(uid, afterwards = ::removeProfile) else super.addGoogle(uid)

    override suspend fun removeSignInMethod(
        uid: String,
        provider: AccountProvider,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> = methods.remove(uid, provider)

    override suspend fun loginState(uid: String): LoginState = calls.queued { login.stateOf(uid) }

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
    ): Either<E, Account> = calls.queued { since ->
        // The SDK finishes a sign-in even if the caller leaves; stay until a later sign-out has undone it
        withContext(NonCancellable) {
            call().mapLeft(errorOf).flatMap { state.signedIn(since).mapLeft(overtakenErrorOf) }.onRight { removeProfile() }
        }
    }

    /**
     * An account keeps only its email (#279), but Google can send a name and a picture along. Best effort: if this
     * fails, the next start, sign-in or reload tries again.
     */
    private suspend fun removeProfile() {
        if (state.currentUser?.hasProfile == true) gateway.removeProfile()
    }
}
