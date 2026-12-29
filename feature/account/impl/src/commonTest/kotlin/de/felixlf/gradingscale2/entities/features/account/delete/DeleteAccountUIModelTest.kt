package de.felixlf.gradingscale2.entities.features.account.delete

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A deletion from the first tap to its end. */
class DeleteAccountUIModelTest {
    private var service = signedInWith()
    private var deletion = DeletionFakes(service)

    private fun DeleteAccountUIModel.delete(password: String = "secret123") =
        sendCommand(DeleteAccountCommand.DeleteWithPassword(password))

    private fun use(service: FakeAccountService) {
        this.service = service
        deletion = DeletionFakes(service)
    }

    @Test
    fun `AC-4 it opens with the counts, and keeping is preselected`() = runTest {
        val sut = deletionModel(service, deletion)

        val expected = DeleteAccountUIState(DeleteAccountStep.Confirm, overview = deletion.overview.getOrNull())
        assertEquals(expected, sut.uiState.value)
        assertEquals(listOf("resume", "unfinished?", "count uid-1"), service.calls)
    }

    @Test
    fun `AC-4 the proof is the way of the account, and a password where Google cannot be offered`() = runTest {
        listOf(
            signedInWith(AccountProvider.Password) to SignInProofKind.Password,
            signedInWith(AccountProvider.Google) to SignInProofKind.Google,
            signedInWith(AccountProvider.Google, canSignInWithGoogle = false) to SignInProofKind.Password,
        ).forEach { (account, expected) ->
            use(account)
            assertEquals(expected, deletionModel(service, deletion).uiState.value.proof)
        }
    }

