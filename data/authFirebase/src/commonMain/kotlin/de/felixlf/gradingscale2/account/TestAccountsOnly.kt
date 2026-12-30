package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

/**
 * Lets a development build change or delete only the sign-ins of [testAccounts] (#374). In front of both implementations,
 * because a rule inside each of them would be forgotten in one. Checks without suspending: a browser opens its pop-up only
 * straight from the click.
 */
internal class TestAccountsOnly(
    private val accounts: AccountService,
    private val testAccounts: ImmutableSet<String>,
) : AccountService by accounts {
    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> =
        if (isListed(email)) accounts.createAccount(email, password) else AccountError.NotATestAccount.left()

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> =
        if (isListed(email)) accounts.sendPasswordReset(email) else AccountError.NotATestAccount.left()

    override suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> =
        refusal()?.let { ConfirmSignInError.Failed(it).left() } ?: accounts.confirmSignIn(proof)

    override suspend fun deleteAccount(uid: String): Either<DeleteAccountError, Unit> =
        refusalOf(uid)?.let { DeleteAccountError.Refused(it).left() } ?: accounts.deleteAccount(uid)

    override suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        refusalOf(uid)?.let { ChangeSignInError.Failed(it).left() } ?: accounts.addPassword(uid, password)

    override suspend fun addGoogle(uid: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        refusalOf(uid)?.let { ChangeSignInError.Failed(it).left() } ?: accounts.addGoogle(uid)

    override suspend fun removeSignInMethod(
        uid: String,
        provider: AccountProvider,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        refusalOf(uid)?.let { ChangeSignInError.Failed(it).left() } ?: accounts.removeSignInMethod(uid, provider)

    private fun isListed(entry: String) = testAccountName(entry) in testAccounts

    /** Null if [uid] is signed in and may be changed. Another account answers as the services do for one. */
    private fun refusalOf(uid: String): AccountError? {
        val signedIn = signedInAccount()
        return if (signedIn != null && signedIn.uid != uid) AccountError.NotSignedIn else refusal()
    }

    /** Null if the signed-in account may be changed. Without one nothing is passed on, because nobody knows whose it would be. */
    private fun refusal(): AccountError? {
        val account = signedInAccount()
        return when {
            session.value is AccountSession.SignInExpired -> AccountError.SessionExpired
            account == null -> AccountError.NotSignedIn
            isListed(account.uid) || account.email?.let(::isListed) == true -> null
            else -> AccountError.NotATestAccount
        }
    }

    private fun signedInAccount() = (session.value as? AccountSession.SignedIn)?.account
}
