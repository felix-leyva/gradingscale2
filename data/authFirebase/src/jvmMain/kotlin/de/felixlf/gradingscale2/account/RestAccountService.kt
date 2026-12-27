package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.account.browser.BrowserHandOff
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The teacher's account over the Firebase Auth REST API, for desktop where the SDK cannot keep one safely. Google goes
 * through [browser], which is null without a web app address. The clock is the wall clock because a monotonic one may
 * stop while the computer sleeps.
 */
internal class RestAccountService(
    private val api: AuthRestApi,
    vault: AccountVault,
    private val clock: Clock,
    io: CoroutineDispatcher,
    private val browser: BrowserHandOff?,
) : AccountService {
    private val state = AccountState(vault, io)

    /** One server conversation at a time. Sign-out does not wait for it. */
    private val calls = Mutex()

    private val deletion = RestAccountDeletion(api, state, ::cached, renewToken = { currentToken(forceRefresh = true) })

    override val session = state.session

    override val canSignInWithGoogle: Boolean = browser != null

    override val browserSignIn: StateFlow<BrowserSignIn?> get() = browser?.waiting ?: super.browserSignIn

    override fun openBrowserAgain() {
        browser?.openAgain()
    }

    override fun cancelBrowserSignIn() {
        browser?.cancel()
    }

    /** The wait for the browser is outside [calls], so it holds up nothing. */
    override suspend fun signInWithGoogle(): Either<ProviderSignInError, Account> {
        val page = browser ?: return super.signInWithGoogle()
        val before = state.snapshot
        return page.refreshToken().flatMap { refreshToken ->
            calls.withLock { startWithToken(before, refreshToken) }.mapLeft(ProviderSignInError::Failed)
        }
    }

    /** Blank input is refused here: a sign-up without an address would create an anonymous user. */
    override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> {
        // Read before queueing, so a sign-out also drops a call which is still waiting for its turn
        val before = state.snapshot
        return calls.withLock {
            either {
                val address = email.trim()
                ensure(address.isNotEmpty()) { AccountError.InvalidEmail }
                ensure(password.isNotEmpty()) { AccountError.WeakPassword }
                val response = api.signUp(address, password).mapLeft { it.error }.bind()
                start(before, response, address, isEmailConfirmed = false).bind()
            }
        }
    }

    override suspend fun signIn(email: String, password: String): Either<AccountError, Account> {
        val before = state.snapshot
        return calls.withLock {
            either {
                val address = email.trim()
                ensure(password.isNotEmpty()) { AccountError.WrongCredentials }
                val response = api.signInWithPassword(address, password).mapLeft { it.error }.bind()
                val user = api.lookup(response.idToken).mapLeft { it.error }.bind()
                removeProfile(user, response.idToken)
                start(before, response, user.email ?: address, user.emailVerified).bind()
            }
        }
    }

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> =
        calls.withLock { withIdToken(api::sendVerificationEmail) }

    override suspend fun reload(): Either<AccountError, Account> = calls.withLock {
        val before = state.snapshot
        either {
            val user = withIdToken(api::lookup).bind()
            removeProfile(user, currentToken(forceRefresh = false).bind().value)
            // Renewed after the removal, so the token in memory no longer carries the name
            currentToken(forceRefresh = true).bind()
            state.confirm(before, user.email, user.emailVerified).bind()
        }
    }

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> =
        api.sendPasswordReset(email.trim()).fold(
            ifLeft = { if (it.code == "EMAIL_NOT_FOUND") Unit.right() else it.error.left() },
            ifRight = { it.right() },
        )

    override suspend fun signOut(): Either<AccountError, Unit> = state.signOut()

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> =
        calls.withLock { currentToken(forceRefresh) }

    override suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> = when (proof) {
        is SignInProof.Password -> calls.withLock { deletion.confirm(proof.value) }
        SignInProof.Google -> confirmWithGoogle()
    }

    /** Like [signInWithGoogle], the wait for the browser is outside [calls]. */
    private suspend fun confirmWithGoogle(): Either<ConfirmSignInError, Unit> {
        val page = browser ?: return super.confirmSignIn(SignInProof.Google)
        val before = state.snapshot
        if (before.account?.refreshToken == null) return ConfirmSignInError.Failed(state.missingTokenError).left()
        return page.refreshToken(isConfirmation = true)
            .mapLeft(::confirmErrorOf)
            .flatMap { refreshToken -> calls.withLock { deletion.confirmWithToken(before, refreshToken) } }
    }

    private fun confirmErrorOf(error: ProviderSignInError): ConfirmSignInError = when (error) {
        ProviderSignInError.Cancelled -> ConfirmSignInError.Cancelled
        ProviderSignInError.PopupBlocked -> ConfirmSignInError.PopupBlocked
        ProviderSignInError.BrowserNotOpened -> ConfirmSignInError.BrowserNotOpened
        ProviderSignInError.BrowserTimedOut -> ConfirmSignInError.BrowserTimedOut
        is ProviderSignInError.Failed -> ConfirmSignInError.Failed(error.error)
        // Never from the browser: the page handles it.
        is ProviderSignInError.EmailHasOtherSignIn -> ConfirmSignInError.Failed(AccountError.Unexpected("other-sign-in"))
    }

    override suspend fun deleteAccount(uid: String): Either<DeleteAccountError, Unit> = calls.withLock { deletion.delete(uid) }

    private suspend fun start(
        before: AccountState.Snapshot,
        response: PasswordAuthResponse,
        email: String,
        isEmailConfirmed: Boolean,
    ): Either<AccountError, Account> = state.start(
        since = before,
        account = StoredAccount(response.localId, email, AccountProvider.Password, isEmailConfirmed, response.refreshToken),
        token = cached(response.localId, response.idToken, response.expiresIn),
    )

    /** A token which the server refuses here says nothing about a stored session, so it is not expired. */
    private suspend fun startWithToken(before: AccountState.Snapshot, refreshToken: String): Either<AccountError, Account> = either {
        val tokens = api.refresh(refreshToken).mapLeft { it.error }.bind()
        val user = api.lookup(tokens.idToken).mapLeft { it.error }.bind()
        val uid = user.localId ?: raise(AccountError.Unexpected("NO_UID"))
        removeProfile(user, tokens.idToken)
        state.start(
            since = before,
            account = StoredAccount(uid, user.email, AccountProvider.Google, user.emailVerified, tokens.refreshToken),
            token = cached(uid, tokens.idToken, tokens.expiresIn),
        ).bind()
    }

    /** Best effort: a failure does not stop the sign-in, the next sign-in or reload tries again. */
    private suspend fun removeProfile(user: LookupResponse.User, idToken: String) {
        if (user.hasProfile) api.removeProfile(idToken)
    }

    private suspend fun currentToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> {
        val before = state.snapshot
        val account = before.account
        val refreshToken = account?.refreshToken ?: return state.missingTokenError.left()
        val usable = before.idToken?.takeUnless { forceRefresh || it.expiresAt - clock.now() <= REFRESH_MARGIN }
        return usable?.idToken?.right() ?: refresh(before, account.uid, refreshToken)
    }

    private suspend fun refresh(
        before: AccountState.Snapshot,
        uid: String,
        refreshToken: String,
    ): Either<AccountError, AccountIdToken> = api.refresh(refreshToken).fold(
        ifLeft = { if (it.code in AuthRestErrors.REJECTED_REFRESH_CODES) state.expire(before) else it.error.left() },
        ifRight = { state.renew(before, it.refreshToken, cached(uid, it.idToken, it.expiresIn)) },
    )

    /** An ID token the server no longer takes is renewed once; only the renewal can end the session. */
    private suspend fun <T> withIdToken(call: suspend (String) -> Either<AuthRestFailure, T>): Either<AccountError, T> = either {
        val first = call(currentToken(forceRefresh = false).bind().value)
        val isStale = first.leftOrNull()?.code in STALE_ID_TOKEN_CODES
        val answer = if (isStale) call(currentToken(forceRefresh = true).bind().value) else first
        answer.mapLeft { it.error }.bind()
    }

    private fun cached(uid: String, idToken: String, expiresIn: String) = AccountState.CachedToken(
        idToken = AccountIdToken(uid, idToken),
        expiresAt = clock.now() + (expiresIn.toLongOrNull() ?: 0).seconds,
    )

    private companion object {
        val REFRESH_MARGIN = 5.minutes
        val STALE_ID_TOKEN_CODES = setOf("INVALID_ID_TOKEN", "TOKEN_EXPIRED", "USER_NOT_FOUND")
    }
}
