package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInUIModelBusyTest {
    @Test
    fun `AC-3 a second tap or a step change during a call is ignored`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.EmailSignIn, service)
        val gate = CompletableDeferred<Unit>().also { service.gate = it }

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))
        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))
        sut.sendCommand(SignInCommand.ShowCreateAccount)

        assertEquals(true, sut.uiState.value.isBusy)
        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
        assertEquals(listOf("signIn teacher@example.com"), service.calls)

        gate.complete(Unit)

        assertEquals(false, sut.uiState.value.isBusy)
        assertEquals(1, sut.finishedEvents())
    }

    @Test
    fun `AC-2 creating an account stays busy until its mail was tried`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.CreateAccount, service)
        val creating = CompletableDeferred<Unit>().also { service.gate = it }
        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))

        val mailing = CompletableDeferred<Unit>().also { service.gate = it }
        creating.complete(Unit)

        assertEquals(listOf("create teacher@example.com", "mail"), service.calls)
        assertEquals(true, sut.uiState.value.isBusy)

        mailing.complete(Unit)

        assertEquals(false, sut.uiState.value.isBusy)
        assertEquals(SignInStep.CheckInbox(ConfirmationMail.Sent), sut.uiState.value.step)
    }

    @Test
    fun `AC-3 typing during a call does not change the address it names`() = runTest {
        listOf(
            SignInStep.CreateAccount to SignInCommand.SubmitCreateAccount("password1"),
            SignInStep.ForgotPassword to SignInCommand.SubmitPasswordReset,
        ).forEach { (step, submit) ->
            val service = FakeAccountService()
            val sut = modelAt(step, service)
            val gate = CompletableDeferred<Unit>().also { service.gate = it }
            sut.sendCommand(submit)

            sut.sendCommand(SignInCommand.SetEmail("other@example.com"))
            gate.complete(Unit)

            assertEquals("teacher@example.com", sut.uiState.value.email)
        }
    }

    @Test
    fun `AC-2 the finished event is waiting when busy ends`() = runTest {
        val service = FakeAccountService()
        val sut = modelAt(SignInStep.EmailSignIn, service)
        val gate = CompletableDeferred<Unit>().also { service.gate = it }
        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))
        var wasWaiting: Boolean? = null
        backgroundScope.launch(RunInPlace) {
            sut.uiState.first { !it.isBusy }
            wasWaiting = sut.events.tryReceive().isSuccess
        }

        gate.complete(Unit)

        assertEquals(true, wasWaiting)
    }

    /** Resumes inside the state update itself, so the test sees what was already true at that moment. */
    private object RunInPlace : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
    }
}
