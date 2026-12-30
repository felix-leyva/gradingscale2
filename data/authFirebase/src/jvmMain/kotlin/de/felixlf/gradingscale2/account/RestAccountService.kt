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
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.LoginState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * The teacher's account over the Firebase Auth REST API, for desktop where the SDK cannot keep one safely. Google goes
 * through [browser], which is null without a web app address.
 */
internal class RestAccountService(
    private val api: AuthRestApi,
    vault: AccountVault,
    clock: Clock,
    io: CoroutineDispatcher,
    private val browser: BrowserHandOff?,
) : AccountService {
    private val state = AccountState(vault, io)

    /** One server conversation at a time. Sign-out does not wait for it. */
    private val calls = Mutex()

    private val idTokens = RestTokens(api, state, clock)

    private val deletion = RestAccountDeletion(api, state, idTokens::cached, renewToken = { idTokens.current(forceRefresh = true) })

    private val login = RestLoginState(api, state, idTokens::cached)
    private val methods = RestSignInMethods(api, state, idTokens)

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
                start(before, response, user.email ?: address, user.emailVerified, user.provider).bind()
            }
        }
    }

    override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> =
        calls.withLock { idTokens.withIdToken(api::sendVerificationEmail) }

    override suspend fun reload(): Either<AccountError, Account> = calls.withLock {
        val before = state.snapshot
        either {
            val user = idTokens.withIdToken(api::lookup).bind()
            removeProfile(user, idTokens.current(forceRefresh = false).bind().value)
            // Renewed after the removal, so the token in memory no longer carries the name
            idTokens.current(forceRefresh = true).bind()
            state.relink(before, user.provider).bind()
            state.confirm(before, user.email, user.emailVerified).bind()
        }
    }

    override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> =
        api.sendPasswordReset(email.trim()).fold(
            ifLeft = { if (it.code == "EMAIL_NOT_FOUND") Unit.right() else it.error.left() },
            ifRight = { it.right() },
        )

    override suspend fun signOut(): Either<AccountError, Unit> = state.signOut()

    override suspend fun signInMethods(): Either<AccountError, ImmutableList<SignInMethod>> = calls.withLock { methods.read() }

    override suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        if (password.isEmpty()) {
            ChangeSignInError.Failed(AccountError.WeakPassword).left()
        } else {
            calls.withLock { methods.addPassword(uid, password) }
        }

    override suspend fun removeSignInMethod(
        uid: String,
        provider: AccountProvider,
    ): Either<ChangeSignInError, ImmutableList<SignInMethod>> = calls.withLock { methods.remove(uid, provider) }

    override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> =
        calls.withLock { idTokens.current(forceRefresh) }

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

    override suspend fun loginState(uid: String): LoginState = calls.withLock { login.stateOf(uid) }

    private suspend fun start(
        before: AccountState.Snapshot,
        response: PasswordAuthResponse,
        email: String,
        isEmailConfirmed: Boolean,
        provider: AccountProvider = AccountProvider.Password,
    ): Either<AccountError, Account> = state.start(
        since = before,
        account = StoredAccount(response.localId, email, provider, isEmailConfirmed, response.refreshToken),
        token = idTokens.cached(response.localId, response.idToken, response.expiresIn),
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
            token = idTokens.cached(uid, tokens.idToken, tokens.expiresIn),
        ).bind()
    }

    /** Best effort: a failure does not stop the sign-in, the next sign-in or reload tries again. */
    private suspend fun removeProfile(user: LookupResponse.User, idToken: String) {
        if (user.hasProfile) api.removeProfile(idToken)
    }
}
