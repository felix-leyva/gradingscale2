package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow

/** Says yes to everything and notes in [calls] what reached it. */
internal class RecordingAccountService(session: AccountSession) : AccountService {
    val calls = mutableListOf<String>()
    override val session = MutableStateFlow(session)
    override val canSignInWithGoogle = true

    private val account = Account("uid", "any@example.org", AccountProvider.Password, isEmailConfirmed = true)

    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> =
        account.right().also { calls += "createAccount $email" }

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> =
        account.right().also { calls += "signIn $email" }

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = Unit.right().also { calls += "sendConfirmationEmail" }

    override suspend fun reload(): Either<AccountError, Account> = account.right().also { calls += "reload" }

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> =
        Unit.right().also { calls += "sendPasswordReset $email" }

    override suspend fun signOut(): Either<AccountError, Unit> = Unit.right().also { calls += "signOut" }

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> =
        AccountIdToken(account.uid, "token").right().also { calls += "idToken" }

    override suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> =
        Unit.right().also { calls += "confirmSignIn" }

    override suspend fun deleteAccount(uid: String): Either<DeleteAccountError, Unit> =
        Unit.right().also { calls += "deleteAccount $uid" }

    override suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        noMethods.also { calls += "addPassword $uid" }

    override suspend fun addGoogle(uid: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        noMethods.also { calls += "addGoogle $uid" }

    override suspend fun removeSignInMethod(
        uid: String,
        provider: AccountProvider,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> = noMethods.also { calls += "removeSignInMethod $uid" }

    private companion object {
        val noMethods = persistentListOf<SignInMethod>().right()
    }
}
