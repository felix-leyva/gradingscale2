package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Instant

/**
 * The only place which changes the session: each change stores and publishes in one step which cannot be cancelled.
 * Reads the vault when created, which may wait for the keychain.
 */
internal class AccountState(
    private val vault: AccountVault,
    private val io: CoroutineDispatcher,
) {
    /** [generation] counts sign-outs and deletions, so the answer to a call which started before one is dropped. */
    class Snapshot(val generation: Int, val account: StoredAccount?, val idToken: CachedToken?)

    class CachedToken(val idToken: AccountIdToken, val expiresAt: Instant)

    private val lock = Mutex()

    /** The account of an expired sign-in which the server does not know any more. Only for this run. */
    @Volatile
    private var goneUid: String? = null
    private val restored = vault.read()

    @Volatile
    var snapshot = Snapshot(generation = 0, account = restored.getOrNull(), idToken = null)
        private set

    private val published = MutableStateFlow(restored.fold({ AccountSession.SignInExpired(null) }, ::sessionOf))
    val session: StateFlow<AccountSession> = published.asStateFlow()

    val missingTokenError: AccountError
        get() = if (published.value is AccountSession.SignInExpired) AccountError.SessionExpired else AccountError.NotSignedIn

    fun isKnownGone(uid: String): Boolean = goneUid == uid

    /** Erases first, so an older file which cannot be overwritten never brings back the previous account. */
    suspend fun start(since: Snapshot, account: StoredAccount, token: CachedToken): Either<AccountError, Account> =
        changeUnlessSignedOut(since) {
            erase().map {
                goneUid = null
                val isStored = vault.save(account).isRight()
                snapshot = Snapshot(since.generation, account, token)
                published.value = AccountSession.SignedIn(account.toAccount(), survivesRestart = isStored)
                account.toAccount()
            }
        }

    suspend fun renew(since: Snapshot, refreshToken: String, token: CachedToken): Either<AccountError, AccountIdToken> =
        changeUnlessSignedOut(since) {
            either {
                val account = snapshot.account ?: raise(missingTokenError)
                val renewed = account.withRefreshToken(refreshToken)
                if (refreshToken != account.refreshToken) update(renewed)
                snapshot = Snapshot(since.generation, renewed, token)
                token.idToken
            }
        }

    /** Always Left: there is no token any more. [isGone] only on proof. */
    suspend fun expire(since: Snapshot, isGone: Boolean = false): Either<AccountError, Nothing> = changeUnlessSignedOut(since) {
        snapshot.account?.withRefreshToken(null)?.let { expired ->
            if (isGone) goneUid = expired.uid
            update(expired)
            snapshot = Snapshot(since.generation, expired, idToken = null)
            published.value = sessionOf(expired)
        }
        AccountError.SessionExpired.left()
    }

    suspend fun confirm(since: Snapshot, email: String?, isEmailConfirmed: Boolean): Either<AccountError, Account> =
        changeUnlessSignedOut(since) {
            either {
                val account = snapshot.account ?: raise(missingTokenError)
                val confirmed = account.withConfirmation(email, isEmailConfirmed)
                update(confirmed)
                snapshot = Snapshot(since.generation, confirmed, snapshot.idToken)
                val previous = published.value as? AccountSession.SignedIn ?: raise(missingTokenError)
                published.value = previous.copy(account = confirmed.toAccount())
                confirmed.toAccount()
            }
        }

    /** For a way to sign in that was added or removed. */
    suspend fun relink(since: Snapshot, provider: AccountProvider): Either<AccountError, Unit> = changeUnlessSignedOut(since) {
        either {
            val account = snapshot.account ?: raise(missingTokenError)
            if (account.provider == provider) return@either
            val relinked = account.withProvider(provider)
            update(relinked)
            snapshot = Snapshot(since.generation, relinked, snapshot.idToken)
            val previous = published.value as? AccountSession.SignedIn ?: raise(missingTokenError)
            published.value = previous.copy(account = relinked.toAccount())
        }
    }

    suspend fun signOut(): Either<AccountError, Unit> = change {
        erase().map {
            snapshot = Snapshot(snapshot.generation + 1, account = null, idToken = null)
            published.value = AccountSession.SignedOut
        }
    }

    /**
     * The account of [since] is deleted. A file which cannot be erased does not make that an error: the server rejects
     * its refresh token at the next start. Counts as a sign-out, or a browser sign-in which began before would still sign in.
     */
    suspend fun forget(since: Snapshot): Either<AccountError, Unit> = changeUnlessSignedOut(since) {
        vault.erase()
        snapshot = Snapshot(since.generation + 1, account = null, idToken = null)
        published.value = AccountSession.SignedOut
        Unit.right()
    }

    private fun sessionOf(account: StoredAccount?): AccountSession = when {
        account == null -> AccountSession.SignedOut
        account.refreshToken == null -> AccountSession.SignInExpired(account.toAccount())
        else -> AccountSession.SignedIn(account.toAccount(), survivesRestart = true)
    }

    private fun erase(): Either<AccountError, Unit> = vault.erase().mapLeft { AccountError.Unexpected("account_file") }

    private fun update(account: StoredAccount) {
        if (vault.hasFile()) vault.save(account)
    }

    private suspend fun <T> change(block: () -> Either<AccountError, T>): Either<AccountError, T> =
        withContext(NonCancellable + io) { lock.withLock { block() } }

    private suspend fun <T> changeUnlessSignedOut(
        since: Snapshot,
        block: () -> Either<AccountError, T>,
    ): Either<AccountError, T> = change {
        if (since.generation == snapshot.generation) block() else AccountError.NotSignedIn.left()
    }
}
