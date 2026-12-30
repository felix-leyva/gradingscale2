package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInUIModelSignOutTest {
    private val signedIn = AccountSession.SignedIn(testAccount(email = "a@b.example"), survivesRestart = true)
    private val service = FakeAccountService(signedIn)

    @Test
    fun `AC-6 signing out ends the window`() = runTest {
        val sut = signInModel(service)

        sut.sendCommand(SignInCommand.SignOut)

        assertEquals(listOf("signOut"), service.calls)
        assertEquals(AccountSession.SignedOut, service.session.value)
        assertEquals(1, sut.finishedEvents())
    }

    /** Also for an error which elsewhere leads to the email form: the account is still there. */
    @Test
    fun `AC-6 a failed sign-out stays, says so and can be tried again`() = runTest {
        listOf(AccountError.Unexpected("sign_out"), AccountError.SessionExpired).forEach { error ->
            service.session.value = signedIn
            service.calls.clear()
            service.signOutResult = error.left()
            val sut = signInModel(service)

            sut.sendCommand(SignInCommand.SignOut)

            val expected = SignInUIState(step = SignInStep.SignedIn, email = "a@b.example", error = SignInError.Account(error))
            assertEquals(expected, sut.uiState.value)
            assertEquals(0, sut.finishedEvents())

            service.signOutResult = Unit.right()
            sut.sendCommand(SignInCommand.SignOut)
            assertEquals(1, sut.finishedEvents())
            assertEquals(listOf("signOut", "signOut"), service.calls)
        }
    }

    @Test
    fun `AC-6 a second tap during the call is ignored`() = runTest {
        val gate = CompletableDeferred<Unit>().also { service.gate = it }
        val sut = signInModel(service)

        sut.sendCommand(SignInCommand.SignOut)
        sut.sendCommand(SignInCommand.SignOut)
        assertEquals(true, sut.uiState.value.isBusy)
        gate.complete(Unit)

        assertEquals(listOf("signOut"), service.calls)
        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `AC-6 a completed sign-in ends the window and does not show the signed-in step`() = runTest {
        val sut = modelAt(SignInStep.EmailSignIn)

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(1, sut.finishedEvents())
        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
    }

    @Test
    fun `AC-6 only the signed-in step signs out`() = runTest {
        val signedOut = FakeAccountService()
        val sut = modelAt(SignInStep.EmailSignIn, signedOut)

        sut.sendCommand(SignInCommand.SignOut)

        assertEquals(emptyList(), signedOut.calls)
        assertEquals(0, sut.finishedEvents())
    }
}
