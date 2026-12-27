package de.felixlf.gradingscale2.entities.features.account.common

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** Answers are scripted; [calls] records what was asked. A [gate] holds every call until it completes. */
internal class FakeAccountService(
    initial: AccountSession = AccountSession.SignedOut,
    override val canSignInWithGoogle: Boolean = false,
) : AccountService {
    override val session = MutableStateFlow(initial)

    val calls = mutableListOf<String>()
    val passwords = mutableListOf<String>()
    var gate: CompletableDeferred<Unit>? = null

    /** What the port publishes while it waits for the browser. */
    override val browserSignIn = MutableStateFlow<BrowserSignIn?>(null)

    override fun openBrowserAgain() {
        calls += "openBrowserAgain"
    }

    override fun cancelBrowserSignIn() {
        calls += "cancelBrowserSignIn"
    }

    var createResult: Either<AccountError, Account> = testAccount(isEmailConfirmed = false).right()
    var signInResult: Either<AccountError, Account> = testAccount().right()
    var googleResult: Either<ProviderSignInError, Account> = testAccount(provider = AccountProvider.Google).right()
    var reloadResult: Either<AccountError, Account> = testAccount().right()
    var mailResult: Either<AccountError, Unit> = Unit.right()
    var resetResult: Either<AccountError, Unit> = Unit.right()
    var signOutResult: Either<AccountError, Unit> = Unit.right()

    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> {
        passwords += password
        return answer("create $email") { createResult.onRight { session.value = signedIn(it) } }
    }

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> {
        passwords += password
        return answer("signIn $email") { signInResult.onRight { session.value = signedIn(it) } }
    }

    override suspend fun signInWithGoogle() = answer("google") { googleResult.onRight { session.value = signedIn(it) } }

    override suspend fun sendConfirmationEmail() = answer("mail") { mailResult }

    override suspend fun reload() = answer("reload") { reloadResult }

    override suspend fun sendPasswordReset(email: String) = answer("reset $email") { resetResult }

    override suspend fun signOut() = answer("signOut") { signOutResult.onRight { session.value = AccountSession.SignedOut } }

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = error("The screens never ask for a token")

    private suspend fun <T> answer(call: String, result: () -> T): T {
        calls += call
        gate?.await()
        return result()
    }

    private fun signedIn(account: Account) = AccountSession.SignedIn(account, survivesRestart = true)
}
