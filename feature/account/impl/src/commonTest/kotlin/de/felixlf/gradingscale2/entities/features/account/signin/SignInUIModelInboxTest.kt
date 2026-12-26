package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SignInUIModelInboxTest {
    private val unconfirmed = testAccount(isEmailConfirmed = false)

    private fun waitingService() = FakeAccountService(AccountSession.SignedIn(unconfirmed, survivesRestart = true))

    private fun TestScope.waitingModel(service: FakeAccountService) = signInModel(service)

    @Test
    fun `AC-3 a link that was not opened yet says so`() = runTest {
        val service = waitingService().apply { reloadResult = unconfirmed.right() }
        val sut = waitingModel(service)

        sut.sendCommand(SignInCommand.ConfirmLinkOpened)

        assertEquals(SignInNotice.NotConfirmedYet, sut.uiState.value.notice)
        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Earlier), sut.uiState.value.step)
        assertEquals(0, sut.finishedEvents())
    }

    @Test
    fun `AC-3 an opened link finishes once and later taps do nothing`() = runTest {
        val service = waitingService()
        val sut = waitingModel(service)

        sut.sendCommand(SignInCommand.ConfirmLinkOpened)
        sut.sendCommand(SignInCommand.ConfirmLinkOpened)
        sut.sendCommand(SignInCommand.ResendConfirmation)

        assertEquals(listOf("reload"), service.calls)
        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `AC-3 sending again reports it as sent`() = runTest {
        val sut = waitingModel(waitingService())

        sut.sendCommand(SignInCommand.ResendConfirmation)

        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Sent), sut.uiState.value.step)
        assertEquals(SignInNotice.SentAgain, sut.uiState.value.notice)
    }

    @Test
    fun `AC-3 sending again that fails claims nothing`() = runTest {
        val service = waitingService().apply { mailResult = AccountError.Offline.left() }
        val sut = waitingModel(service)

        sut.sendCommand(SignInCommand.ResendConfirmation)

        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Earlier), sut.uiState.value.step)
        assertEquals(SignInError.Account(AccountError.Offline), sut.uiState.value.error)
        assertNull(sut.uiState.value.notice)
    }

    @Test
    fun `AC-3 sending again after a failure clears the error`() = runTest {
        val service = waitingService().apply { mailResult = AccountError.Offline.left() }
        val sut = waitingModel(service)
        sut.sendCommand(SignInCommand.ResendConfirmation)
        service.mailResult = Unit.right()

        sut.sendCommand(SignInCommand.ResendConfirmation)

        assertNull(sut.uiState.value.error)
        assertEquals(SignInNotice.SentAgain, sut.uiState.value.notice)
    }

    @Test
    fun `AC-3 an expired session goes back to signing in`() = runTest {
        listOf(AccountError.SessionExpired, AccountError.NotSignedIn).forEach { error ->
            listOf(SignInCommand.ConfirmLinkOpened, SignInCommand.ResendConfirmation).forEach { command ->
                val service = waitingService().apply {
                    reloadResult = error.left()
                    mailResult = error.left()
                }
                val sut = waitingModel(service)

                sut.sendCommand(command)

                assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
                assertEquals(SignInError.Account(error), sut.uiState.value.error)
                assertEquals("teacher@example.com", sut.uiState.value.email)
            }
        }
    }

    @Test
    fun `AC-3 another address signs out and starts over`() = runTest {
        val service = waitingService()
        val sut = waitingModel(service)

        sut.sendCommand(SignInCommand.UseAnotherAddress)

        assertEquals(listOf("signOut"), service.calls)
        assertEquals(SignInStep.CreateAccount, sut.uiState.value.step)
        assertEquals("", sut.uiState.value.email)
    }

    @Test
    fun `AC-3 a failed sign out stays with the account`() = runTest {
        val service = waitingService().apply { signOutResult = AccountError.Unexpected("account_file").left() }
        val sut = waitingModel(service)

        sut.sendCommand(SignInCommand.UseAnotherAddress)

        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Earlier), sut.uiState.value.step)
        assertEquals("teacher@example.com", sut.uiState.value.email)
        assertEquals(SignInError.Account(AccountError.Unexpected("account_file")), sut.uiState.value.error)
    }
}
