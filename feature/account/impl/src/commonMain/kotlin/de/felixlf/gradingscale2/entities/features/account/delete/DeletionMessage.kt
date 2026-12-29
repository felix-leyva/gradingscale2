package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError

/** The answer to a tap which did not get further. */
internal sealed interface DeletionMessage {
    data object MissingPassword : DeletionMessage

    /** [isNothingChanged] only when no deletion has begun: a lost answer must never read like that. */
    data class ProofRefused(val cause: ConfirmSignInError, val isNothingChanged: Boolean) : DeletionMessage

    data object NotStored : DeletionMessage
    data class Failed(val error: AccountError) : DeletionMessage
    data object TooLateToCancel : DeletionMessage
    data object NoAnswerToCancel : DeletionMessage

    /** There is a shared item the teacher was not told of. */
    data object SharesChanged : DeletionMessage

    data object SharesNotStopped : DeletionMessage

    /** Another choice about shared items was asked for after the online part was done. */
    data object SharesSettled : DeletionMessage
}
