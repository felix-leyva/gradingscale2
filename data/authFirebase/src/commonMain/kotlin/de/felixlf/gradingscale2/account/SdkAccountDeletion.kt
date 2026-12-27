package de.felixlf.gradingscale2.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.DeleteAccountError
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Confirming the sign-in and deleting the account over a Firebase SDK. */
internal class SdkAccountDeletion(
    private val gateway: AccountGateway,
    private val state: SdkAccountState,
    private val calls: SdkCalls,
) {
    suspend fun confirm(proof: SignInProof): Either<ConfirmSignInError, Unit> = when (proof) {
        is SignInProof.Password ->
            if (proof.value.isEmpty()) {
                ConfirmSignInError.Failed(AccountError.WrongCredentials).left()
            } else {
                confirm(SdkFailureCodes::confirmErrorOf) { gateway.reauthenticate(proof.value) }
            }

        SignInProof.Google -> confirm(SdkFailureCodes::googleConfirmErrorOf, gateway::reauthenticateWithGoogle)
    }

    /** Nothing here may suspend before [call]: the browser opens a pop-up only during the click. */
    private suspend fun confirm(
        errorOf: (SdkFailure) -> ConfirmSignInError,
        call: suspend () -> Either<SdkFailure, Unit>,
    ): Either<ConfirmSignInError, Unit> = calls.queued { since ->
        calls.asSignedIn(
            since = since,
            onFailure = { _, failure -> ownSessionError(since, failure) ?: errorOf(failure) },
            onLostUser = ConfirmSignInError::Failed,
            call = { call() },
        )
    }

    /**
     * "No such user" or "disabled" can be about the Google account that was chosen, and "mismatch" can mean that the own
     * account is gone. Only the own token tells, so ask for a new one before ending the session or blaming the choice.
     */
    private suspend fun ownSessionError(since: Int, failure: SdkFailure): ConfirmSignInError? {
        if (failure.code != SdkFailureCodes.NO_USER && !SdkFailureCodes.speaksOfAnAccount(failure)) return null
        val error = calls.asSignedIn(since) { gateway.idToken(forceRefresh = true) }.leftOrNull()
        return error?.takeIf { it in lostSession }?.let(ConfirmSignInError::Failed)
    }

    /** Not cancellable: the server deletes the account even if the caller leaves, and the session has to follow. */
    suspend fun delete(uid: String): Either<DeleteAccountError, Unit> = calls.queued { since ->
        withContext(NonCancellable) {
            state.delete(since, uid) { gateway.delete().fold(SdkFailureCodes::deleteErrorOf) { null } }?.left() ?: Unit.right()
        }
    }

    private companion object {
        val lostSession = setOf(AccountError.SessionExpired, AccountError.NotSignedIn)
    }
}
