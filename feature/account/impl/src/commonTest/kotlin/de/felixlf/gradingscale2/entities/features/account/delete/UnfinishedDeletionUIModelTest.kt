package de.felixlf.gradingscale2.entities.features.account.delete

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** A window that opens on a deletion which stopped somewhere. */
class UnfinishedDeletionUIModelTest {
    private var service = signedInWith()
    private var deletion = DeletionFakes(service)

    private fun signedOut(session: AccountSession = AccountSession.SignedOut) {
        service = FakeAccountService(session)
        deletion = DeletionFakes(service)
    }

    @Test
    fun `AC-4 the stored choice is preselected and no proof is asked at first`() = runTest {
        deletion.unfinished = unfinishedAccount(removesLocalData = true, canCancel = false)
        val sut = deletionModel(service, deletion)
        assertEquals(DeleteAccountStep.Finish(canCancel = false), sut.uiState.value.step)
        assertTrue(sut.uiState.value.removesLocalData)

        sut.sendCommand(DeleteAccountCommand.FinishDeleting)

        assertTrue("delete removes=true proof=none" in service.calls)
    }

    @Test
    fun `without an answer about the marker nothing is cancelled, and finishing goes on as before`() = runTest {
        deletion.unfinished = unfinishedAccount(removesLocalData = true, canCancel = null)
        val sut = deletionModel(service, deletion)
        assertEquals(DeleteAccountStep.Finish(canCancel = null), sut.uiState.value.step)

        sut.sendCommand(DeleteAccountCommand.CancelDeletion)
        sut.sendCommand(DeleteAccountCommand.FinishDeleting)

        assertEquals(0, service.calls.count { it == "cancel" })
        assertTrue("delete removes=true proof=none" in service.calls)
    }

    @Test
    fun `the window gives the server 3 seconds to say whether deleting has begun`() = runTest {
        deletionModel(service, deletion)

        assertEquals(listOf(3.seconds), deletion.patiences)
    }

    @Test
    fun `AC-4 the server can still ask for a proof, which then goes on`() = runTest {
        deletion.unfinished = unfinishedAccount(removesLocalData = false, canCancel = true)
        deletion.deleteResult = DeleteAccountProblem.NeedsProof(cause = null).left()
        val sut = deletionModel(service, deletion)

        sut.sendCommand(DeleteAccountCommand.FinishDeleting)
        assertEquals(DeleteAccountStep.Finish(canCancel = true, asksForProof = true), sut.uiState.value.step)
        assertNull(sut.uiState.value.message)
        sut.sendCommand(DeleteAccountCommand.DeleteWithPassword("secret123"))

        assertEquals("delete removes=false proof=password secret123", service.calls.last())
    }

    @Test
    fun `AC-4 signing out is the way out for a forgotten password`() = runTest {
        deletion.unfinished = unfinishedAccount(removesLocalData = false, canCancel = false)
        val sut = deletionModel(service, deletion)

        sut.sendCommand(DeleteAccountCommand.SignOut)

        assertEquals("signOut", service.calls.last())
        assertEquals(listOf<DeleteAccountUIEvent>(DeleteAccountUIEvent.Finished), sut.sentEvents())
    }

    @Test
    fun `AC-4 cancelling has three answers`() = runTest {
        deletion.unfinished = unfinishedAccount(removesLocalData = false, canCancel = true)
        listOf(
            CancelDeletionResult.Cancelled to (DeleteAccountStep.Cancelled to null),
            CancelDeletionResult.TooLate to (DeleteAccountStep.Finish(canCancel = false) to DeletionMessage.TooLateToCancel),
            CancelDeletionResult.Unknown to (DeleteAccountStep.Finish(canCancel = true) to DeletionMessage.NoAnswerToCancel),
        ).forEach { (result, expected) ->
            deletion.cancelResult = result
            val sut = deletionModel(service, deletion)

            sut.sendCommand(DeleteAccountCommand.CancelDeletion)

            assertEquals(expected, sut.uiState.value.step to sut.uiState.value.message)
        }
    }

    @Test
    fun `AC-4 what the server has begun cannot be cancelled`() = runTest {
        deletion.unfinished = unfinishedAccount(removesLocalData = false, canCancel = false)
        val sut = deletionModel(service, deletion)

        sut.sendCommand(DeleteAccountCommand.CancelDeletion)

        assertEquals(0, service.calls.count { it == "cancel" })
    }

    /** Otherwise the app would go on asking for a sign-in to an account that is gone. */
    @Test
    fun `4b-1 saying that the account is gone ends the expired sign-in and asks about the data`() = runTest {
        signedOut(AccountSession.SignInExpired(testAccount()))
        deletion.unfinished = UnfinishedDeletion.SignInLost("uid-1")
        val sut = deletionModel(service, deletion)
        assertEquals(DeleteAccountStep.SignInLost, sut.uiState.value.step)
        service.calls.clear()
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")

        sut.sendCommand(DeleteAccountCommand.AccountIsGone)

        assertEquals(listOf("gone", "resume", "unfinished?", "signOut", "count uid-1"), service.calls)
        assertEquals(DeleteAccountStep.LocalData, sut.uiState.value.step)
    }

