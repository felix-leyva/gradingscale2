package de.felixlf.gradingscale2.account

import arrow.core.Either
import dev.gitlive.firebase.FirebaseException
import dev.gitlive.firebase.FirebaseNetworkException
import dev.gitlive.firebase.FirebaseTooManyRequestsException
import dev.gitlive.firebase.auth.FirebaseAuthException
import dev.gitlive.firebase.auth.code

/** `[ CODE ]` or `[ CODE : text ]`; only the code is captured. */
private val bracketedServerCode = Regex("""\[\s*([A-Z0-9_]+)(?:\s*]|\s+:\s)""")

/** Rethrows cancellation. Never logs: an SDK message can quote the address. */
internal suspend fun <T> gitLiveCall(block: suspend () -> T): Either<SdkFailure, T> = Either.catch { block() }.mapLeft(::gitLiveFailure)

private fun gitLiveFailure(cause: Throwable): SdkFailure = when (cause) {
    is FirebaseNetworkException -> SdkFailure("network-request-failed")
    is FirebaseTooManyRequestsException -> SdkFailure("too-many-requests")
    is FirebaseAuthException -> SdkFailureCodes.failure(cause.code ?: "unknown")
    is FirebaseException -> SdkFailureCodes.failure(serverCode(cause) ?: cause::class.simpleName ?: "unknown")
    else -> SdkFailureCodes.failure(cause::class.simpleName ?: "unknown")
}

/** How Android reports a deletion of an account that is gone (#101). On web the same code would prove nothing. */
internal fun deletionFailure(failure: SdkFailure): SdkFailure =
    if (failure.code == "invalid-refresh-token") SdkFailure(SdkFailureCodes.USER_NOT_FOUND) else failure

/** Android reports some rejections, such as of a deleted account, without a code. */
private fun serverCode(cause: FirebaseException): String? = bracketedServerCode.find(cause.message.orEmpty())?.groupValues?.get(1)
