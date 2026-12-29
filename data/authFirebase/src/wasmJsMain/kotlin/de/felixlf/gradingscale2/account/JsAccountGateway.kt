@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.coroutines.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlin.js.Promise

/** Web over the JS SDK; [auth] is null without Firebase, then there is no user and every call fails. */
internal class JsAccountGateway(
    private val auth: AccountJsAuth?,
) : AccountGateway {
    override val currentUser: SdkUser?
        get() = auth?.currentUser?.takeUnless { it.isAnonymous }?.toSdkUser()

    override val changes: Flow<Unit>
        get() = if (auth == null) {
            flowOf(Unit)
        } else {
            callbackFlow {
                val unsubscribe = auth.onAuthStateChanged { trySend(Unit) }
                awaitClose { unsubscribe() }
            }
        }

    override suspend fun createUser(email: String, password: String): Either<SdkFailure, Unit> =
        withAuth { it.createUserWithEmailAndPassword(email, password) }.map { }

    override suspend fun signIn(email: String, password: String): Either<SdkFailure, Unit> =
        withAuth { it.signInWithEmailAndPassword(email, password) }.map { }

    /** The page cannot know whether the project allows Google or this domain; that ends in the general error. */
    override val canSignInWithGoogle: Boolean = auth != null

    /** Nothing may suspend before the SDK call: the browser opens a pop-up only during the click. */
    override suspend fun signInWithGoogle(): Either<SdkFailure, Unit> = withAuth { it.signInWithPopup(googleJsProvider()) }.map { }

    override suspend fun reauthenticate(password: String): Either<SdkFailure, Unit> =
        withUser { it.reauthenticateWithCredential(passwordJsCredential(it.email.orEmpty(), password)) }.map { }

    /** As with [signInWithGoogle], nothing may suspend before the SDK call. */
    override suspend fun reauthenticateWithGoogle(): Either<SdkFailure, Unit> =
        withUser { it.reauthenticateWithPopup(googleJsProvider()) }.map { }

    override suspend fun delete(uid: String): Either<SdkFailure, Unit> = withUser(uid) { it.delete() }.map { }

    override suspend fun addPassword(email: String, password: String): Either<SdkFailure, Unit> =
        withUser { it.linkWithCredential(passwordJsCredential(email, password)) }.map { }

    /** As with [signInWithGoogle], nothing may suspend before the SDK call. */
    override suspend fun addGoogle(): Either<SdkFailure, Unit> = withUser { it.linkWithPopup(googleJsProvider()) }.map { }

    override suspend fun removeSignInMethod(provider: AccountProvider): Either<SdkFailure, Unit> =
        withUser { it.unlink(provider.providerId) }.map { }

    override suspend fun removeProfile(): Either<SdkFailure, Unit> {
        val app = auth ?: return SdkFailure(NO_FIREBASE).left()
        return withUser { removeJsProfile(app, it) }.map { }
    }

    override suspend fun sendConfirmationEmail(): Either<SdkFailure, Unit> = withUser { it.sendEmailVerification() }.map { }

    override suspend fun reload(): Either<SdkFailure, Unit> = withUser { it.reload() }.map { }

    override suspend fun idToken(forceRefresh: Boolean): Either<SdkFailure, String> =
        withUser { it.getIdToken(forceRefresh) }.flatMap { it?.toString()?.right() ?: SdkFailure("no-token").left() }

    override suspend fun sendPasswordReset(email: String): Either<SdkFailure, Unit> = withAuth { it.sendPasswordResetEmail(email) }.map { }

    override suspend fun signOut(): Either<SdkFailure, Unit> = withAuth { it.signOut() }.map { }

    private fun AccountJsUser.toSdkUser() =
        SdkUser(
            uid = uid,
            email = email,
            isEmailConfirmed = emailVerified,
            provider = accountProviderOf(providerData.toList().map { it.providerId }),
            hasProfile = !displayName.isNullOrEmpty() || !photoURL.isNullOrEmpty(),
            methods = providerData.toList().mapNotNull { signInMethodOf(it.providerId, it.email) },
        )

    private suspend fun withAuth(call: (AccountJsAuth) -> Promise<JsAny?>): Either<SdkFailure, JsAny?> =
        auth?.let { outcomeOf { call(it) } } ?: SdkFailure(NO_FIREBASE).left()

    private suspend fun withUser(
        uid: String? = null,
        call: (AccountJsUser) -> Promise<JsAny?>,
    ): Either<SdkFailure, JsAny?> {
        if (auth == null) return SdkFailure(NO_FIREBASE).left()
        val user = auth.currentUser?.takeIf { uid == null || it.uid == uid } ?: return SdkFailure(SdkFailureCodes.NO_USER).left()
        return outcomeOf { call(user) }
    }

    /** The catch is for a call which throws before it returns a promise. */
    private suspend fun outcomeOf(call: () -> Promise<JsAny?>): Either<SdkFailure, JsAny?> =
        Either.catch { settle(call()).await<JsOutcome>() }
            .mapLeft { SdkFailure("unknown") }
            .flatMap { outcome -> outcome.code?.let { SdkFailureCodes.failure(it, outcome.email).left() } ?: outcome.value.right() }

    private companion object {
        const val NO_FIREBASE = "no-firebase"
    }
}
