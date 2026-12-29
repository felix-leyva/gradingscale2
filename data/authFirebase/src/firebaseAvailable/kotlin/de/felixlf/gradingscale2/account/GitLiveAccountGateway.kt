package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import dev.gitlive.firebase.auth.EmailAuthProvider
import dev.gitlive.firebase.auth.FirebaseAuth
import dev.gitlive.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Android and iOS over GitLive; [auth] is the one of the `account` app. */
internal class GitLiveAccountGateway(
    private val auth: FirebaseAuth,
    private val google: GoogleSignIn?,
    /** Null where the SDK's `unlink` removes a password as it should. */
    private val passwordRemoval: PasswordRemoval?,
) : AccountGateway {
    override val currentUser: SdkUser?
        get() = auth.currentUser?.takeUnless { it.isAnonymous }?.toSdkUser()

    override val changes: Flow<Unit> get() = auth.authStateChanged.map { }

    override suspend fun createUser(email: String, password: String): Either<SdkFailure, Unit> =
        gitLiveCall { auth.createUserWithEmailAndPassword(email, password) }.map { }

    override suspend fun signIn(email: String, password: String): Either<SdkFailure, Unit> =
        gitLiveCall { auth.signInWithEmailAndPassword(email, password) }.map { }

    override val canSignInWithGoogle: Boolean = google != null

    override suspend fun signInWithGoogle(): Either<SdkFailure, Unit> = google?.signIn() ?: googleUnavailable()

    override suspend fun reauthenticate(password: String): Either<SdkFailure, Unit> = withUser { user ->
        user.reauthenticate(EmailAuthProvider.credential(user.email.orEmpty(), password))
    }

    override suspend fun reauthenticateWithGoogle(): Either<SdkFailure, Unit> = google?.reauthenticate() ?: googleUnavailable()

    override suspend fun delete(uid: String): Either<SdkFailure, Unit> =
        withUser(uid) { it.delete() }.mapLeft(::deletionFailure)

    override suspend fun addPassword(password: String): Either<SdkFailure, Unit> = withUser { it.updatePassword(password) }

    override suspend fun addGoogle(): Either<SdkFailure, Unit> = google?.link() ?: googleUnavailable()

    override suspend fun removeSignInMethod(provider: AccountProvider): Either<SdkFailure, Unit> {
        val removal = passwordRemoval?.takeIf { provider == AccountProvider.Password }
        return removal?.invoke() ?: withUser { it.unlink(provider.providerId) }.map { }
    }

    /**
     * On Android a null removes the field, on the server too. The iOS SDK does not send it, so there only the local
     * user loses it; iOS has no Google sign-in, and the other platforms remove it at their next sign-in (#279).
     */
    override suspend fun removeProfile(): Either<SdkFailure, Unit> =
        withUser { it.updateProfile(displayName = null, photoUrl = null) }

    override suspend fun sendConfirmationEmail(): Either<SdkFailure, Unit> = withUser { it.sendEmailVerification() }

    override suspend fun reload(): Either<SdkFailure, Unit> = withUser { it.reload() }

    override suspend fun idToken(forceRefresh: Boolean): Either<SdkFailure, String> =
        withUser { it.getIdToken(forceRefresh) }.flatMap { it?.right() ?: SdkFailure("no-token").left() }

    override suspend fun sendPasswordReset(email: String): Either<SdkFailure, Unit> = gitLiveCall { auth.sendPasswordResetEmail(email) }

    override suspend fun signOut(): Either<SdkFailure, Unit> = gitLiveCall { auth.signOut() }

    private fun googleUnavailable(): Either<SdkFailure, Unit> = SdkFailure("google-unavailable").left()

    private fun FirebaseUser.toSdkUser() =
        SdkUser(
            uid = uid,
            email = email,
            isEmailConfirmed = isEmailVerified,
            provider = accountProviderOf(providerData.map { it.providerId }),
            hasProfile = !displayName.isNullOrEmpty() || !photoURL.isNullOrEmpty(),
            methods = providerData.mapNotNull { signInMethodOf(it.providerId, it.email) },
        )

    private suspend fun <T> withUser(uid: String? = null, call: suspend (FirebaseUser) -> T): Either<SdkFailure, T> {
        val user = auth.currentUser?.takeIf { uid == null || it.uid == uid } ?: return SdkFailure(SdkFailureCodes.NO_USER).left()
        return gitLiveCall { call(user) }
    }
}
