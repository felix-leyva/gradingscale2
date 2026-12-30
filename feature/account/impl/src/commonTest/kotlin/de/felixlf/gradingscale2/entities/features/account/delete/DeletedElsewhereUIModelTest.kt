package de.felixlf.gradingscale2.entities.features.account.delete

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "Your account was deleted" (v2 10). The app opens it, so nothing may go without a choice and a tap. */
class DeletedElsewhereUIModelTest {
    private data class Opened(val service: FakeAccountService, val model: DeleteAccountUIModelImpl)

    private fun removals(service: FakeAccountService) = service.calls.filter { it.startsWith("local") }

    private fun TestScope.opened(
        session: AccountSession = AccountSession.SignedOut,
        prepare: DeletionFakes.() -> Unit = {},
    ): Opened {
        val service = FakeAccountService(session)
        val deletion = DeletionFakes(service).apply {
            unfinished = UnfinishedDeletion.LocalData("uid-1", isDeletedElsewhere = true)
            overview = Some(DeletionFakes.overviewOf(LocalDataOwner.ThisAccount))
            prepare()
        }
        return Opened(service, deletionModel(service, deletion))
    }

    @Test
    fun `opening changes nothing and keeping is chosen`() = runTest {
        val (service, sut) = opened()

        assertEquals(DeleteAccountStep.DeletedElsewhere, sut.uiState.value.step)
        assertFalse(sut.uiState.value.removesLocalData)
        assertEquals(emptyList(), removals(service))

        sut.sendCommand(DeleteAccountCommand.ContinueAsChosen)
        assertEquals(listOf("local removes=false"), removals(service))
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Kept, isAccountDeletedNow = false), sut.uiState.value.step)
    }

    @Test
    fun `choosing alone removes nothing, and the tap waits for the screens`() = runTest {
        val (service, sut) = opened()
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        assertTrue(sut.uiState.value.removesLocalData)
        sut.sendCommand(DeleteAccountCommand.ContinueAsChosen)

        assertEquals(listOf<DeleteAccountUIEvent>(DeleteAccountUIEvent.LeaveScreens), sut.sentEvents())
        assertEquals(emptyList(), removals(service))

        sut.sendCommand(DeleteAccountCommand.ScreensLeft)
        assertEquals(listOf("local removes=true"), removals(service))
        assertEquals(DeleteAccountStep.Done(LocalDataEnd.Removed, isAccountDeletedNow = false), sut.uiState.value.step)
    }

    @Test
    fun `a window that closes or may be closing removes nothing`() = runTest {
        listOf(DeleteAccountCommand.MayBeClosing, DeleteAccountCommand.Dismissed).forEach { closing ->
            val (service, sut) = opened()
            sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
            sut.sendCommand(DeleteAccountCommand.ContinueAsChosen)
            sut.sendCommand(closing)
            sut.sendCommand(DeleteAccountCommand.ScreensLeft)

            assertEquals(emptyList(), removals(service), "$closing")
        }
    }

    @Test
    fun `data that cannot be read can only be kept`() = runTest {
        val (service, sut) = opened { overview = None }
        sut.sendCommand(DeleteAccountCommand.ChooseLocalData(removes = true))
        sut.sendCommand(DeleteAccountCommand.ContinueAsChosen)

        assertEquals(listOf("local removes=false"), removals(service))
    }

    @Test
    fun `what is left of the own sign-in ends when the window opens`() = runTest {
        val sessions = listOf(AccountSession.SignedIn(testAccount(), survivesRestart = true), AccountSession.SignInExpired(testAccount()))
        sessions.forEach { session ->
            val (service, sut) = opened(session)
            assertEquals(DeleteAccountStep.DeletedElsewhere, sut.uiState.value.step)
            assertEquals(AccountSession.SignedOut, service.session.value)
            assertEquals(emptyList(), removals(service))
        }
    }

    @Test
    fun `whoever else is signed in stays, and is told of an earlier account`() = runTest {
        val session = AccountSession.SignedIn(testAccount().copy(uid = "uid-2"), survivesRestart = true)
        val (service, sut) = opened(session)

        assertEquals(DeleteAccountStep.LocalData, sut.uiState.value.step)
        assertEquals(OtherSession.SignedIn, sut.uiState.value.otherSession)
        assertEquals(session, service.session.value)
    }

    @Test
    fun `a question that became void by now ends without asking`() = runTest {
        val (service, _) = opened {
            overview = Some(DeletionFakes.overviewOf(LocalDataOwner.OtherAccount))
            localResult = LocalDeletionResult.OtherAccount
        }
        assertEquals(listOf("local removes=false"), removals(service))
    }
}
