package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.AuthGateway
import de.felixlf.gradingscale2.AuthUserGateway
import de.felixlf.gradingscale2.account.AuthRestApi
import de.felixlf.gradingscale2.account.AuthRestErrors
import de.felixlf.gradingscale2.account.AuthRestFailure
import de.felixlf.gradingscale2.account.PasswordAuthResponse
import de.felixlf.gradingscale2.account.TokenResponse
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * The desktop's anonymous identity over REST; [de.felixlf.gradingscale2.FirebaseAuthTokenProvider] owns ordering
 * and sign-in. Reads the vault when created, which may wait for the keychain.
 * The clock is the wall clock because a monotonic one may stop while the computer sleeps.
 */
internal class RestAnonymousAuth(
    private val api: AuthRestApi,
    private val vault: AnonymousVault,
    private val clock: Clock,
    private val io: CoroutineDispatcher,
) : AuthGateway {
    private class CachedToken(val value: String, val expiresAt: Instant)

    /** One server conversation at a time, so a rotated refresh token is never used twice. */
    private val lock = Mutex()
    private val observers = CopyOnWriteArrayList<(AuthUserGateway?) -> Unit>()
    private var session = vault.read()
    private var cached: CachedToken? = null

    @Volatile
    override var currentUser: AuthUserGateway? = session?.let { userOf(it.uid) }
        private set

    override fun observeAuthState(onUserChanged: (AuthUserGateway?) -> Unit): () -> Unit {
        observers += onUserChanged
        onUserChanged(currentUser)
        return { observers -= onUserChanged }
    }

    override suspend fun signInAnonymously(): AuthUserGateway? = exclusively { currentUser ?: signUp() }

    private suspend fun idToken(uid: String, forceRefresh: Boolean): String = exclusively {
        val current = session?.takeIf { it.uid == uid } ?: throw AnonymousAuthException("USER_CHANGED")
        val usable = cached?.takeUnless { forceRefresh || it.expiresAt - clock.now() <= REFRESH_MARGIN }
        usable?.value ?: refresh(current)
    }

    private suspend fun signUp(): AuthUserGateway {
        val answer = api.signUpAnonymously()
        return commit { answer.fold({ throw AnonymousAuthException(it.code) }, ::start) }
    }

    private suspend fun refresh(current: StoredAnonymousSession): String {
        val answer = api.refresh(current.refreshToken)
        return commit { answer.fold(::refused, { renew(current, it) }) }
    }

    private fun start(answer: PasswordAuthResponse): AuthUserGateway {
        keep(StoredAnonymousSession(answer.localId, answer.refreshToken))
        cached = cachedToken(answer.idToken, answer.expiresIn)
        return userOf(answer.localId).also(::changeUser)
    }

    private fun renew(current: StoredAnonymousSession, answer: TokenResponse): String {
        if (answer.refreshToken != current.refreshToken) keep(StoredAnonymousSession(current.uid, answer.refreshToken))
        cached = cachedToken(answer.idToken, answer.expiresIn)
        return answer.idToken
    }

    /** Only a rejected refresh token costs the identity; offline, 429 and 5xx change nothing. */
    private fun refused(failure: AuthRestFailure): Nothing {
        if (failure.code in AuthRestErrors.REJECTED_REFRESH_CODES) forget()
        throw AnonymousAuthException(failure.code)
    }

    private fun keep(renewed: StoredAnonymousSession) {
        session = renewed
        vault.save(renewed)
    }

    private fun forget() {
        vault.remove()
        session = null
        cached = null
        // Without this call the provider would keep publishing the dead token
        changeUser(null)
    }

    private fun changeUser(user: AuthUserGateway?) {
        currentUser = user
        observers.forEach { it(user) }
    }

    private fun userOf(uid: String): AuthUserGateway = RestAnonymousUser(uid, ::idToken)

    private fun cachedToken(idToken: String, expiresIn: String) =
        CachedToken(idToken, expiresAt = clock.now() + (expiresIn.toLongOrNull() ?: 0).seconds)

    private suspend fun <T> exclusively(block: suspend () -> T): T = lock.withLock { withContext(io) { block() } }

    /** For what follows a server answer: a cancelled caller must not leave file and memory behind the server. */
    private suspend fun <T> commit(block: () -> T): T = withContext(NonCancellable + io) { block() }

    private companion object {
        val REFRESH_MARGIN = 5.minutes
    }
}
