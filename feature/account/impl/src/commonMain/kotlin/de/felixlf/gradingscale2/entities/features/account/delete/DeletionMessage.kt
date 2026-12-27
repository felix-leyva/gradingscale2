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
}
