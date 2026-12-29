package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

/** See [RemovePasswordRequest]. The reload afterwards brings the change to the SDK's user. */
internal fun passwordRemoval(auth: FirebaseAuth): PasswordRemoval {
    val request = RemovePasswordRequest(auth.app.options.apiKey, ::postJson)
    return PasswordRemoval {
        val user = auth.currentUser
        if (user == null) {
            SdkFailure(SdkFailureCodes.NO_USER).left()
        } else {
            gitLiveCall { user.getIdToken(false).await().token.orEmpty() }
                .flatMap { request(it) }
                // Done on the server; if the reload fails, the next one brings it
                .onRight { gitLiveCall { user.reload().await() } }
        }
    }
}
