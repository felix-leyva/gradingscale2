package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInUIModelOpeningTest {
    @Test
    fun `AC-2 it loads while the session is restoring and ignores commands`() = runTest {
        val service = FakeAccountService(AccountSession.Restoring)
        val sut = signInModel(service)

        sut.sendCommand(SignInCommand.ContinueWithEmail)
        assertEquals(SignInStep.Loading, sut.uiState.value.step)

        service.session.value = AccountSession.SignInExpired(testAccount(email = "a@b.example"))
        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
        assertEquals("a@b.example", sut.uiState.value.email)
        assertEquals(0, sut.finishedEvents())
    }

    @Test
    fun `AC-2 a later session change does not move the form`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.CreateAccount, service)

        service.session.value = AccountSession.SignInExpired(testAccount())

        assertEquals(SignInStep.CreateAccount, sut.uiState.value.step)
        assertEquals("teacher@example.com", sut.uiState.value.email)
    }

    @Test
    fun `AC-2 it finishes at once for a confirmed account`() = runTest {
        val sut = signInModel(FakeAccountService(AccountSession.SignedIn(testAccount(), survivesRestart = true)))

        assertEquals(1, sut.finishedEvents())
    }
}
