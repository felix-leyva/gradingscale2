package de.felixlf.gradingscale2.account

import arrow.core.Either
import dev.gitlive.firebase.FirebaseNetworkException
import dev.gitlive.firebase.FirebaseTooManyRequestsException
import dev.gitlive.firebase.auth.FirebaseAuthException
import dev.gitlive.firebase.auth.code

/** Rethrows cancellation. Never logs: an SDK message can quote the address. */
internal suspend fun <T> gitLiveCall(block: suspend () -> T): Either<SdkFailure, T> = Either.catch { block() }.mapLeft(::gitLiveFailure)

private fun gitLiveFailure(cause: Throwable): SdkFailure = when (cause) {
    is FirebaseNetworkException -> SdkFailure("network-request-failed")
    is FirebaseTooManyRequestsException -> SdkFailure("too-many-requests")
    is FirebaseAuthException -> SdkFailureCodes.failure(cause.code ?: "unknown")
    else -> SdkFailureCodes.failure(cause::class.simpleName ?: "unknown")
}
