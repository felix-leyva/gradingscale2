package de.felixlf.gradingscale2.entities.features.account.delete

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes.Companion.shareIds
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes.Companion.sharedItems
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The box that says whether the shared items go with the account. */
@OptIn(ExperimentalCoroutinesApi::class)
class StopSharingUIModelTest {
    private val service = signedInWith()
    private val deletion = DeletionFakes(service).apply { offersSharing = true }
    private val nothingShown = SharesChoice.Stop(persistentSetOf())

    private fun DeleteAccountUIModel.delete() = sendCommand(DeleteAccountCommand.DeleteWithPassword("secret123"))

    private fun DeleteAccountUIModel.tick(stops: Boolean) = sendCommand(DeleteAccountCommand.ChooseShares(stops))

    @Test
    fun `AC-1 without sharing there is no box and nothing is asked for`() = runTest {
        deletion.offersSharing = false
        deletion.shared = sharedItems(2)
        val sut = deletionModel(service, deletion)

        sut.delete()

        assertNull(sut.uiState.value.shares)
        assertEquals(emptyList(), service.calls.filter { it.startsWith("shares") })
        assertEquals(listOf<SharesChoice>(nothingShown), deletion.sentShares)
    }

    @Test
    fun `AC-1 the box is there only for shared items, and ticked`() = runTest {
        listOf(0 to null, 1 to SharesOffer(shareIds(1)), 2 to SharesOffer(shareIds(2))).forEach { (count, expected) ->
            deletion.shared = sharedItems(count)

            val sut = deletionModel(service, deletion)

            assertEquals(expected, sut.uiState.value.shares)
        }
    }

    @Test
    fun `AC-1 a list that fails is not shown as nothing shared`() = runTest {
        deletion.shared = SharingError.Unreachable.left()

        val sut = deletionModel(service, deletion)

        assertEquals(SharesOffer(shown = null), sut.uiState.value.shares)
        sut.delete()
        assertEquals(listOf<SharesChoice>(nothingShown), deletion.sentShares)
    }

    @Test
    fun `AC-1 a list without an answer is waited for 5 seconds`() = runTest {
        deletion.sharesGate = CompletableDeferred()
        val sut = deletionModel(service, deletion)

        advanceTimeBy(4_999)
        assertEquals(DeleteAccountStep.Loading, sut.uiState.value.step)
        advanceTimeBy(2)

        assertEquals(DeleteAccountStep.Confirm, sut.uiState.value.step)
        assertEquals(SharesOffer(shown = null), sut.uiState.value.shares)
    }

    @Test
    fun `AC-3 what was ticked at the tap reaches the deletion`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.deleteResult = DeleteAccountProblem.NotStored.left()
        val sut = deletionModel(service, deletion)

        sut.tick(stops = false)
        sut.delete()
        sut.tick(stops = true)
        sut.delete()

