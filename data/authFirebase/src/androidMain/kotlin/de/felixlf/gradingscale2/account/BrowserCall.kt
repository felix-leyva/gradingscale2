package de.felixlf.gradingscale2.account

import arrow.core.Either
import com.google.firebase.auth.FirebaseAuthUserCollisionException

/** Like [gitLiveCall], and keeps the address of an account which has another way to sign in. */
internal suspend fun browserCall(block: suspend () -> Unit): Either<SdkFailure, Unit> {
    var email: String? = null
    return gitLiveCall {
        try {
            block()
        } catch (collision: FirebaseAuthUserCollisionException) {
            email = collision.email
            throw collision
        }
    }.mapLeft { SdkFailureCodes.failure(it.code, email) }
}
