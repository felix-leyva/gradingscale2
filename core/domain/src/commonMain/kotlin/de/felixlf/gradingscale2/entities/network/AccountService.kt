package de.felixlf.gradingscale2.entities.network

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The teacher's account. Never yields an anonymous identity; that one stays behind [AuthTokenProvider]. */
interface AccountService : AccountSignInMethods {
    val session: StateFlow<AccountSession>

    /** False where Google is not set up or not built, so that no button leads nowhere. Fixed for the life of the app. */
    val canSignInWithGoogle: Boolean get() = false

    /** Does not send the confirmation mail: the caller must know whether that succeeded before saying so. */
    suspend fun createAccount(email: String, password: String): Either<AccountError, Account>

    suspend fun signIn(email: String, password: String): Either<AccountError, Account>

    /**
     * Opens Google's page: on Android in a browser tab over the app, on web in a window of its own, on desktop through a
     * page in the browser (see [browserSignIn]). On web call it directly from the click, or the browser blocks the
     * window. Left leaves the session as it was.
     */
    suspend fun signInWithGoogle(): Either<ProviderSignInError, Account> =
        ProviderSignInError.Failed(AccountError.Unexpected("google-unavailable")).left()

    /** Not null only while [signInWithGoogle] waits for the browser. */
    val browserSignIn: StateFlow<BrowserSignIn?> get() = noBrowserSignIn

    /** Opens the page of [browserSignIn] again; does nothing when nothing waits. */
    fun openBrowserAgain() = Unit

    /** Ends that wait as [ProviderSignInError.Cancelled]. Ignored once the browser's answer was accepted. */
    fun cancelBrowserSignIn() = Unit

    suspend fun sendConfirmationEmail(): Either<AccountError, Unit>

    /** Re-reads the account after the link was opened and renews the token, whose claim the server rules check. */
    suspend fun reload(): Either<AccountError, Account>

    /** Right for unknown addresses too, so the answer does not reveal who has an account. */
    suspend fun sendPasswordReset(email: String): Either<AccountError, Unit>

    /** Local only, works offline. Left if the stored session could not be deleted; the session is then kept. */
    suspend fun signOut(): Either<AccountError, Unit>

    suspend fun idToken(forceRefresh: Boolean = false): Either<AccountError, AccountIdToken>

    /**
     * Signs in to the same account again, which a deletion needs. Not a sign-in: whatever account is chosen in Google's
     * dialog, the signed-in one stays. On web call it directly from the click. On desktop Google waits for the browser like
     * [signInWithGoogle], with [browserSignIn] and [cancelBrowserSignIn].
     * Left leaves the session as it was, unless the server has ended it.
     */
    suspend fun confirmSignIn(proof: SignInProof): Either<ConfirmSignInError, Unit> =
        ConfirmSignInError.Failed(AccountError.Unexpected("confirm-unavailable")).left()

    /**
     * Deletes only the login. The caller removes the online data first, because nobody can afterwards. Right only on
     * proof: it was deleted now, or the server knows no such user; the session is then SignedOut and never passes through
     * SignInExpired. A login that the server rejects may only be revoked (password changed elsewhere): Unclear, and
     * SignInExpired. [uid] guards against another account that signed in meanwhile: then nothing is sent.
     */
    suspend fun deleteAccount(uid: String): Either<DeleteAccountError, Unit> =
        DeleteAccountError.Refused(AccountError.Unexpected("delete-unavailable")).left()

    /**
     * Whether the login of [uid] still exists, by the same kind of proof as [deleteAccount]. Not [reload]: that ends the
     * session for a deleted and a revoked sign-in alike, and the caller has to store its question first. Leaves the session as
     * it is, but the SDK may drop its user, and the session is then SignInExpired. Sends nothing for another account.
     */
    suspend fun loginState(uid: String): LoginState = LoginState.Unclear

    private companion object {
        val noBrowserSignIn = MutableStateFlow<BrowserSignIn?>(null).asStateFlow()
    }
}
