package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.Option
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import arrow.core.some
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/** The only writer of the session and its marker; each change is one step which cannot be cancelled. */
internal class SdkAccountState(
    private val gateway: AccountGateway,
    private val marker: SignedInAccountDao,
    scope: CoroutineScope,
) {
    private val lock = Mutex()
    private val restored = CompletableDeferred<Unit>()
    private val published = MutableStateFlow<AccountSession>(AccountSession.Restoring)
    val session: StateFlow<AccountSession> = published.asStateFlow()

    /** While true, what the SDK says about its user is not published: only the answer tells whether it is gone. */
    private var isDeleting = false

    /** Counts sign-outs, so a call which started before one can be recognised. */
    @Volatile
    var generation = 0
        private set

    init {
        scope.launch {
            gateway.changes.collect {
                restored.complete(Unit)
                change { publish() }
            }
        }
    }

    /** Every call which reads or changes the user waits for this: before it, "no user" means nothing. */
    suspend fun awaitRestore() = restored.await()

    fun isSameUser(since: Int, uid: String): Boolean = since == generation && gateway.currentUser?.uid == uid

    /** A sign-in or create which a sign-out has overtaken is signed out again. */
    suspend fun signedIn(since: Int): Either<AccountError, Account> = change {
        if (since == generation) {
            publishedAccount()
        } else {
            endSession()
            AccountError.NotSignedIn.left()
        }
    }

    suspend fun reloaded(since: Int): Either<AccountError, Account> =
        change { if (since == generation) publishedAccount() else AccountError.NotSignedIn.left() }

    suspend fun signOut(): Either<AccountError, Unit> = change { endSession().onRight { generation++ } }

    /**
     * Ends the sign-in of [uid] as expired: the marker stays. The SDK may have dropped the user already.
     * False, with nothing changed, after a sign-out or for another user.
     */
    suspend fun expire(since: Int, uid: String): Boolean = change {
        val current = gateway.currentUser?.uid
        val isSameSession = since == generation && (current == null || current == uid)
        if (isSameSession) {
            gateway.signOut()
            publish()
        }
        isSameSession
    }

    suspend fun missingUserError(): AccountError = change {
        publish()
        missingSignInError()
    }

    private fun missingSignInError(): AccountError =
        if (published.value is AccountSession.SignInExpired) AccountError.SessionExpired else AccountError.NotSignedIn

    /**
     * [call] deletes the account; null means that it is gone. The marker goes first: if the app dies in between, a user
     * who is gone reads as signed out, never as expired, and one who is still there is remembered again.
     */
    suspend fun delete(since: Int, uid: String, call: suspend () -> DeleteAccountError?): DeleteAccountError? {
        val account = change { startDeletion(since, uid) }.getOrElse { return DeleteAccountError.Refused(it) }
        var isGone = false
        try {
            return call().also { isGone = it == null }
        } finally {
            change { endDeletion(since, account, isGone) }
        }
    }

    private suspend fun startDeletion(since: Int, uid: String): Either<AccountError, Account> = either {
        val account = publishedAccount().mapLeft { missingSignInError() }.bind()
        ensure(isSameUser(since, uid)) { AccountError.NotSignedIn }
        ensure(remember(null).isSome()) { AccountError.Unexpected("account_marker") }
        isDeleting = true
        account
    }

    /** After a sign-out in between there is nothing left to undo. */
    private suspend fun endDeletion(since: Int, account: Account, isGone: Boolean) {
        isDeleting = false
        when {
            since != generation -> Unit
            !isGone -> remember(account)
            gateway.currentUser?.uid == account.uid -> gateway.signOut()
        }
        publish()
    }

    /** Clears the marker first: a crash in between leaves "signed in", never a false "expired". */
    private suspend fun endSession(): Either<AccountError, Unit> = either {
        val known = marker.getSignedInAccount().first()
        ensure(remember(null).isSome()) { AccountError.Unexpected("account_marker") }
        val signedOut = gateway.signOut()
        if (signedOut.isLeft()) remember(known) else isDeleting = false
        publish()
        ensure(signedOut.isRight()) { AccountError.Unexpected("sign_out") }
    }

    private suspend fun publishedAccount(): Either<AccountError, Account> {
        publish()
        return (published.value as? AccountSession.SignedIn)?.account?.right() ?: AccountError.NotSignedIn.left()
    }

    /** Must hold [lock]. Does nothing until the SDK has restored. */
    private suspend fun publish() {
        if (!restored.isCompleted || isDeleting) return
        val account = gateway.currentUser?.let { Account(it.uid, it.email, it.provider, it.isEmailConfirmed) }
        published.value = if (account != null) {
            remember(account)
            AccountSession.SignedIn(account, survivesRestart = true)
        } else {
            marker.getSignedInAccount().first()?.let(AccountSession::SignInExpired) ?: AccountSession.SignedOut
        }
    }

    private suspend fun remember(account: Account?): Option<Unit> =
        if (marker.getSignedInAccount().first() == account) Unit.some() else marker.setSignedInAccount(account)

    private suspend fun <T> change(block: suspend () -> T): T = withContext(NonCancellable) { lock.withLock { block() } }
}
