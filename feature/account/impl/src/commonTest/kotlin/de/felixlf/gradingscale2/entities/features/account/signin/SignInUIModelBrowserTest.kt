package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Google on desktop, where the sign-in waits for the browser (#105). */
class SignInUIModelBrowserTest {
    private val service = FakeAccountService(canSignInWithGoogle = true)

    @Test
    fun `AC-4 the code of the port is shown while it waits and goes with it`() = runTest {
        val wait = CompletableDeferred<Unit>().also { service.gate = it }
        service.googleResult = ProviderSignInError.Cancelled.left()
        val sut = signInModel(service)
        sut.sendCommand(SignInCommand.ContinueWithGoogle)

        service.browserSignIn.value = BrowserSignIn("47 82")
        assertEquals("47 82", sut.uiState.value.browserCode)
        assertEquals(true, sut.uiState.value.isBusy)

        service.browserSignIn.value = null
        wait.complete(Unit)

        assertNull(sut.uiState.value.browserCode)
        assertEquals(false, sut.uiState.value.isBusy)
        assertNull(sut.uiState.value.error)
    }

    @Test
    fun `AC-4 the page again and cancel reach the port while busy, other commands do not`() = runTest {
        service.gate = CompletableDeferred()
        val sut = signInModel(service)
        sut.sendCommand(SignInCommand.ContinueWithGoogle)
        service.browserSignIn.value = BrowserSignIn("47 82")

        sut.sendCommand(SignInCommand.ContinueWithEmail)
        sut.sendCommand(SignInCommand.OpenBrowserAgain)
        sut.sendCommand(SignInCommand.ContinueWithGoogle)
        sut.sendCommand(SignInCommand.CancelBrowserSignIn)

        assertEquals(listOf("google", "openBrowserAgain", "cancelBrowserSignIn"), service.calls)
        assertEquals(SignInStep.Providers, sut.uiState.value.step)
    }

    @Test
    fun `AC-1 a browser which does not open or answer is said on the providers`() = runTest {
        val sut = signInModel(service)

        mapOf(
            ProviderSignInError.BrowserNotOpened to SignInError.BrowserNotOpened,
            ProviderSignInError.BrowserTimedOut to SignInError.BrowserTimedOut,
        ).forEach { (answer, error) ->
            service.googleResult = answer.left()

            sut.sendCommand(SignInCommand.ContinueWithGoogle)

            assertEquals(SignInUIState(step = SignInStep.Providers, canUseGoogle = true, error = error), sut.uiState.value)
        }
        assertEquals(0, sut.finishedEvents())
    }
}
