package de.felixlf.gradingscale2.entities.network

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.ImmutableList

/**
 * The ways to sign in to the signed-in account (#104). The account and its data stay the same whatever is added or
 * removed. Every change answers with the ways as they are afterwards. Its `uid` is the account the caller shows: if
 * another one is signed in meanwhile (another browser tab), nothing is sent and the answer is [AccountError.NotSignedIn].
 */
interface AccountSignInMethods {
    /** False where Google cannot be connected to an account: without Google, and on desktop. */
    val canAddGoogle: Boolean get() = false

    /** Read from the server, because another device can have changed them. */
    suspend fun signInMethods(): Either<AccountError, ImmutableList<SignInMethod>> =
        AccountError.Unexpected("methods-unavailable").left()

    /** For the account's own address only, which is confirmed already, so there is nothing new to confirm. */
    suspend fun addPassword(uid: String, password: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        ChangeSignInError.Failed(AccountError.Unexpected("methods-unavailable")).left()

    /** On web call it directly from the click, or the browser blocks the pop-up. */
    suspend fun addGoogle(uid: String): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        ChangeSignInError.Failed(AccountError.Unexpected("methods-unavailable")).left()

    /** Never the last one. */
    suspend fun removeSignInMethod(uid: String, provider: AccountProvider): Either<ChangeSignInError, ImmutableList<SignInMethod>> =
        ChangeSignInError.Failed(AccountError.Unexpected("methods-unavailable")).left()
}
