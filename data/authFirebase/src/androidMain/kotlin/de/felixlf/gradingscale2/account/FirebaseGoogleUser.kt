package de.felixlf.gradingscale2.account

import arrow.core.Either
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

internal class FirebaseGoogleUser(private val user: FirebaseUser) : GoogleUser {
    override val uid: String get() = user.uid

    override suspend fun reauthenticate(token: GoogleIdToken): Either<SdkFailure, Unit> =
        browserCall { user.reauthenticate(googleCredential(token)).await() }

    override suspend fun link(token: GoogleIdToken): Either<SdkFailure, Unit> =
        browserCall { user.linkWithCredential(googleCredential(token)).await() }
}