    @Test
    fun `4b-1 when that is not taken, the window stays and says so`() = runTest {
        signedOut(AccountSession.SignInExpired(testAccount()))
        deletion.unfinished = UnfinishedDeletion.SignInLost("uid-1")
        deletion.goneResult = None
        val sut = deletionModel(service, deletion)

        sut.sendCommand(DeleteAccountCommand.AccountIsGone)

        assertEquals(DeleteAccountStep.SignInLost, sut.uiState.value.step)
        assertEquals(DeletionMessage.Failed(AccountError.Unexpected("not-confirmed")), sut.uiState.value.message)
        assertEquals(0, service.calls.count { it == "signOut" })
    }

    @Test
    fun `AC-4 data that was left is kept without closing screens and removed after closing them`() = runTest {
        signedOut()
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")
        val keeps = deletionModel(service, deletion)
        keeps.sendCommand(DeleteAccountCommand.KeepLocalData)
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Kept, isAccountDeletedNow = false), keeps.uiState.value.step)
        assertEquals(emptyList(), keeps.sentEvents())

        val removes = deletionModel(service, deletion)
        removes.sendCommand(DeleteAccountCommand.RemoveLocalData)
        assertEquals("count uid-1", service.calls.last())
        assertEquals(listOf<DeleteAccountUIEvent>(DeleteAccountUIEvent.LeaveScreens), removes.sentEvents())
        removes.sendCommand(DeleteAccountCommand.ScreensLeft)
        assertEquals("local removes=true", service.calls.last())
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Removed, isAccountDeletedNow = false), removes.uiState.value.step)
    }

    @Test
    fun `AC-5 without counts nothing can be removed, only read again`() = runTest {
        signedOut()
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")
        deletion.overview = None
        val sut = deletionModel(service, deletion)

        sut.sendCommand(DeleteAccountCommand.RemoveLocalData)
        assertEquals(emptyList(), sut.sentEvents())
        deletion.overview = Some(DeletionFakes.overviewOf(LocalDataOwner.NoAccount, rubrics = 4))
        sut.sendCommand(DeleteAccountCommand.ReadAgain)

        assertEquals(4, sut.uiState.value.overview?.counts?.rubrics)
        assertTrue(sut.uiState.value.canRemove)
    }

    @Test
    fun `AC-5 data of another account ends the deletion without a question`() = runTest {
        signedOut()
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")
        deletion.overview = Some(DeletionFakes.overviewOf(LocalDataOwner.OtherAccount))
        deletion.localResult = LocalDeletionResult.OtherAccount

        val sut = deletionModel(service, deletion)

        assertEquals("local removes=false", service.calls.last())
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.OtherAccounts, isAccountDeletedNow = false), sut.uiState.value.step)
    }

    /** "The account is already deleted" was wrong: the teacher is signed in to it. */
    @Test
    fun `AC-4 a signed-in account is deleted, not taken for gone`() = runTest {
        deletion.unfinished = UnfinishedDeletion.LocalData("uid-1")

        assertEquals(DeleteAccountStep.Confirm, deletionModel(service, deletion).uiState.value.step)
    }

    @Test
    fun `AC-4 data that an earlier account left is told apart from the account of now`() = runTest {
        listOf(
            AccountSession.SignedOut to null,
            AccountSession.SignInExpired(testAccount()) to OtherSession.Expired,
            AccountSession.SignInExpired(account = null) to OtherSession.Expired,
            AccountSession.SignedIn(testAccount(), survivesRestart = true) to OtherSession.SignedIn,
        ).forEach { (session, expected) ->
            signedOut(session)
            deletion.unfinished = UnfinishedDeletion.LocalData("earlier")

            val sut = deletionModel(service, deletion)

            assertEquals(DeleteAccountStep.LocalData, sut.uiState.value.step)
            assertEquals(expected, sut.uiState.value.otherSession)
        }
    }

    @Test
    fun `AC-4 after the data of an earlier account the own deletion can be opened, but does not open by itself`() = runTest {
        deletion.unfinished = UnfinishedDeletion.LocalData("earlier")
        val sut = deletionModel(service, deletion)
        sut.sendCommand(DeleteAccountCommand.KeepLocalData)
        deletion.unfinished = null
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Kept, isAccountDeletedNow = false), sut.uiState.value.step)
        assertEquals(OtherSession.SignedIn, sut.uiState.value.otherSession)

        sut.sendCommand(DeleteAccountCommand.ReadAgain)

        assertEquals(DeleteAccountStep.Confirm, sut.uiState.value.step)
        assertNull(sut.uiState.value.otherSession)
        assertEquals("count uid-1", service.calls.last())
    }

    @Test
    fun `AC-4 a restored window with nothing to ask closes`() = runTest {
        signedOut()

        val sut = deletionModel(service, deletion)

        assertEquals(listOf<DeleteAccountUIEvent>(DeleteAccountUIEvent.Finished), sut.sentEvents())
    }
}
