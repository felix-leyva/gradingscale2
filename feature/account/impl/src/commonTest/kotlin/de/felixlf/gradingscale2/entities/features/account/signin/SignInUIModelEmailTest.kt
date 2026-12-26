package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignInUIModelEmailTest {
    private val unconfirmed = testAccount(email = "stored@example.com", isEmailConfirmed = false)

    @Test
    fun `AC-3 signing in to a confirmed account finishes without a mail`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.EmailSignIn, service)
        sut.sendCommand(SignInCommand.SetEmail("  teacher@example.com "))

        sut.sendCommand(SignInCommand.SubmitSignIn(" pass word "))

        assertEquals(listOf("signIn teacher@example.com"), service.calls)
        assertEquals(listOf(" pass word "), service.passwords)
        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `AC-3 signing in to an unconfirmed account sends the link again`() = runTest {
        val service = FakeAccountService().apply { signInResult = unconfirmed.right() }
        val sut = modelAt(SignInStep.EmailSignIn, service)

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(listOf("signIn teacher@example.com", "mail"), service.calls)
        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Sent), sut.uiState.value.step)
        assertEquals("stored@example.com", sut.uiState.value.email)
        assertEquals(0, sut.finishedEvents())
    }

    @Test
    fun `AC-3 a failed mail is never reported as sent`() = runTest {
        val service = FakeAccountService().apply { mailResult = AccountError.TooManyAttempts.left() }
        val sut = modelAt(SignInStep.CreateAccount, service)

        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))

        assertEquals(SignInStep.CheckInbox(ConfirmationMail.NotSent), sut.uiState.value.step)
        assertEquals(SignInError.Account(AccountError.TooManyAttempts), sut.uiState.value.error)
        assertEquals(false, sut.uiState.value.isBusy)
    }

    @Test
    fun `AC-3 a session that is gone when the mail is sent goes back to signing in`() = runTest {
        val service = FakeAccountService().apply { mailResult = AccountError.SessionExpired.left() }
        val sut = modelAt(SignInStep.CreateAccount, service)

        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))

        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
        assertEquals(SignInError.Account(AccountError.SessionExpired), sut.uiState.value.error)
    }

    @Test
    fun `AC-3 a refused sign in keeps the form and the address`() = runTest {
        listOf(AccountError.WrongCredentials, AccountError.Offline, AccountError.UserDisabled).forEach { error ->
            val service = FakeAccountService().apply { signInResult = error.left() }
            val sut = modelAt(SignInStep.EmailSignIn, service)

            sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

            assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
            assertEquals("teacher@example.com", sut.uiState.value.email)
            assertEquals(SignInError.Account(error), sut.uiState.value.error)
            assertEquals(false, sut.uiState.value.isBusy)
        }
    }

    @Test
    fun `AC-3 a missing address or password makes no call`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.EmailSignIn, service)

        sut.sendCommand(SignInCommand.SubmitSignIn(""))
        assertEquals(SignInError.MissingPassword, sut.uiState.value.error)

        sut.sendCommand(SignInCommand.SetEmail("   "))
        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))
        assertEquals(SignInError.MissingEmail, sut.uiState.value.error)
        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))
        sut.sendCommand(SignInCommand.SubmitPasswordReset)

        assertTrue(service.calls.isEmpty())
    }

    @Test
    fun `AC-3 a new password needs 8 characters`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.CreateAccount, service)

        sut.sendCommand(SignInCommand.SubmitCreateAccount(""))
        assertEquals(SignInError.MissingPassword, sut.uiState.value.error)
        sut.sendCommand(SignInCommand.SubmitCreateAccount("1234567"))
        assertEquals(SignInError.ShortPassword, sut.uiState.value.error)
        assertTrue(service.calls.isEmpty())

        sut.sendCommand(SignInCommand.SubmitCreateAccount("12345678"))

        assertEquals(listOf("create teacher@example.com", "mail"), service.calls)
        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Sent), sut.uiState.value.step)
        assertNull(sut.uiState.value.error)
    }

    @Test
    fun `AC-3 an address in use keeps the create form and changing step clears the error`() = runTest {
        val service = FakeAccountService().apply { createResult = AccountError.EmailInUse.left() }
        val sut = modelAt(SignInStep.CreateAccount, service)

        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))
        assertEquals(SignInStep.CreateAccount, sut.uiState.value.step)
        assertEquals(SignInError.Account(AccountError.EmailInUse), sut.uiState.value.error)

        sut.sendCommand(SignInCommand.ShowSignIn)

        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
        assertNull(sut.uiState.value.error)
    }

    @Test
    fun `AC-3 a password reset answers the same for every address`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.ForgotPassword, service)
        sut.sendCommand(SignInCommand.SetEmail(" who@example.com "))

        sut.sendCommand(SignInCommand.SubmitPasswordReset)

        assertEquals(listOf("reset who@example.com"), service.calls)
        assertEquals(SignInStep.ResetSent, sut.uiState.value.step)
        assertEquals("who@example.com", sut.uiState.value.email)
    }

    @Test
    fun `AC-3 a failed password reset stays on the form`() = runTest {
        val service = FakeAccountService().apply { resetResult = AccountError.Offline.left() }
        val sut = modelAt(SignInStep.ForgotPassword, service)

        sut.sendCommand(SignInCommand.SubmitPasswordReset)

        assertEquals(SignInStep.ForgotPassword, sut.uiState.value.step)
        assertEquals(SignInError.Account(AccountError.Offline), sut.uiState.value.error)
    }
}
