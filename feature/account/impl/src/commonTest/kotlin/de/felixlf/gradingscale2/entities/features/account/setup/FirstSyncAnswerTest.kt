package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The question, up to the answer the engine gets. */
class FirstSyncAnswerTest {

    @Test
    fun `AC-1 both sides have data, combining is preselected`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Looking, asksBoth)

        val expected = FirstSyncStep.BothHaveData(bothHaveData, usesAccountOnly = false, isAskedAgain = false, changedAgo = 1.minutes)
        assertEquals(expected, run.step)
    }

    @Test
    fun `AC-1 a clock behind the server does not give a negative age`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Asks(bothHaveData.copy(lastChange = NOW + 60_000)))

        assertEquals(0.minutes, assertIs<FirstSyncStep.BothHaveData>(run.step).changedAgo)
    }

    @Test
    fun `AC-4 nothing is sent before the screens are closed`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)

        run.send(FirstSyncCommand.Continue)

        assertEquals(listOf<FirstSyncUIEvent>(FirstSyncUIEvent.LeaveScreens), run.events())
        assertTrue(run.sut.uiState.value.isBusy)
        assertEquals(emptyList<String>(), run.setup.calls)

        run.send(FirstSyncCommand.ScreensLeft, FirstSyncCommand.ScreensLeft)

        assertEquals(listOf("combine"), run.setup.calls)
    }

    @Test
    fun `AC-4 each choice has its own answer`() = runTest {
        val account = FirstSyncTestRun(this)
        account.reach(asksBoth)
        account.send(FirstSyncCommand.ChooseAccountOnly(true))
        account.answer()
        val replace = FirstSyncTestRun(this)
        replace.reach(SyncSetupState.Asks(otherAccount))
        replace.send(FirstSyncCommand.ChooseReplace(true))
        replace.answer()

        assertEquals(listOf("useAccountData"), account.setup.calls)
        assertEquals(listOf("replaceOtherData"), replace.setup.calls)
        assertEquals(listOf<SyncSetupQuestion>(otherAccount), replace.setup.answered)
    }

    @Test
    fun `AC-4 the answer is to the question the teacher saw, not to one which came under the closing window`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)
        run.send(FirstSyncCommand.Continue)

        run.reach(SyncSetupState.Asks(bothHaveData.copy(here = bothHaveData.here.copy(classes = 4))))
        run.send(FirstSyncCommand.ScreensLeft)

        assertEquals(listOf<SyncSetupQuestion>(bothHaveData), run.setup.answered)
    }

    @Test
    fun `AC-4 a window which may be closing answers nothing and shows the question again`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)
        val before = run.sut.uiState.value.presentation

        run.send(FirstSyncCommand.Continue, FirstSyncCommand.MayBeClosing, FirstSyncCommand.ScreensLeft)

        assertEquals(emptyList<String>(), run.setup.calls)
        assertEquals(before + 1, run.sut.uiState.value.presentation)
        assertEquals(false, run.sut.uiState.value.isBusy)
    }

    @Test
    fun `AC-4 while an answer is on its way the choice stays and a second tap does nothing`() = runTest {
        val run = FirstSyncTestRun(this)
        run.setup.gate = CompletableDeferred()
        run.reach(asksBoth)
        run.answer()
        run.events()

        run.reach(SyncSetupState.Looking)
        run.send(FirstSyncCommand.ChooseAccountOnly(true), FirstSyncCommand.Continue)

        assertEquals(false, assertIs<FirstSyncStep.BothHaveData>(run.step).usesAccountOnly)
        assertEquals(emptyList<FirstSyncUIEvent>(), run.events())
        assertEquals(listOf("combine"), run.setup.calls)
    }

    @Test
    fun `AC-5 asked again after an answer to an older question, with the default choice`() = runTest {
        val run = FirstSyncTestRun(this)
        run.setup.answer = SyncSetupAnswer.AskedAgain
        run.reach(SyncSetupState.Asks(otherAccount))
        run.send(FirstSyncCommand.ChooseReplace(true))

        run.answer()

        assertEquals(FirstSyncStep.OtherAccount(otherAccount, replaces = false, isAskedAgain = true), run.step)
    }

    @Test
    fun `AC-5 an answer which returns after a sign-out does not reach the next sign-in`() = runTest {
        val run = FirstSyncTestRun(this)
        val gate = CompletableDeferred<Unit>()
        run.setup.gate = gate
        run.setup.answer = SyncSetupAnswer.AskedAgain
        run.reach(asksBoth)
        run.answer()

        run.reach(SyncSetupState.Off)
        gate.complete(Unit)
        run.reach(SyncSetupState.Looking, asksBoth)

        assertEquals(false, assertIs<FirstSyncStep.BothHaveData>(run.step).isAskedAgain)
    }
}
