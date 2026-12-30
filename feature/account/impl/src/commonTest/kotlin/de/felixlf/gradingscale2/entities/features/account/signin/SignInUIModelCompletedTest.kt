package de.felixlf.gradingscale2.entities.features.account.signin

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInUIModelCompletedTest {
    @Test
    fun `AC-6 a completed sign-in ends the window and does not show the signed-in step`() = runTest {
        val sut = modelAt(SignInStep.EmailSignIn)

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))

        assertEquals(1, sut.finishedEvents())
        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
    }
}
