package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError

/** Null where no message belongs: a closed dialog, and another way to sign in, which has a step of its own. */
internal fun ProviderSignInError.toSignInError(): SignInError? = when (this) {
    ProviderSignInError.Cancelled, is ProviderSignInError.EmailHasOtherSignIn -> null
    ProviderSignInError.PopupBlocked -> SignInError.PopupBlocked
    ProviderSignInError.BrowserNotOpened -> SignInError.BrowserNotOpened
    ProviderSignInError.BrowserTimedOut -> SignInError.BrowserTimedOut
    is ProviderSignInError.Failed -> SignInError.Account(error)
}
