package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.flow.MutableStateFlow

/** Sessions set by the test. Only [reload] and [idToken] answer. */
class FakeSessions : AccountService {
    override val session = MutableStateFlow<AccountSession>(AccountSession.Restoring)
    var reloads = 0
        private set

    /** Whether the teacher has opened the link in the mail, which the session shows only after [reload]. */
    var isLinkOpened = false

    /** What the next [reload] throws, once. */
    var reloadFailure: Throwable? = null

    fun signIn(uid: String, isEmailConfirmed: Boolean = true) {
        session.value = AccountSession.SignedIn(accountOf(uid, isEmailConfirmed), survivesRestart = true)
    }

    fun expire(uid: String) {
        session.value = AccountSession.SignInExpired(accountOf(uid, isEmailConfirmed = true))
    }

    override suspend fun reload(): Either<AccountError, Account> {
        reloads++
        reloadFailure?.let {
            reloadFailure = null
            throw it
        }
        val account = (session.value as AccountSession.SignedIn).account.copy(isEmailConfirmed = isLinkOpened)
        session.value = AccountSession.SignedIn(account, survivesRestart = true)
        return account.right()
    }

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = unsupported

    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> = unsupported

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> = unsupported

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = unsupported

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = unsupported

    override suspend fun signOut(): Either<AccountError, Unit> = unsupported

    private fun accountOf(uid: String, isEmailConfirmed: Boolean) =
        Account(uid, "$uid@example.org", AccountProvider.Password, isEmailConfirmed)

    private companion object {
        val unsupported = AccountError.Unexpected("not_in_fake").left()
    }
}
