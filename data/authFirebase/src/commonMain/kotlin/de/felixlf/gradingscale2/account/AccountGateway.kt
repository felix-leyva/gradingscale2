package de.felixlf.gradingscale2.account

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.coroutines.flow.Flow

/** The account's own Auth instance, behind a seam so the state machine is tested without any SDK. */
internal interface AccountGateway {
    /** Never an anonymous user. */
    val currentUser: SdkUser?

    /** First value = the SDK finished restoring. Only a trigger: read [currentUser], an emitted user may be stale. */
    val changes: Flow<Unit>

    val canSignInWithGoogle: Boolean

    suspend fun createUser(email: String, password: String): Either<SdkFailure, Unit>

    suspend fun signIn(email: String, password: String): Either<SdkFailure, Unit>

    /** Google's page and the Firebase sign-in in one call, so that Google's answer never leaves the gateway (#279). */
    suspend fun signInWithGoogle(): Either<SdkFailure, Unit>

    /** For the current user and its own address. Unlike a sign-in it never changes the user. */
    suspend fun reauthenticate(password: String): Either<SdkFailure, Unit>

    /** Like [reauthenticate]; the teacher may choose another account on Google's page, that is a failure. */
    suspend fun reauthenticateWithGoogle(): Either<SdkFailure, Unit>

    /**
     * Deletes [uid] on the server, then here. Compares it right before the SDK call, because another browser tab can
     * switch the user at any time; for another user nothing is sent.
     */
    suspend fun delete(uid: String): Either<SdkFailure, Unit>

    /**
     * Sets the password of the current user, for its own address. It replaces a password that is there, so ask first.
     * Not `linkWithCredential`: that goes through sign-up, which the Auth emulator refuses for the own address.
     */
    suspend fun addPassword(password: String): Either<SdkFailure, Unit>

    /** Connects a Google account, chosen on Google's page, to the current user. */
    suspend fun addGoogle(): Either<SdkFailure, Unit>

    suspend fun removeSignInMethod(provider: AccountProvider): Either<SdkFailure, Unit>

    /** Removes name and picture of the current user, on the server and here. */
    suspend fun removeProfile(): Either<SdkFailure, Unit>

    suspend fun sendConfirmationEmail(): Either<SdkFailure, Unit>

    suspend fun reload(): Either<SdkFailure, Unit>

    suspend fun idToken(forceRefresh: Boolean): Either<SdkFailure, String>

    suspend fun sendPasswordReset(email: String): Either<SdkFailure, Unit>

    suspend fun signOut(): Either<SdkFailure, Unit>
}
