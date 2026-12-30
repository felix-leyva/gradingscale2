package de.felixlf.gradingscale2.entities.features.account.panel

import arrow.core.None
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutLoss
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Signing out with "Remove": the data goes only for what was named and confirmed in a window that is still open. */
@OptIn(ExperimentalCoroutinesApi::class)
class PanelSignOutRemovalTest {
    private val loss = SignOutLoss(unsentChanges = 2, isServerUnchecked = true)
    private val firstRemoval = SignOutData.Remove(SignOutLoss())

    private val AccountPanelUIModel.signOut get() = uiState.value.signOut

    private fun TestScope.asked(run: PanelTestRun): AccountPanelUIModel {
        val sut = run.open()
        runCurrent()
        sut.sendCommand(AccountPanelCommand.AskSignOut)
        runCurrent()
        return sut
    }

    /** Up to the moment in which the screens are closing. */
    private fun TestScope.removing(run: PanelTestRun): AccountPanelUIModel = asked(run).also {
        it.sendCommand(AccountPanelCommand.ChooseLocalData(removes = true))
        it.sendCommand(AccountPanelCommand.SignOut)
        runCurrent()
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.LeaveScreens), it.sentEvents())
    }

    private fun TestScope.send(sut: AccountPanelUIModel, command: AccountPanelCommand) {
        sut.sendCommand(command)
        runCurrent()
    }

    private fun TestScope.refused(problem: SignOutProblem): Pair<PanelTestRun, AccountPanelUIModel> {
        val run = PanelTestRun(this)
        run.signOutResult = problem.left()
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)
        return run to sut
    }

    @Test
    fun `AC3_1 keeping is preselected`() = runTest {
        assertEquals(PanelSignOut(SignOutStep.Choice(canRemove = true, removes = false)), asked(PanelTestRun(this)).signOut)
    }

    private fun TestScope.assertNoChoice(run: PanelTestRun) {
        val sut = asked(run)
        assertEquals(SignOutStep.Choice(canRemove = false), sut.signOut?.step)

        send(sut, AccountPanelCommand.ChooseLocalData(removes = true))
        send(sut, AccountPanelCommand.SignOut)

        assertEquals(listOf<SignOutData>(SignOutData.Keep), run.signOuts)
    }

    @Test
    fun `AC3_2 data that is not this account's cannot be removed`() = runTest {
        listOf(LocalDataOwner.NoAccount, LocalDataOwner.OtherAccount).forEach { owner ->
            assertNoChoice(PanelTestRun(this).apply { overview = Some(DeletionFakes.overviewOf(owner)) })
        }
        assertNoChoice(PanelTestRun(this).apply { overview = None })
    }

    @Test
    fun `AC3_2 the owner is asked for the account of the session`() = runTest {
        val run = PanelTestRun(this)
        asked(run)
        assertEquals(listOf("uid-1"), run.overviewsAskedFor)
    }

    @Test
    fun `AC3_2 an expired sign-in without its account cannot remove`() = runTest {
        assertNoChoice(PanelTestRun(this, AccountSession.SignInExpired(null)))
    }

    @Test
    fun `AC3_2 an open deletion leaves no choice, on this device or found on the server`() = runTest {
        assertNoChoice(
            PanelTestRun(this).apply {
                record.record.value = PendingAccountDeletion("uid-2", removesLocalData = true, stage = AccountDeletionStage.Local)
            },
        )
        assertNoChoice(PanelTestRun(this).apply { deletion.unfinished = unfinishedAccount() })
    }

    @Test
    fun `AC3_4 nothing is called before the screens are left, and then once`() = runTest {
        val run = PanelTestRun(this).apply { signOutGate = CompletableDeferred() }
        val sut = removing(run)
        assertEquals(emptyList(), run.signOuts)
        assertTrue(sut.uiState.value.isBusy)

        send(sut, AccountPanelCommand.ScreensLeft)
        send(sut, AccountPanelCommand.SignOut)
        assertEquals(listOf<SignOutData>(firstRemoval), run.signOuts)

        run.signOutGate?.complete(Unit)
        runCurrent()
        assertEquals(listOf<SignOutData>(firstRemoval), run.signOuts)
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.Finished), sut.sentEvents())
    }

    @Test
    fun `AC3_4 a choice taken back keeps the data`() = runTest {
        val run = PanelTestRun(this)
        val sut = asked(run)
        send(sut, AccountPanelCommand.ChooseLocalData(removes = true))
        send(sut, AccountPanelCommand.ChooseLocalData(removes = false))
        send(sut, AccountPanelCommand.SignOut)
        assertEquals(listOf<SignOutData>(SignOutData.Keep), run.signOuts)
    }

    @Test
    fun `AC3_4 the choice cannot change during the call`() = runTest {
        val sut = removing(PanelTestRun(this))
        send(sut, AccountPanelCommand.ChooseLocalData(removes = false))
        assertEquals(SignOutStep.Choice(canRemove = true, removes = true), sut.signOut?.step)
    }

    @Test
    fun `AC3_4 a window closed before the call calls nothing`() = runTest {
        val run = PanelTestRun(this)
        val sut = removing(run)
        send(sut, AccountPanelCommand.Dismissed)
        send(sut, AccountPanelCommand.ScreensLeft)

        assertEquals(emptyList(), run.signOuts)
        assertNull(sut.signOut)
        assertFalse(sut.uiState.value.isBusy)
    }

    @Test
    fun `AC3_4 a tap on a window that was just closed starts nothing`() = runTest {
        val run = PanelTestRun(this)
        val sut = asked(run)
        send(sut, AccountPanelCommand.ChooseLocalData(removes = true))
        send(sut, AccountPanelCommand.Dismissed)
        send(sut, AccountPanelCommand.SignOut)
        send(sut, AccountPanelCommand.ScreensLeft)

        assertEquals(emptyList(), sut.sentEvents())
        assertEquals(emptyList(), run.signOuts)
    }

    @Test
    fun `AC3_4 a window that may be closing removes nothing and asks again`() = runTest {
        val run = PanelTestRun(this)
        val sut = removing(run)
        send(sut, AccountPanelCommand.MayBeClosing)

        assertEquals(emptyList(), run.signOuts)
        assertEquals(PanelSignOut(SignOutStep.Choice(canRemove = true, removes = true)), sut.signOut)
    }

    @Test
    fun `AC3_4 closed during the call the window comes back with the answer, and can then be closed`() = runTest {
        val run = PanelTestRun(this).apply {
            signOutGate = CompletableDeferred()
            signOutResult = SignOutProblem.MayLose(loss).left()
        }
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)
        send(sut, AccountPanelCommand.Dismissed)
        run.signOutGate?.complete(Unit)
        runCurrent()

        assertEquals(PanelSignOut(SignOutStep.MayLose(loss), reopensWindow = true), sut.signOut)
        assertEquals(listOf<SignOutData>(firstRemoval), run.signOuts)

        send(sut, AccountPanelCommand.Dismissed)
        assertEquals(false, sut.signOut?.reopensWindow)
    }

    @Test
    fun `AC3_4 the window that came back can go on`() = runTest {
        val run = PanelTestRun(this).apply {
            signOutGate = CompletableDeferred()
            signOutResult = SignOutProblem.MayLose(loss).left()
        }
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)
        send(sut, AccountPanelCommand.Dismissed)
        run.signOutGate?.complete(Unit)
        runCurrent()

        send(sut, AccountPanelCommand.SignOutAndLose(loss))
        send(sut, AccountPanelCommand.ScreensLeft)
        assertEquals(listOf<SignOutData>(firstRemoval, SignOutData.Remove(loss)), run.signOuts)
    }

    @Test
    fun `AC3_5 what would be lost is asked, and only a tap there passes exactly that on`() = runTest {
        val (run, sut) = refused(SignOutProblem.MayLose(loss))
        assertEquals(PanelSignOut(SignOutStep.MayLose(loss)), sut.signOut)

        send(sut, AccountPanelCommand.SignOut)
        send(sut, AccountPanelCommand.SignOutAndLose(loss.copy(unsentChanges = 1)))
        send(sut, AccountPanelCommand.SignOutAndLose(loss.copy(unsentChanges = 3)))
        assertEquals(emptyList(), sut.sentEvents())

        run.signOutResult = SignOutResult.Done.right()
        send(sut, AccountPanelCommand.SignOutAndLose(loss))
        assertEquals(1, run.signOuts.size)
        send(sut, AccountPanelCommand.ScreensLeft)

        assertEquals(listOf<SignOutData>(firstRemoval, SignOutData.Remove(loss)), run.signOuts)
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.LeaveScreens, AccountPanelUIEvent.Finished), sut.sentEvents())
    }

    @Test
    fun `AC3_5 a larger loss asks again and does not take the old agreement`() = runTest {
        val larger = loss.copy(unsentChanges = 5, hasOldAppData = true)
        val (run, sut) = refused(SignOutProblem.MayLose(loss))
        run.signOutResult = SignOutProblem.MayLose(larger).left()
        send(sut, AccountPanelCommand.SignOutAndLose(loss))
        send(sut, AccountPanelCommand.ScreensLeft)
        assertEquals(SignOutStep.MayLose(larger), sut.signOut?.step)

        send(sut, AccountPanelCommand.SignOutAndLose(loss))
        send(sut, AccountPanelCommand.ScreensLeft)
        assertEquals(2, run.signOuts.size)
    }

    @Test
    fun `AC3_5 from the second question the data can be kept, or nothing done`() = runTest {
        val (run, sut) = refused(SignOutProblem.MayLose(loss))
        send(sut, AccountPanelCommand.StaySignedIn)
        assertNull(sut.signOut)
        assertEquals(1, run.signOuts.size)

        val (other, second) = refused(SignOutProblem.MayLose(loss))
        other.signOutResult = SignOutResult.Done.right()
        send(second, AccountPanelCommand.SignOutAndKeep)
        assertEquals(listOf<SignOutData>(firstRemoval, SignOutData.Keep), other.signOuts)
    }

    @Test
    fun `AC3_6 without an online copy the data can only be kept`() = runTest {
        val (run, sut) = refused(SignOutProblem.NotOnServer)
        assertEquals(SignOutStep.OnlyKeep(OnlyKeepReason.NotOnServer), sut.signOut?.step)

        send(sut, AccountPanelCommand.SignOut)
        send(sut, AccountPanelCommand.SignOutAndLose(SignOutLoss()))
        assertEquals(1, run.signOuts.size)

        send(sut, AccountPanelCommand.SignOutAndKeep)
        assertEquals(listOf<SignOutData>(firstRemoval, SignOutData.Keep), run.signOuts)
    }

    @Test
    fun `AC3_6 an account being deleted keeps the data, and the panel then leads to finishing it`() = runTest {
        val (_, sut) = refused(SignOutProblem.AccountDeleted)
        assertEquals(SignOutStep.OnlyKeep(OnlyKeepReason.AccountBeingDeleted), sut.signOut?.step)

        send(sut, AccountPanelCommand.StaySignedIn)
        assertEquals(PanelStateCard.DeletionOpen, sut.uiState.value.card)
    }

    @Test
    fun `AC3_6 an account that is gone or can be finished leads to the delete window, once`() = runTest {
        listOf(LoginState.Gone, LoginState.Exists).forEach { answer ->
            val run = PanelTestRun(this).apply {
                signOutResult = SignOutProblem.AccountDeleted.left()
                loginState = answer
            }
            val sut = removing(run)
            send(sut, AccountPanelCommand.ScreensLeft)

            assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenDeletion), sut.sentEvents(), "$answer")
        }
    }

    /** The question of the app then ends the session, which must not close the window before the answer. */
    @Test
    fun `AC3_6 the end of the session while the server is asked closes nothing`() = runTest {
        val run = PanelTestRun(this).apply {
            signOutResult = SignOutProblem.AccountDeleted.left()
            loginState = LoginState.Gone
            loginGate = CompletableDeferred()
        }
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)
        run.service.session.value = AccountSession.SignedOut
        runCurrent()
        assertEquals(true, sut.signOut?.isRunning)
        assertEquals(emptyList(), sut.sentEvents())

        run.loginGate?.complete(Unit)
        runCurrent()
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.OpenDeletion), sut.sentEvents())
    }

    @Test
    fun `AC3_6 a window closed meanwhile comes back instead of opening another one`() = runTest {
        val run = PanelTestRun(this).apply {
            signOutResult = SignOutProblem.AccountDeleted.left()
            loginState = LoginState.Exists
            loginGate = CompletableDeferred()
        }
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)
        send(sut, AccountPanelCommand.Dismissed)
        run.loginGate?.complete(Unit)
        runCurrent()

        assertEquals(SignOutStep.OnlyKeep(OnlyKeepReason.AccountBeingDeleted), sut.signOut?.step)
        assertEquals(true, sut.signOut?.reopensWindow)
        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `AC3_6 signed out with the data still here is said before the window closes`() = runTest {
        val run = PanelTestRun(this).apply { signOutResult = SignOutResult.DataKept.right() }
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)

        assertEquals(AccountSession.SignedOut, run.service.session.value)
        assertEquals(AccountPanelUIState(signOut = PanelSignOut(SignOutStep.DataKept)), sut.uiState.value)
        assertTrue(sut.uiState.value.isShown)
        assertEquals(emptyList(), sut.sentEvents())

        send(sut, AccountPanelCommand.Close)
        assertEquals(listOf<AccountPanelUIEvent>(AccountPanelUIEvent.Finished), sut.sentEvents())
    }

    @Test
    fun `AC3_6 a session that ended during a refused removal says that the data is still here`() = runTest {
        val run = PanelTestRun(this).apply {
            signOutGate = CompletableDeferred()
            signOutResult = notSignedOut.left()
        }
        val sut = removing(run)
        send(sut, AccountPanelCommand.ScreensLeft)
        run.service.session.value = AccountSession.SignedOut
        run.signOutGate?.complete(Unit)
        runCurrent()

        assertEquals(SignOutStep.DataKept, sut.signOut?.step)
        assertEquals(emptyList(), sut.sentEvents())
    }

    @Test
    fun `a removal that could not sign out says so and keeps the choice`() = runTest {
        val (_, sut) = refused(notSignedOut)
        assertEquals(PanelSignOut(SignOutStep.Choice(canRemove = true, removes = true), hasFailed = true), sut.signOut)
    }

    @Test
    fun `the amber sentence knows how many changes wait`() = runTest {
        val run = PanelTestRun(this).apply { sync.status.value = sync.status.value.copy(waitingChanges = 5) }
        assertEquals(5, asked(run).uiState.value.waitingChanges)
    }
}
