package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SignInUIModelGoogleTest {
    private val service = FakeAccountService(canSignInWithGoogle = true)
    private val atProviders = SignInUIState(step = SignInStep.Providers, canUseGoogle = true)

    @Test
    fun `AC-4 google finishes once without a mail`() = runTest {
        val sut = signInModel(service)

        sut.sendCommand(SignInCommand.ContinueWithGoogle)
        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(listOf("google"), service.calls)
        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `AC-4 a closed dialog leaves the providers as they were`() = runTest {
        service.googleResult = ProviderSignInError.Cancelled.left()
        val sut = signInModel(service)

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(atProviders, sut.uiState.value)
        assertEquals(0, sut.finishedEvents())
    }

    @Test
    fun `AC-4 every error stays on the providers and the next try removes it`() = runTest {
        val sut = signInModel(service)
        mapOf(
            ProviderSignInError.PopupBlocked to SignInError.PopupBlocked,
            ProviderSignInError.EmailHasOtherSignIn("t@example.com") to SignInError.EmailHasOtherSignIn("t@example.com"),
            ProviderSignInError.Failed(AccountError.Offline) to SignInError.Account(AccountError.Offline),
            ProviderSignInError.Failed(AccountError.NotSignedIn) to SignInError.Account(AccountError.NotSignedIn),
            ProviderSignInError.Failed(AccountError.SessionExpired) to SignInError.Account(AccountError.SessionExpired),
        ).forEach { (answer, error) ->
            service.googleResult = answer.left()

            sut.sendCommand(SignInCommand.ContinueWithGoogle)

            assertEquals(atProviders.copy(error = error), sut.uiState.value)
        }
        val dialog = CompletableDeferred<Unit>().also { service.gate = it }

        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(atProviders.copy(isBusy = true), sut.uiState.value)
        dialog.complete(Unit)
    }

    @Test
    fun `AC-4 a second tap while the dialog is open asks once`() = runTest {
        val sut = signInModel(service)
        val dialog = CompletableDeferred<Unit>().also { service.gate = it }

        sut.sendCommand(SignInCommand.ContinueWithGoogle)
        sut.sendCommand(SignInCommand.ContinueWithGoogle)
        sut.sendCommand(SignInCommand.ContinueWithEmail)
        assertEquals(atProviders.copy(isBusy = true), sut.uiState.value)
        dialog.complete(Unit)

        assertEquals(listOf("google"), service.calls)
        assertEquals(false, sut.uiState.value.isBusy)
        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `AC-5 without google the state says so`() = runTest {
        assertEquals(SignInUIState(step = SignInStep.Providers), signInModel(FakeAccountService()).uiState.value)
    }

    @Test
    fun `M2 an expired password account can go back to the providers and use google`() = runTest {
        val expired = FakeAccountService(AccountSession.SignInExpired(testAccount()), canSignInWithGoogle = true)
        val sut = signInModel(expired)
        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
        sut.sendCommand(SignInCommand.SubmitSignIn(""))

        sut.sendCommand(SignInCommand.ShowProviders)
        assertEquals(SignInStep.Providers, sut.uiState.value.step)
        assertNull(sut.uiState.value.error)
        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `M2 a device waiting for a mail finishes once its account is a google one`() = runTest {
        val waiting = FakeAccountService(AccountSession.SignedIn(testAccount(isEmailConfirmed = false), survivesRestart = true))
        waiting.reloadResult = testAccount(provider = AccountProvider.Google).right()
        val sut = signInModel(waiting)
        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Earlier), sut.uiState.value.step)

        sut.sendCommand(SignInCommand.ConfirmLinkOpened)

        assertEquals(listOf("reload"), waiting.calls)
        assertEquals(1, sut.finishedEvents())
    }
}
