package de.felixlf.gradingscale2.entities.features.account.common

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

internal val passwordMethod = SignInMethod(AccountProvider.Password, "teacher@example.com")
internal val googleMethod = SignInMethod(AccountProvider.Google, "teacher@example.com")

/** Answers are scripted; [calls] records what was asked. A [gate] holds every call until it completes. */
internal class FakeAccountService(
    initial: AccountSession = AccountSession.SignedOut,
    override val canSignInWithGoogle: Boolean = false,
    override val canAddGoogle: Boolean = false,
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

    /** What the account has; a successful change updates it, like the server's answer does. */
    var methods: ImmutableList<SignInMethod> = persistentListOf(passwordMethod)
    var methodsError: AccountError? = null
    var changeError: ChangeSignInError? = null
    var confirmResult: Either<ConfirmSignInError, Unit> = Unit.right()

    /** Android answers a removal with the old list if it cannot reload. */
    var isRemovalAnsweredWithOldList = false

    override suspend fun signInMethods() = answer("methods") { methodsError?.left() ?: methods.right() }

    /** The uid each change was sent for. */
    val changedUids = mutableListOf<String>()

    override suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> {
        changedUids += uid
        passwords += password
        return answer("addPassword") { change(methods.toPersistentList().add(passwordMethod)) }
    }

    override suspend fun addGoogle(uid: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> {
        changedUids += uid
        return answer("addGoogle") { change(methods.toPersistentList().add(googleMethod)) }
    }

    override suspend fun removeSignInMethod(
        uid: String,
        provider: AccountProvider,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> {
        changedUids += uid
        return answer("remove $provider") {
            val before = methods
            val changed = change(methods.filterNot { it.provider == provider }.toPersistentList())
            if (isRemovalAnsweredWithOldList) changed.map { before } else changed
        }
    }

    override suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> {
        if (proof is SignInProof.Password) passwords += proof.value
        return answer(if (proof is SignInProof.Password) "confirmPassword" else "confirmGoogle") { confirmResult }
    }

    private fun change(changed: ImmutableList<SignInMethod>): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        changeError?.left() ?: changed.also { methods = it }.right()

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
