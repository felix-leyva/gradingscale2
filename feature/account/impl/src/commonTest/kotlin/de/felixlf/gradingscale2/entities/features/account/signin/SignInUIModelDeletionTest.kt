package de.felixlf.gradingscale2.entities.features.account.signin

import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class SignInUIModelDeletionTest {
    private val halfDeleted = unfinishedAccount(removesLocalData = false, canCancel = false)

    private fun signedIn(isEmailConfirmed: Boolean = true) =
        FakeAccountService(AccountSession.SignedIn(testAccount(isEmailConfirmed = isEmailConfirmed), survivesRestart = true))

    private fun SignInUIModel.sentEvents() = generateSequence { events.tryReceive().getOrNull() }.toList()

    @Test
    fun `AC-4 deleting is asked for from the inbox, once`() = runTest {
        val sut = signInModel(signedIn(isEmailConfirmed = false), canDeleteAccount = true)

        sut.sendCommand(SignInCommand.DeleteAccount)
        sut.sendCommand(SignInCommand.DeleteAccount)

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.DeleteAccount), sut.sentEvents())
    }

    /** The account itself is in the panel (#121). */
    @Test
    fun `a confirmed account cannot ask for it here`() = runTest {
        val sut = signInModel(signedIn(), canDeleteAccount = true)

        sut.sendCommand(SignInCommand.DeleteAccount)

        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `AC-4 without a server for it deleting is neither offered nor taken`() = runTest {
        val sut = signInModel(signedIn(), canDeleteAccount = false)

        sut.sendCommand(SignInCommand.DeleteAccount)

        assertFalse(sut.uiState.value.canDeleteAccount)
        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `AC-4 nobody signed in cannot ask for it`() = runTest {
        val sut = signInModel(FakeAccountService(), canDeleteAccount = true)

        sut.sendCommand(SignInCommand.DeleteAccount)

        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `AC-4 opening with a half-deleted account leads to its deletion`() = runTest {
        val service = signedIn()
        val deletion = DeletionFakes(service).apply { unfinished = halfDeleted }

        val sut = signInModel(service, deletion)

        assertEquals(listOf("resume", "unfinished?"), service.calls)
        // Longer than the delete window: missing a deletion of another device would let the teacher into the account.
        assertEquals(listOf(12.seconds), deletion.patiences)
        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.DeleteAccount), sut.sentEvents())
    }

    @Test
    fun `AC-4 a silent server does not hide the deletion that this device has stored`() = runTest {
        val service = signedIn()
        val deletion = DeletionFakes(service).apply {
            unfinished = halfDeleted
            isServerSilent = true
        }
        val sut = signInModel(service, deletion)

        advanceTimeBy(15_000)
        runCurrent()

        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.DeleteAccount), sut.sentEvents())
    }

    /** Data left by another account must not keep this teacher from signing out. */
    @Test
    fun `AC-4 a question about the data on the device does not take the window over`() = runTest {
        val service = signedIn()
        val deletion = DeletionFakes(service).apply { unfinished = UnfinishedDeletion.LocalData("someone else") }

        val sut = signInModel(service, deletion)

        assertEquals(SignInStep.SignedIn, sut.uiState.value.step)
        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `AC-4 with an expired sign-in the window signs in and asks nothing first`() = runTest {
        val service = FakeAccountService(AccountSession.SignInExpired(testAccount()))
        val deletion = DeletionFakes(service).apply { unfinished = UnfinishedDeletion.SignInLost("uid-1") }

        val sut = signInModel(service, deletion)

        assertEquals(SignInStep.EmailSignIn, sut.uiState.value.step)
        assertEquals(emptyList(), service.calls)
    }

    @Test
    fun `AC-4 the marker is found before a confirmation mail is sent`() = runTest {
        val service = FakeAccountService(canSignInWithGoogle = true).apply { signInResult = testAccount(isEmailConfirmed = false).right() }
        val deletion = DeletionFakes(service).apply { unfinished = halfDeleted }
        listOf(SignInCommand.SubmitSignIn("password1"), SignInCommand.ContinueWithGoogle).forEach { command ->
            service.calls.clear()
            service.session.value = AccountSession.SignedOut
            val sut = signInModel(service, deletion).apply {
                sendCommand(SignInCommand.ContinueWithEmail)
                sendCommand(SignInCommand.SetEmail("teacher@example.com"))
            }

            sut.sendCommand(command)

            assertFalse("mail" in service.calls, "${service.calls}")
            assertEquals(listOf<SignInUIEvent>(SignInUIEvent.DeleteAccount), sut.sentEvents())
        }
    }

    @Test
    fun `AC-4 a new account is not checked`() = runTest {
        val service = FakeAccountService()
        val sut = signInModel(service, DeletionFakes(service)).apply {
            sendCommand(SignInCommand.ShowCreateAccount)
            sendCommand(SignInCommand.SetEmail("teacher@example.com"))
        }

        sut.sendCommand(SignInCommand.SubmitCreateAccount("password1"))

        assertEquals(listOf("create teacher@example.com", "mail"), service.calls)
    }

    @Test
    fun `AC-4 a server without an answer holds a sign-in up for 15 seconds at most`() = runTest {
        val service = FakeAccountService()
        val deletion = DeletionFakes(service).apply {
            unfinished = halfDeleted
            checkGate = CompletableDeferred()
        }
        val sut = signInModel(service, deletion).apply {
            sendCommand(SignInCommand.ContinueWithEmail)
            sendCommand(SignInCommand.SetEmail("teacher@example.com"))
        }

        sut.sendCommand(SignInCommand.SubmitSignIn("password1"))
        advanceTimeBy(14_999)
        assertEquals(true, sut.uiState.value.isBusy)
        advanceTimeBy(1)
        runCurrent()

        assertEquals(false, sut.uiState.value.isBusy)
        assertEquals(listOf<SignInUIEvent>(SignInUIEvent.Finished), sut.sentEvents())
    }
}
