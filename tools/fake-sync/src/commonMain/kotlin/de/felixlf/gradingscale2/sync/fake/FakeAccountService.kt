package de.felixlf.gradingscale2.sync.fake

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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An account for sync tests: only [idToken] works, and answers with [token]. [account]: who is signed in, null for nobody. */
class FakeAccountService(var token: Either<AccountError, AccountIdToken>, account: Account? = null) : AccountService {
    /** What a forced refresh brings; null: [token] again. */
    var refreshedToken: Either<AccountError, AccountIdToken>? = null

    /** The link in the mail was opened: the next [reload] shows the address as confirmed. */
    var isLinkOpened = false
    var reloads = 0
        private set

    /** How often a fresh token was asked for. */
    var forcedRefreshes = 0
        private set

    private val mutableSession =
        MutableStateFlow(account?.let { AccountSession.SignedIn(it, survivesRestart = true) } ?: AccountSession.SignedOut)
    override val session: StateFlow<AccountSession> = mutableSession.asStateFlow()

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> {
        if (forceRefresh) {
            forcedRefreshes++
            token = refreshedToken ?: token
        }
        return token
    }

    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> = unsupported()

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> = unsupported()

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = unsupported()

    /** Only after [isLinkOpened]; otherwise it fails, as for every test that does not expect the question. */
    override suspend fun reload(): Either<AccountError, Account> {
        reloads++
        val signedIn = mutableSession.value as? AccountSession.SignedIn
        if (!isLinkOpened || signedIn == null) return unsupported()
        signInAs(signedIn.account.uid, emailVerified = true)
        return (mutableSession.value as AccountSession.SignedIn).account.right()
    }

    /** As after a sign-in on this device: the session and the token of [uid]. */
    fun signInAs(uid: String, provider: String = "password", emailVerified: Boolean? = true) {
        val signedIn = signedIn(uid, provider, emailVerified)
        token = signedIn.token
        mutableSession.value = signedIn.session.value
    }

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = unsupported()

    override suspend fun signOut(): Either<AccountError, Unit> {
        token = AccountError.NotSignedIn.left()
        mutableSession.value = AccountSession.SignedOut
        return Unit.right()
    }

    private fun unsupported() = AccountError.Unexpected("not_in_fake").left()

    companion object {
        /** Signed in as [uid], with a token both the fake server and the database emulator accept. */
        fun signedIn(uid: String, provider: String = "password", emailVerified: Boolean? = true): FakeAccountService =
            FakeAccountService(
                token = AccountIdToken(uid, unsignedIdToken(uid, provider, emailVerified)).right(),
                account = Account(uid, "$uid@example.org", accountProviderOf(provider), isEmailConfirmed = emailVerified == true),
            )

        private fun accountProviderOf(signInProvider: String): AccountProvider = when (signInProvider) {
            "google.com" -> AccountProvider.Google
            "apple.com" -> AccountProvider.Apple
            else -> AccountProvider.Password
        }
    }
}
