package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_error_browser_not_opened
import de.felixlf.gradingscale2.core.ui.resources.account_error_browser_timed_out
import de.felixlf.gradingscale2.core.ui.resources.account_error_email_in_use
import de.felixlf.gradingscale2.core.ui.resources.account_error_expired
import de.felixlf.gradingscale2.core.ui.resources.account_error_invalid_email
import de.felixlf.gradingscale2.core.ui.resources.account_error_missing_email
import de.felixlf.gradingscale2.core.ui.resources.account_error_missing_password
import de.felixlf.gradingscale2.core.ui.resources.account_error_offline
import de.felixlf.gradingscale2.core.ui.resources.account_error_other_sign_in
import de.felixlf.gradingscale2.core.ui.resources.account_error_popup_blocked
import de.felixlf.gradingscale2.core.ui.resources.account_error_short_password
import de.felixlf.gradingscale2.core.ui.resources.account_error_too_many_attempts
import de.felixlf.gradingscale2.core.ui.resources.account_error_unexpected
import de.felixlf.gradingscale2.core.ui.resources.account_error_user_disabled
import de.felixlf.gradingscale2.core.ui.resources.account_error_weak_password
import de.felixlf.gradingscale2.core.ui.resources.account_error_wrong_credentials
import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.models.account.AccountError
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun SignInError.place(): SignInErrorPlace = when (this) {
    SignInError.MissingEmail -> SignInErrorPlace.Email
    SignInError.MissingPassword, SignInError.ShortPassword -> SignInErrorPlace.Password
    SignInError.PopupBlocked, SignInError.BrowserNotOpened, SignInError.BrowserTimedOut,
    is SignInError.EmailHasOtherSignIn,
    -> SignInErrorPlace.Form
    is SignInError.Account -> error.place()
}

/** The message under the field at [place], or null if the error belongs elsewhere. */
@Composable
internal fun SignInError?.textAt(place: SignInErrorPlace): String? =
    this?.takeIf { it.place() == place }?.let { stringResource(it.resource()) }

/**
 * The message below the form: every error that none of the [fields] on this screen shows.
 */
@Composable
internal fun SignInError?.formText(vararg fields: SignInErrorPlace): String? =
    this?.takeIf { it.place() !in fields }?.let { stringResource(it.resource()) }

private fun AccountError.place(): SignInErrorPlace = when (this) {
    AccountError.InvalidEmail, AccountError.EmailInUse -> SignInErrorPlace.Email
    AccountError.WrongCredentials, AccountError.WeakPassword -> SignInErrorPlace.Password
    AccountError.UserDisabled, AccountError.TooManyAttempts, AccountError.Offline,
    AccountError.NotSignedIn, AccountError.SessionExpired, is AccountError.Unexpected,
    -> SignInErrorPlace.Form
}

private fun SignInError.resource(): StringResource = when (this) {
    SignInError.MissingEmail -> Res.string.account_error_missing_email
    SignInError.MissingPassword -> Res.string.account_error_missing_password
    SignInError.ShortPassword -> Res.string.account_error_short_password
    SignInError.PopupBlocked -> Res.string.account_error_popup_blocked
    SignInError.BrowserNotOpened -> Res.string.account_error_browser_not_opened
    SignInError.BrowserTimedOut -> Res.string.account_error_browser_timed_out
    is SignInError.EmailHasOtherSignIn -> Res.string.account_error_other_sign_in
    is SignInError.Account -> error.resource()
}

/** [AccountError.Unexpected.code] is for developers and stays out of the text. */
internal fun AccountError.resource(): StringResource = when (this) {
    AccountError.WrongCredentials -> Res.string.account_error_wrong_credentials
    AccountError.EmailInUse -> Res.string.account_error_email_in_use
    AccountError.InvalidEmail -> Res.string.account_error_invalid_email
    AccountError.WeakPassword -> Res.string.account_error_weak_password
    AccountError.UserDisabled -> Res.string.account_error_user_disabled
    AccountError.TooManyAttempts -> Res.string.account_error_too_many_attempts
    AccountError.Offline -> Res.string.account_error_offline
    AccountError.NotSignedIn, AccountError.SessionExpired -> Res.string.account_error_expired
    is AccountError.Unexpected -> Res.string.account_error_unexpected
}
