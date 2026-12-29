package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * The ways to sign in on desktop, where only the password can be added: the sign-in page cannot connect Google. Every
 * call must have its turn in the queue of the service.
 */
internal class RestSignInMethods(
    private val api: AuthRestApi,
    private val state: AccountState,
    private val tokens: RestTokens,
) {
    suspend fun read(): Either<AccountError, ImmutableList<SignInMethod>> = either {
        val before = state.snapshot
        val user = tokens.withIdToken(api::lookup).bind()
        remember(before, user, user.provider).bind()
        user.signInMethods.toImmutableList()
    }

    /** Not cancellable, like [remove]: the server changes the account even if the caller leaves. */
    suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        change(uid) { before, user ->
            val methods = user.signInMethods
            ensure(user.emailVerified) { ChangeSignInError.EmailNotConfirmed }
            if (methods.any { it.provider == AccountProvider.Password }) return@change methods
            val email = user.email ?: raise(ChangeSignInError.Failed(AccountError.Unexpected("no-email")))
            keep(before, tokens.send { api.addPassword(it, email, password) }.mapLeft(::changeErrorOf).bind())
            methods + SignInMethod(AccountProvider.Password, email)
        }

    suspend fun remove(uid: String, provider: AccountProvider): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        change(uid) { before, user ->
            val methods = user.signInMethods
            if (methods.none { it.provider == provider }) return@change methods
            ensure(methods.size > 1) { ChangeSignInError.LastMethod }
            keep(before, tokens.send { api.removeProvider(it, provider.providerId) }.mapLeft(::changeErrorOf).bind())
            methods.filterNot { it.provider == provider }
        }

    /** [block] starts from what the server has now and answers with what it has afterwards. */
    private suspend fun change(
        uid: String,
        block: suspend Raise<ChangeSignInError>.(AccountState.Snapshot, LookupResponse.User) -> List<SignInMethod>,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> = withContext(NonCancellable) {
        either {
            val before = state.snapshot
            ensure(before.account?.uid == uid) { ChangeSignInError.Failed(AccountError.NotSignedIn) }
            val user = tokens.withIdToken(api::lookup).mapLeft(ChangeSignInError::Failed).bind()
            val methods = block(before, user)
            val provider = accountProviderOf(methods.map { it.provider.providerId })
            remember(before, user, provider).mapLeft(ChangeSignInError::Failed).bind()
            methods.toImmutableList()
        }
    }

    /** What a lookup says about the account, so that it is right after a restart too. */
    private suspend fun remember(
        before: AccountState.Snapshot,
        user: LookupResponse.User,
        provider: AccountProvider,
    ): Either<AccountError, Account> = state.relink(before, provider)
        .flatMap { state.confirm(before, user.email, user.emailVerified) }

    private suspend fun Raise<ChangeSignInError>.keep(before: AccountState.Snapshot, answer: UpdateResponse) {
        val uid = before.account?.uid ?: return
        val refreshToken = answer.refreshToken ?: return
        val idToken = answer.idToken ?: return
        state.renew(before, refreshToken, tokens.cached(uid, idToken, answer.expiresIn.orEmpty()))
            .mapLeft(ChangeSignInError::Failed)
            .bind()
    }

    private fun changeErrorOf(failure: AuthRestFailure): ChangeSignInError = when (failure.code) {
        "CREDENTIAL_TOO_OLD_LOGIN_AGAIN" -> ChangeSignInError.NeedsFreshSignIn
        "EMAIL_EXISTS" -> ChangeSignInError.UsedByAnotherAccount
        else -> ChangeSignInError.Failed(failure.error)
    }
}
