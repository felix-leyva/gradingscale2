package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Who a request acts as: the account or the anonymous session. */
internal class SharingIdentities(
    private val accounts: AccountService,
    private val anonymousTokens: AuthTokenProvider,
) {
    /** The account while one is signed in, else the anonymous session, which is created if there is none. */
    suspend fun writer(): Either<SharingError, SharingIdentity> = either {
        when (settledSession()) {
            is AccountSession.SignedIn -> accountToken(forceRefresh = false).bind()
            is AccountSession.SignInExpired -> raise(SharingError.SignInNeeded)
            AccountSession.SignedOut -> anonymous().bind()
            AccountSession.Restoring, null -> raise(SharingError.Unreachable)
        }
    }

    /**
     * The account [uid] and nobody else, or [SharingError.SignInNeeded]: never the anonymous session. For what must not touch
     * anybody else's items (#138). [forceRefresh] for a token which the server did not take.
     */
    suspend fun account(uid: String, forceRefresh: Boolean = false): Either<SharingError, SharingIdentity> = either {
        when (val session = settledSession()) {
            is AccountSession.SignedIn -> ensure(session.account.uid == uid) { SharingError.SignInNeeded }
            is AccountSession.SignInExpired, AccountSession.SignedOut -> raise(SharingError.SignInNeeded)
            AccountSession.Restoring, null -> raise(SharingError.Unreachable)
        }
        val identity = accountToken(forceRefresh).bind()
        ensure(identity.uid == uid) { SharingError.SignInNeeded }
        identity
    }

    suspend fun anonymous(): Either<SharingError, SharingIdentity> = either {
        val token = withTimeoutOrNull(PATIENCE) { anonymousTokens.getTokenFlow().filterNotNull().first() }
            ?: freshAnonymousToken()
        identity(token, isAccount = false)
    }

    /** A new token from the same source, for one which the server did not take. */
    suspend fun renewed(identity: SharingIdentity): Either<SharingError, SharingIdentity> = either {
        if (identity.isAccount) {
            accountToken(forceRefresh = true).bind()
        } else {
            identity(freshAnonymousToken(), isAccount = false)
        }
    }

    private suspend fun settledSession(): AccountSession? =
        withTimeoutOrNull(PATIENCE) { accounts.session.first { it != AccountSession.Restoring } }

    private suspend fun accountToken(forceRefresh: Boolean): Either<SharingError, SharingIdentity> = either {
        val token = accounts.idToken(forceRefresh).mapLeft(::sharingError).bind()
        identity(token.value, isAccount = true)
    }

    private suspend fun Raise<SharingError>.freshAnonymousToken(): String =
        // The failure inside the result is dropped: its text can hold a token.
        ensureNotNull(withTimeoutOrNull(PATIENCE) { anonymousTokens.refreshToken().getOrNull() }) { SharingError.Unreachable }

    private fun Raise<SharingError>.identity(token: String, isAccount: Boolean): SharingIdentity {
        val claims = ensureNotNull(TokenClaims.parse(token)) { SharingError.Unreachable }
        return SharingIdentity(
            token = token,
            uid = claims.uid,
            isAccount = isAccount,
            waitsForReview = claims.provider == ANONYMOUS,
        )
    }

    private fun sharingError(error: AccountError): SharingError = when (error) {
        AccountError.Offline, AccountError.TooManyAttempts, is AccountError.Unexpected -> SharingError.Unreachable
        AccountError.NotSignedIn,
        AccountError.SessionExpired,
        AccountError.UserDisabled,
        AccountError.WrongCredentials,
        AccountError.EmailInUse,
        AccountError.InvalidEmail,
        AccountError.WeakPassword,
        AccountError.NotATestAccount,
        -> SharingError.SignInNeeded
    }

    private companion object {
        val PATIENCE = 10.seconds
        const val ANONYMOUS = "anonymous"
    }
}
