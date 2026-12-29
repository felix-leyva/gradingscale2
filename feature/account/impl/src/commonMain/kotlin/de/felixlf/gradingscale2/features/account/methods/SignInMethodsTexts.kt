package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_error_other_account
import de.felixlf.gradingscale2.core.ui.resources.account_delete_error_password
import de.felixlf.gradingscale2.core.ui.resources.account_error_browser_not_opened
import de.felixlf.gradingscale2.core.ui.resources.account_error_browser_timed_out
import de.felixlf.gradingscale2.core.ui.resources.account_error_missing_password
import de.felixlf.gradingscale2.core.ui.resources.account_error_popup_blocked
import de.felixlf.gradingscale2.core.ui.resources.account_error_short_password
import de.felixlf.gradingscale2.core.ui.resources.account_method_apple
import de.felixlf.gradingscale2.core.ui.resources.account_method_google
import de.felixlf.gradingscale2.core.ui.resources.account_method_password
import de.felixlf.gradingscale2.core.ui.resources.account_methods_add_google_now
import de.felixlf.gradingscale2.core.ui.resources.account_methods_confirmed
import de.felixlf.gradingscale2.core.ui.resources.account_methods_error_gone
import de.felixlf.gradingscale2.core.ui.resources.account_methods_error_unconfirmed
import de.felixlf.gradingscale2.core.ui.resources.account_methods_error_used
import de.felixlf.gradingscale2.core.ui.resources.account_methods_last
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsError
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsNotice
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.ChangeSignInError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.features.account.signin.resource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AccountProvider.label(): String = stringResource(
    when (this) {
        AccountProvider.Google -> Res.string.account_method_google
        AccountProvider.Apple -> Res.string.account_method_apple
        AccountProvider.Password -> Res.string.account_method_password
    },
)

@Composable
internal fun SignInMethodsNotice.text(): String = stringResource(
    when (this) {
        SignInMethodsNotice.ConfirmedTryAgain -> Res.string.account_methods_confirmed
        SignInMethodsNotice.TapToAddGoogle -> Res.string.account_methods_add_google_now
    },
)

/** True if the message belongs under the password field. */
internal fun SignInMethodsError.isAboutPassword(): Boolean = when (this) {
    SignInMethodsError.MissingPassword, SignInMethodsError.ShortPassword -> true
    SignInMethodsError.AccountGone -> false
    is SignInMethodsError.Change -> error == ChangeSignInError.Failed(AccountError.WeakPassword)
    is SignInMethodsError.Confirm -> error == ConfirmSignInError.Failed(AccountError.WrongCredentials)
}

/** A closed Google page and a needed confirmation are never shown: the model handles them. */
@Composable
internal fun SignInMethodsError.text(): String = stringResource(
    when (this) {
        SignInMethodsError.MissingPassword -> Res.string.account_error_missing_password
        SignInMethodsError.ShortPassword -> Res.string.account_error_short_password
        SignInMethodsError.AccountGone -> Res.string.account_methods_error_gone
        is SignInMethodsError.Change -> error.resource()
        is SignInMethodsError.Confirm -> error.resource()
    },
)

private fun ChangeSignInError.resource() = when (this) {
    ChangeSignInError.PopupBlocked -> Res.string.account_error_popup_blocked
    ChangeSignInError.UsedByAnotherAccount -> Res.string.account_methods_error_used
    ChangeSignInError.EmailNotConfirmed -> Res.string.account_methods_error_unconfirmed
    ChangeSignInError.LastMethod -> Res.string.account_methods_last
    ChangeSignInError.Cancelled, ChangeSignInError.NeedsFreshSignIn -> AccountError.Unexpected("unshown").resource()
    is ChangeSignInError.Failed -> error.resource()
}

private fun ConfirmSignInError.resource() = when (this) {
    ConfirmSignInError.PopupBlocked -> Res.string.account_error_popup_blocked
    ConfirmSignInError.OtherAccount -> Res.string.account_delete_error_other_account
    ConfirmSignInError.BrowserNotOpened -> Res.string.account_error_browser_not_opened
    ConfirmSignInError.BrowserTimedOut -> Res.string.account_error_browser_timed_out
    ConfirmSignInError.Cancelled -> AccountError.Unexpected("unshown").resource()
    is ConfirmSignInError.Failed -> if (error == AccountError.WrongCredentials) {
        Res.string.account_delete_error_password
    } else {
        error.resource()
    }
}
