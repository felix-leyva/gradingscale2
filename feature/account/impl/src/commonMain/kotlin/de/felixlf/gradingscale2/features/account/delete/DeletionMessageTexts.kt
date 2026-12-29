package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_error_not_stored
import de.felixlf.gradingscale2.core.ui.resources.account_delete_error_other_account
import de.felixlf.gradingscale2.core.ui.resources.account_delete_error_password
import de.felixlf.gradingscale2.core.ui.resources.account_delete_no_answer
import de.felixlf.gradingscale2.core.ui.resources.account_delete_nothing_changed
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares_changed
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares_not_stopped
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares_settled
import de.felixlf.gradingscale2.core.ui.resources.account_delete_too_late
import de.felixlf.gradingscale2.core.ui.resources.account_error_browser_not_opened
import de.felixlf.gradingscale2.core.ui.resources.account_error_browser_timed_out
import de.felixlf.gradingscale2.core.ui.resources.account_error_missing_password
import de.felixlf.gradingscale2.core.ui.resources.account_error_popup_blocked
import de.felixlf.gradingscale2.entities.features.account.delete.DeletionMessage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.features.account.signin.resource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeletionMessage.text(): String {
    val answer = stringResource(resource())
    val isNothingChanged = this is DeletionMessage.ProofRefused && isNothingChanged
    return if (isNothingChanged) "$answer ${stringResource(Res.string.account_delete_nothing_changed)}" else answer
}

/** Those stand under the password field, if there is one. */
internal val DeletionMessage.isAboutPassword: Boolean
    get() = this == DeletionMessage.MissingPassword ||
        (this as? DeletionMessage.ProofRefused)?.cause == ConfirmSignInError.Failed(AccountError.WrongCredentials)

/** Nothing here can go on without signing in first. */
internal val DeletionMessage.asksForSignIn: Boolean
    get() {
        val error = when (this) {
            is DeletionMessage.Failed -> error
            is DeletionMessage.ProofRefused -> (cause as? ConfirmSignInError.Failed)?.error
            else -> null
        }
        return error == AccountError.SessionExpired || error == AccountError.NotSignedIn
    }

private fun DeletionMessage.resource(): StringResource = when (this) {
    DeletionMessage.MissingPassword -> Res.string.account_error_missing_password
    DeletionMessage.NotStored -> Res.string.account_delete_error_not_stored
    DeletionMessage.TooLateToCancel -> Res.string.account_delete_too_late
    DeletionMessage.NoAnswerToCancel -> Res.string.account_delete_no_answer
    DeletionMessage.SharesChanged -> Res.string.account_delete_shares_changed
    DeletionMessage.SharesNotStopped -> Res.string.account_delete_shares_not_stopped
    DeletionMessage.SharesSettled -> Res.string.account_delete_shares_settled
    is DeletionMessage.Failed -> error.resource()
    is DeletionMessage.ProofRefused -> cause.resource()
}

private fun ConfirmSignInError.resource(): StringResource = when (this) {
    // A dialog that the teacher closed has no message; the model leaves it out.
    ConfirmSignInError.Cancelled -> Res.string.account_delete_nothing_changed
    ConfirmSignInError.PopupBlocked -> Res.string.account_error_popup_blocked
    ConfirmSignInError.OtherAccount -> Res.string.account_delete_error_other_account
    ConfirmSignInError.BrowserNotOpened -> Res.string.account_error_browser_not_opened
    ConfirmSignInError.BrowserTimedOut -> Res.string.account_error_browser_timed_out
    is ConfirmSignInError.Failed ->
        if (error == AccountError.WrongCredentials) Res.string.account_delete_error_password else error.resource()
}