    /** A browser opens the pop-up only then. */
    @Test
    fun `AC-4 Google is asked before the tap returns, and a second tap does nothing`() = runTest {
        use(signedInWith(AccountProvider.Google))
        deletion.deleteGate = CompletableDeferred()
        val sut = deletionModel(service, deletion)
        service.calls.clear()

        sut.sendCommand(DeleteAccountCommand.DeleteWithGoogle)
        assertEquals(listOf("delete removes=false proof=google"), service.calls)
        assertTrue(sut.uiState.value.isBusy)
        sut.sendCommand(DeleteAccountCommand.DeleteWithGoogle)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))

        assertEquals(listOf("delete removes=false proof=google"), service.calls)
        assertFalse(sut.uiState.value.removesLocalData)
    }

    @Test
    fun `AC-4 keeping the data ends without closing the screens`() = runTest {
        val sut = deletionModel(service, deletion)
        service.calls.clear()

        sut.delete()

        assertEquals(listOf("delete removes=false proof=password secret123", "local removes=false"), service.calls)
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Kept, isAccountDeletedNow = true), sut.uiState.value.step)
        assertEquals(emptyList(), sut.sentEvents())
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun `AC-4 the data is removed only after the screens were left`() = runTest {
        val sut = deletionModel(service, deletion)
        service.calls.clear()
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))

        sut.delete()
        assertEquals(listOf("delete removes=true proof=password secret123"), service.calls)
        assertEquals(listOf<DeleteAccountUIEvent>(DeleteAccountUIEvent.LeaveScreens), sut.sentEvents())
        assertTrue(sut.uiState.value.isBusy)
        sut.sendCommand(DeleteAccountCommand.ScreensLeft)

        assertEquals("local removes=true", service.calls.last())
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Removed, isAccountDeletedNow = true), sut.uiState.value.step)
    }

    /** The teacher works on behind a closed window, so the counts of the tap are no longer true. */
    @Test
    fun `AC-4 a window that was closed meanwhile removes nothing`() = runTest {
        val gate = CompletableDeferred<Unit>().also { deletion.deleteGate = it }
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        sut.delete()

        sut.sendCommand(DeleteAccountCommand.Dismissed)
        gate.complete(Unit)

        assertFalse("local removes=true" in service.calls)
        assertEquals(emptyList(), sut.sentEvents())
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun `AC-4 a window that was closed while the screens were closing removes nothing`() = runTest {
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        sut.delete()
        assertEquals(listOf<DeleteAccountUIEvent>(DeleteAccountUIEvent.LeaveScreens), sut.sentEvents())

        sut.sendCommand(DeleteAccountCommand.Dismissed)
        sut.sendCommand(DeleteAccountCommand.ScreensLeft)

        assertFalse(service.calls.any { it.startsWith("local") })
        assertFalse(sut.uiState.value.isBusy)
    }

    /** The account is gone by then, so the question must be the one about the data, and a second tap must work. */
    @Test
    fun `AC-4 a window that may be closing removes nothing and asks again`() = runTest {
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        sut.delete()
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")
        service.session.value = AccountSession.SignedOut

        sut.sendCommand(DeleteAccountCommand.MayBeClosing)

        assertFalse(service.calls.any { it.startsWith("local") })
        assertEquals("count uid-1", service.calls.last())
        assertEquals(DeleteAccountStep.LocalData, sut.uiState.value.step)
        assertFalse(sut.uiState.value.isBusy)

        sut.sendCommand(DeleteAccountCommand.RemoveLocalData)
        sut.sendCommand(DeleteAccountCommand.ScreensLeft)
        assertEquals("local removes=true", service.calls.last())
    }

    @Test
    fun `AC-4 a window that was closed after all asks nothing`() = runTest {
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        sut.delete()

        sut.sendCommand(DeleteAccountCommand.Dismissed)
        sut.sendCommand(DeleteAccountCommand.MayBeClosing)

        assertTrue(service.calls.last().startsWith("delete"))
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun `AC-4 a window that was closed meanwhile still finishes keeping`() = runTest {
        val gate = CompletableDeferred<Unit>().also { deletion.deleteGate = it }
        val sut = deletionModel(service, deletion)
        sut.delete()

        sut.sendCommand(DeleteAccountCommand.Dismissed)
        gate.complete(Unit)

        assertEquals("local removes=false", service.calls.last())
    }

    @Test
    fun `AC-5 without counts or with the data of another account nothing can be removed`() = runTest {
        listOf(None, Some(DeletionFakes.overviewOf(LocalDataOwner.OtherAccount))).forEach { overview ->
            use(signedInWith())
            deletion.overview = overview
            val sut = deletionModel(service, deletion)

            sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
            sut.delete()

            assertTrue("delete removes=false proof=password secret123" in service.calls)
        }
    }

    @Test
    fun `AC-4 an empty password sends nothing`() = runTest {
        val sut = deletionModel(service, deletion)
        service.calls.clear()

        sut.delete(password = "")

        assertEquals(emptyList(), service.calls)
        assertEquals(DeletionMessage.MissingPassword, sut.uiState.value.message)
    }

    @Test
    fun `AC-4 the password is neither in the state nor in the text of the command`() = runTest {
        deletion.deleteGate = CompletableDeferred()
        val sut = deletionModel(service, deletion)

        sut.delete("secret123")

        assertFalse("secret123" in sut.uiState.value.toString())
        assertFalse("secret123" in DeleteAccountCommand.DeleteWithPassword("secret123").toString())
    }

    @Test
    fun `AC-4 a refused proof says that nothing has changed, a closed dialog says nothing`() = runTest {
        val wrong = ConfirmSignInError.Failed(AccountError.WrongCredentials)
        listOf(
            wrong to DeletionMessage.ProofRefused(wrong, isNothingChanged = true),
            ConfirmSignInError.OtherAccount to DeletionMessage.ProofRefused(ConfirmSignInError.OtherAccount, isNothingChanged = true),
            ConfirmSignInError.Cancelled to null,
        ).forEach { (cause, expected) ->
            deletion.deleteResult = DeleteAccountProblem.NotStarted(cause).left()
            val sut = deletionModel(service, deletion)

            sut.delete()

            assertEquals(expected, sut.uiState.value.message)
            assertEquals(DeleteAccountStep.Confirm, sut.uiState.value.step)
        }
    }

    @Test
    fun `AC-4 a proof refused after the beginning never says that nothing has changed`() = runTest {
        val wrong = ConfirmSignInError.Failed(AccountError.WrongCredentials)
        deletion.deleteResult = DeleteAccountProblem.NeedsProof(wrong).left()
        val sut = deletionModel(service, deletion)
        deletion.unfinished = unfinishedAccount(removesLocalData = false, canCancel = true)

        sut.delete()

        assertEquals(DeleteAccountStep.Finish(canCancel = true, asksForProof = true), sut.uiState.value.step)
        assertEquals(DeletionMessage.ProofRefused(wrong, isNothingChanged = false), sut.uiState.value.message)
    }

    /** The record cannot be read: neither "was started" nor "nothing has changed" is known. */
    @Test
    fun `AC-4 a refused proof without a readable record does not say that deleting was started`() = runTest {
        val wrong = ConfirmSignInError.Failed(AccountError.WrongCredentials)
        deletion.deleteResult = DeleteAccountProblem.NeedsProof(wrong).left()
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))

        sut.delete()

        assertEquals(DeleteAccountStep.Confirm, sut.uiState.value.step)
        assertEquals(DeletionMessage.ProofRefused(wrong, isNothingChanged = false), sut.uiState.value.message)
        assertTrue(sut.uiState.value.removesLocalData)
    }

    @Test
    fun `AC-4 a new deletion that the server wants confirmed again has begun`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.NeedsProof(cause = null).left()
        val sut = deletionModel(service, deletion)

        sut.delete()

        assertEquals(DeleteAccountStep.Finish(canCancel = false, asksForProof = true), sut.uiState.value.step)
        assertNull(sut.uiState.value.message)
    }

    @Test
    fun `AC-4 a lost answer becomes an unfinished deletion with the choice made`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.Unfinished(AccountError.Offline).left()
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        deletion.unfinished = unfinishedAccount(removesLocalData = true, canCancel = true)

        sut.delete()

        assertEquals(DeleteAccountStep.Finish(canCancel = true), sut.uiState.value.step)
        assertEquals(DeletionMessage.Failed(AccountError.Offline), sut.uiState.value.message)
        assertTrue(sut.uiState.value.removesLocalData)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun `AC-4 an unfinished deletion is never shown as a new one, also when nobody answers what is open`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.Unfinished(AccountError.Offline).left()
        val sut = deletionModel(service, deletion)

        sut.delete()

        assertEquals(DeleteAccountStep.Finish(canCancel = null), sut.uiState.value.step)
        assertEquals(DeletionMessage.Failed(AccountError.Offline), sut.uiState.value.message)
    }

    @Test
    fun `a failed retry which nobody answers keeps only what was known to be impossible to undo`() = runTest {
        listOf(false to false, true to null, null to null).forEach { (before, after) ->
            deletion.unfinished = unfinishedAccount(canCancel = before)
            deletion.deleteResult = DeleteAccountProblem.Unfinished(AccountError.Offline).left()
            val sut = deletionModel(service, deletion)
            deletion.unfinished = null

            sut.sendCommand(DeleteAccountCommand.FinishDeleting)

            assertEquals(DeleteAccountStep.Finish(canCancel = after), sut.uiState.value.step, "$before")
        }
    }

    @Test
    fun `AC-4 a sign-in that ended in between asks for a new one`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.Unfinished(AccountError.SessionExpired).left()
        val sut = deletionModel(service, deletion)
        deletion.unfinished = UnfinishedDeletion.SignInLost("uid-1")

        sut.delete()

        assertEquals(DeleteAccountStep.SignInLost, sut.uiState.value.step)
        assertNull(sut.uiState.value.message)
    }

    @Test
    fun `AC-4 what an earlier account left is asked first`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.EarlierDataFirst.left()
        val sut = deletionModel(service, deletion)
        deletion.unfinished = UnfinishedDeletion.LocalData("earlier")

        sut.delete()

        assertEquals(DeleteAccountStep.LocalData, sut.uiState.value.step)
        assertEquals("count earlier", service.calls.last())
    }

    /** The start job was faster. */
    @Test
    fun `AC-4 when nothing is left to ask, the deletion is offered again without an error`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.EarlierDataFirst.left()
        val sut = deletionModel(service, deletion)

        sut.delete()

        assertEquals(DeleteAccountStep.Confirm, sut.uiState.value.step)
        assertNull(sut.uiState.value.message)
    }

    @Test
    fun `AC-4 the local part that failed can be tried again, but says that the account is gone`() = runTest {
        deletion.localResult = LocalDeletionResult.Failed
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        sut.delete()
        sut.sendCommand(DeleteAccountCommand.ScreensLeft)
        assertEquals(DeleteAccountStep.LocalDataFailed(removes = true), sut.uiState.value.step)
        deletion.localResult = LocalDeletionResult.Done

        sut.sendCommand(DeleteAccountCommand.RemoveLocalData)
        sut.sendCommand(DeleteAccountCommand.RemoveLocalData)
        sut.sendCommand(DeleteAccountCommand.ScreensLeft)

        assertEquals(2, service.calls.count { it == "local removes=true" })
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Removed, isAccountDeletedNow = false), sut.uiState.value.step)
    }

    @Test
    fun `AC-4 the wait for the browser is shown and can be given up while busy`() = runTest {
        use(signedInWith(AccountProvider.Google))
        deletion.deleteGate = CompletableDeferred()
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.DeleteWithGoogle)
        service.browserSignIn.value = BrowserSignIn("47 82")
        assertEquals("47 82", sut.uiState.value.browserCode)

        sut.sendCommand(DeleteAccountCommand.OpenBrowserAgain)
        sut.sendCommand(DeleteAccountCommand.CancelBrowser)

        assertEquals(listOf("openBrowserAgain", "cancelBrowserSignIn"), service.calls.takeLast(2))
    }
}
