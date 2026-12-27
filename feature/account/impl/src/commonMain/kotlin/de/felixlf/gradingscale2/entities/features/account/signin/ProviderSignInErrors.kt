package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError

/** Null for a dialog that the teacher closed: they know, so nothing is shown. */
internal fun ProviderSignInError.toSignInError(): SignInError? = when (this) {
    ProviderSignInError.Cancelled -> null
    ProviderSignInError.PopupBlocked -> SignInError.PopupBlocked
    ProviderSignInError.BrowserNotOpened -> SignInError.BrowserNotOpened
    ProviderSignInError.BrowserTimedOut -> SignInError.BrowserTimedOut
    is ProviderSignInError.EmailHasOtherSignIn -> SignInError.EmailHasOtherSignIn(email)
    is ProviderSignInError.Failed -> SignInError.Account(error)
}
