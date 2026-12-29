package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.models.account.SignInProof

/**
 * Deletes the online data and then the account of the signed-in teacher, from where an earlier try stopped. Safe to call
 * again after any end. Right only on proof that the account is gone; then [FinishLocalDeletionUseCase] is next. Leaving the
 * window does not stop it once something was stored.
 */
fun interface DeleteAccountUseCase {
    /**
     * [shares] is what the teacher chose on the screen. It is carried out between the marker and the online data, and it cannot
     * change once the online data is gone ([DeleteAccountProblem.SharesSettled]).
     *
     * With a [proof] the sign-in is confirmed first and directly, so on web call it from the click. null only to go on with
     * an unfinished deletion; [DeleteAccountProblem.NeedsProof] asks for one if it has to.
     */
    suspend operator fun invoke(
        removesLocalData: Boolean,
        shares: SharesChoice,
        proof: SignInProof?,
    ): Either<DeleteAccountProblem, Unit>
}