        assertEquals(listOf(SharesChoice.Keep, SharesChoice.Stop(shareIds(2))), deletion.sentShares)
    }

    @Test
    fun `AC-3 the box cannot be changed while the deletion runs`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.deleteGate = CompletableDeferred()
        val sut = deletionModel(service, deletion)
        sut.delete()

        sut.tick(stops = false)

        assertEquals(SharesOffer(shareIds(2), stops = true), sut.uiState.value.shares)
    }

    @Test
    fun `AC-5 an unfinished deletion starts with the stored choice`() = runTest {
        deletion.shared = sharedItems(2)
        listOf(SharesChoice.Keep to false, SharesChoice.Stop(shareIds(1)) to true, null to true).forEach { (stored, ticked) ->
            deletion.unfinished = unfinishedAccount(shares = stored)

            val sut = deletionModel(service, deletion)

            assertEquals(SharesOffer(shareIds(2), stops = ticked), sut.uiState.value.shares)
        }
    }

    @Test
    fun `4b-1 once the online part is done there is no box and the stored choice is sent`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.unfinished = unfinishedAccount(shares = SharesChoice.Keep, isSharesOpen = false)
        val sut = deletionModel(service, deletion)
        service.calls.clear()

        sut.tick(stops = true)
        sut.sendCommand(DeleteAccountCommand.FinishDeleting)

        assertNull(sut.uiState.value.shares)
        assertEquals(listOf<SharesChoice>(SharesChoice.Keep), deletion.sentShares)
        assertEquals(emptyList(), service.calls.filter { it.startsWith("shares") })
    }

    @Test
    fun `4b-1 a login that wants a new sign-in after the online part takes the box away`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.deleteResult = DeleteAccountProblem.NeedsProof(cause = null, settledShares = SharesChoice.Keep).left()
        val sut = deletionModel(service, deletion)
        sut.tick(stops = false)

        sut.delete()
        assertNull(sut.uiState.value.shares)
        sut.delete()

        assertEquals(listOf<SharesChoice>(SharesChoice.Keep, SharesChoice.Keep), deletion.sentShares)
    }

    @Test
    fun `AC-4 a proof that is wanted before the online part is done leaves the box as it was`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.deleteResult = DeleteAccountProblem.NeedsProof(cause = null).left()
        val sut = deletionModel(service, deletion)
        sut.tick(stops = false)

        sut.delete()

        assertEquals(SharesOffer(shareIds(2), stops = false), sut.uiState.value.shares)
    }

    @Test
    fun `4b-1 a choice that can no longer change is taken back and said`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.deleteResult = DeleteAccountProblem.SharesSettled(SharesChoice.Keep).left()
        val sut = deletionModel(service, deletion)

        sut.delete()

        assertNull(sut.uiState.value.shares)
        assertEquals(DeletionMessage.SharesSettled, sut.uiState.value.message)
        assertEquals(DeleteAccountStep.Finish(canCancel = false), sut.uiState.value.step)
        deletion.deleteResult = Unit.right()
        sut.sendCommand(DeleteAccountCommand.FinishDeleting)
        assertEquals(SharesChoice.Keep, deletion.sentShares.last())
    }

    @Test
    fun `4b-2 an item that was not shown is asked about, and nothing goes on without a tap`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.SharesToConfirm(shareIds(1)).left()
        val sut = deletionModel(service, deletion)
        assertNull(sut.uiState.value.shares)

        sut.delete()

        assertEquals(SharesOffer(shareIds(1)), sut.uiState.value.shares)
        assertEquals(DeletionMessage.SharesChanged, sut.uiState.value.message)
        assertEquals(DeleteAccountStep.Finish(canCancel = false), sut.uiState.value.step)
        assertEquals(1, deletion.sentShares.size)
        deletion.deleteResult = Unit.right()
        sut.sendCommand(DeleteAccountCommand.FinishDeleting)
        assertEquals(SharesChoice.Stop(shareIds(1)), deletion.sentShares.last())
    }

    @Test
    fun `4b-2 a settled choice gives way to the box and to a proof that carries none`() = runTest {
        listOf(
            DeleteAccountProblem.SharesToConfirm(shareIds(1)) to SharesChoice.Keep,
            DeleteAccountProblem.NeedsProof(cause = null) to nothingShown,
        ).forEach { (problem, expected) ->
            deletion.unfinished = unfinishedAccount(shares = SharesChoice.Keep, isSharesOpen = false)
            deletion.deleteResult = problem.left()
            val sut = deletionModel(service, deletion)
            sut.sendCommand(DeleteAccountCommand.FinishDeleting)

            sut.tick(stops = false)
            sut.sendCommand(DeleteAccountCommand.FinishDeleting)

            assertEquals(expected, deletion.sentShares.last())
        }
    }

    @Test
    fun `4b-2 the box that follows a settled choice can be left ticked`() = runTest {
        deletion.unfinished = unfinishedAccount(shares = SharesChoice.Keep, isSharesOpen = false)
        deletion.deleteResult = DeleteAccountProblem.SharesToConfirm(shareIds(1)).left()
        val sut = deletionModel(service, deletion)

        sut.sendCommand(DeleteAccountCommand.FinishDeleting)
        sut.sendCommand(DeleteAccountCommand.FinishDeleting)

        assertEquals(SharesChoice.Stop(shareIds(1)), deletion.sentShares.last())
    }

    @Test
    fun `AC-4 what could not be removed is counted again, and unticking goes on`() = runTest {
        deletion.shared = sharedItems(2)
        deletion.deleteResult = DeleteAccountProblem.SharesNotStopped.left()
        val sut = deletionModel(service, deletion)
        deletion.shared = sharedItems(2)
        deletion.unfinished = unfinishedAccount(shares = SharesChoice.Stop(shareIds(2)), canCancel = true)
        deletion.shared = sharedItems(1)

        sut.delete()

        assertEquals(SharesOffer(shareIds(1)), sut.uiState.value.shares)
        assertEquals(DeletionMessage.SharesNotStopped, sut.uiState.value.message)
        assertEquals(DeleteAccountStep.Finish(canCancel = false), sut.uiState.value.step)
        deletion.deleteResult = Unit.right()
        sut.tick(stops = false)
        sut.sendCommand(DeleteAccountCommand.FinishDeleting)
        assertEquals(SharesChoice.Keep, deletion.sentShares.last())
    }

    @Test
    fun `AC-4 where no box is left, nothing says to untick it`() = runTest {
        deletion.deleteResult = DeleteAccountProblem.SharesNotStopped.left()
        val sut = deletionModel(service, deletion)

        sut.delete()

        assertNull(sut.uiState.value.shares)
        assertEquals(DeletionMessage.Failed(AccountError.Unexpected("shares-not-stopped")), sut.uiState.value.message)
    }
}
