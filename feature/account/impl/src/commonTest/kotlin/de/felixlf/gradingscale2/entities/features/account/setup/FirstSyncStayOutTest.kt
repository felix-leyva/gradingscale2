package de.felixlf.gradingscale2.entities.features.account.setup

import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Cancel, "Go back", swiping the window away and an answer which could not be carried out. */
class FirstSyncStayOutTest {
    private val offline = SyncSetupState.NotNow(SetupObstacle.Offline)

    private fun FirstSyncTestRun.answerOffline() {
        setup.answer = SyncSetupAnswer.NotNow
        val gate = CompletableDeferred<Unit>()
        setup.gate = gate
        reach(asksBoth)
        answer()
        reach(offline)
        gate.complete(Unit)
    }

    @Test
    fun `AC-3 cancel and go back are the sign-out, with no answer`() = runTest {
        val cancel = FirstSyncTestRun(this)
        cancel.reach(asksBoth)
        cancel.send(FirstSyncCommand.Cancel)
        val goBack = FirstSyncTestRun(this)
        goBack.reach(SyncSetupState.Asks(otherAccount))
        goBack.send(FirstSyncCommand.Continue)

        listOf(cancel, goBack).forEach {
            assertEquals(1, it.signOuts)
            assertEquals(emptyList<String>(), it.setup.calls)
            assertEquals(FirstSyncStep.Hidden, it.step)
        }
    }

    @Test
    fun `AC-3 swiping away before the answer is sent signs out`() = runTest {
        val before = FirstSyncTestRun(this)
        before.reach(asksBoth)
        before.send(FirstSyncCommand.Dismissed)
        val leaving = FirstSyncTestRun(this)
        leaving.reach(asksBoth)
        leaving.send(FirstSyncCommand.Continue, FirstSyncCommand.Dismissed, FirstSyncCommand.ScreensLeft)

        listOf(before, leaving).forEach {
            assertEquals(1, it.signOuts)
            assertEquals(emptyList<String>(), it.setup.calls)
        }
    }

    @Test
    fun `AC-4 swiping away after the answer is sent only hides the window`() = runTest {
        val run = FirstSyncTestRun(this)
        run.setup.gate = CompletableDeferred()
        run.reach(asksBoth)
        run.answer()

        run.send(FirstSyncCommand.Dismissed, FirstSyncCommand.Cancel)

        assertEquals(FirstSyncStep.Hidden, run.step)
        assertEquals(0, run.signOuts)
    }

    @Test
    fun `AC-3 a failed sign-out brings the window back with the error`() = runTest {
        val run = FirstSyncTestRun(this)
        run.signOutResult = AccountError.Offline.left()
        run.reach(asksBoth)
        val before = run.sut.uiState.value.presentation

        run.send(FirstSyncCommand.Dismissed)

        assertTrue(run.sut.uiState.value.hasSignOutFailed)
        assertEquals(before + 1, run.sut.uiState.value.presentation)
        assertIs<FirstSyncStep.BothHaveData>(run.step)
    }

    @Test
    fun `AC-5 nothing changed stays while the engine tries again, until try again`() = runTest {
        val run = FirstSyncTestRun(this)
        run.answerOffline()

        run.reach(SyncSetupState.Looking, asksBoth)
        assertEquals(FirstSyncStep.NothingChanged(SetupObstacle.Offline), run.step)

        run.send(FirstSyncCommand.TryAgain)
        assertEquals(listOf("combine", "retry"), run.setup.calls)
        assertIs<FirstSyncStep.BothHaveData>(run.step)
    }

    @Test
    fun `AC-5 an obstacle before any answer is not shown`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Looking, offline, SyncSetupState.NotNow(SetupObstacle.Paused(SyncPause.APP_TOO_OLD)))

        assertEquals(FirstSyncStep.Hidden, run.step)
    }

    @Test
    fun `AC-5 after close no question until the teacher does something about the account`() = runTest {
        val run = FirstSyncTestRun(this)
        run.answerOffline()
        run.send(FirstSyncCommand.Close)

        run.reach(SyncSetupState.Looking, asksBoth)
        assertEquals(FirstSyncStep.Hidden, run.step)

        run.send(FirstSyncCommand.Allow(false), FirstSyncCommand.Allow(true))
        assertIs<FirstSyncStep.BothHaveData>(run.step)
    }

    @Test
    fun `AC-5 after close a new sign-in asks again`() = runTest {
        val run = FirstSyncTestRun(this)
        run.answerOffline()
        run.send(FirstSyncCommand.Dismissed)

        run.reach(SyncSetupState.Off, SyncSetupState.Looking, asksBoth)

        assertIs<FirstSyncStep.BothHaveData>(run.step)
        assertEquals(0, run.signOuts)
    }
}
