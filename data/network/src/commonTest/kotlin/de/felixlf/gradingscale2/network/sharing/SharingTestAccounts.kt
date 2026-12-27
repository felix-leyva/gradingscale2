package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.sync.fake.unsignedIdToken
import kotlinx.coroutines.flow.MutableStateFlow

/** An account in the state a test needs; [tokenFor] answers [idToken], with the flag for a forced refresh. */
class SharingTestAccounts(
    state: AccountSession,
    private val tokenFor: (forceRefresh: Boolean) -> Either<AccountError, AccountIdToken> = { AccountError.NotSignedIn.left() },
) : AccountService {
    override val session = MutableStateFlow(state)
    var forcedRefreshes = 0
        private set

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> {
        if (forceRefresh) forcedRefreshes++
        return tokenFor(forceRefresh)
    }

    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> = unsupported()

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> = unsupported()

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = unsupported()

    override suspend fun reload(): Either<AccountError, Account> = unsupported()

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = unsupported()

    override suspend fun signOut(): Either<AccountError, Unit> = unsupported()

    private fun unsupported() = AccountError.Unexpected("not_in_test").left()

    companion object {
        fun signedOut() = SharingTestAccounts(AccountSession.SignedOut)

        fun expired() = SharingTestAccounts(AccountSession.SignInExpired(null))

        fun token(uid: String, emailVerified: Boolean = true): Either<AccountError, AccountIdToken> =
            AccountIdToken(uid, unsignedIdToken(uid, "password", emailVerified)).right()

        fun session(uid: String, isConfirmed: Boolean) =
            AccountSession.SignedIn(Account(uid, "t@example.com", AccountProvider.Password, isConfirmed), survivesRestart = true)

        fun signedIn(uid: String, isConfirmed: Boolean = true) =
            SharingTestAccounts(session(uid, isConfirmed)) { token(uid, isConfirmed) }
    }
}
