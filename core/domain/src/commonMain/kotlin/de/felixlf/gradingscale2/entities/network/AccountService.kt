package de.felixlf.gradingscale2.entities.network

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.flow.StateFlow

/** The teacher's account. Never yields an anonymous identity; that one stays behind [AuthTokenProvider]. */
interface AccountService {
    val session: StateFlow<AccountSession>

    /** Does not send the confirmation mail: the caller must know whether that succeeded before saying so. */
    suspend fun createAccount(email: String, password: String): Either<AccountError, Account>

    suspend fun signIn(email: String, password: String): Either<AccountError, Account>

    suspend fun sendConfirmationEmail(): Either<AccountError, Unit>

    /** Re-reads the account after the link was opened and renews the token, whose claim the server rules check. */
    suspend fun reload(): Either<AccountError, Account>

    /** Right for unknown addresses too, so the answer does not reveal who has an account. */
    suspend fun sendPasswordReset(email: String): Either<AccountError, Unit>

    /** Local only, works offline. Left if the stored session could not be deleted; the session is then kept. */
    suspend fun signOut(): Either<AccountError, Unit>

    suspend fun idToken(forceRefresh: Boolean = false): Either<AccountError, AccountIdToken>
}
