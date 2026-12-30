package de.felixlf.gradingscale2.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.models.account.AccountError
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInErrorPlaceTest {
    @Test
    fun everyErrorIsShownAtItsFieldOrBelowTheForm() {
        val expected = mapOf(
            SignInError.MissingEmail to SignInErrorPlace.Email,
            SignInError.MissingPassword to SignInErrorPlace.Password,
            SignInError.ShortPassword to SignInErrorPlace.Password,
            SignInError.PopupBlocked to SignInErrorPlace.Form,
            SignInError.BrowserNotOpened to SignInErrorPlace.Form,
            SignInError.BrowserTimedOut to SignInErrorPlace.Form,
            SignInError.Account(AccountError.InvalidEmail) to SignInErrorPlace.Email,
            SignInError.Account(AccountError.EmailInUse) to SignInErrorPlace.Email,
            SignInError.Account(AccountError.WrongCredentials) to SignInErrorPlace.Password,
            SignInError.Account(AccountError.WeakPassword) to SignInErrorPlace.Password,
            SignInError.Account(AccountError.UserDisabled) to SignInErrorPlace.Form,
            SignInError.Account(AccountError.TooManyAttempts) to SignInErrorPlace.Form,
            SignInError.Account(AccountError.Offline) to SignInErrorPlace.Form,
            SignInError.Account(AccountError.NotSignedIn) to SignInErrorPlace.Form,
            SignInError.Account(AccountError.SessionExpired) to SignInErrorPlace.Form,
            SignInError.Account(AccountError.NotATestAccount) to SignInErrorPlace.Form,
            SignInError.Account(AccountError.Unexpected("X")) to SignInErrorPlace.Form,
        )

        assertEquals(expected, expected.keys.associateWith { it.place() })
    }
}
