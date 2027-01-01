package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The terms for students' data (#476): accepting them, putting them off, and the questions before and after them. */
class FirstSyncTermsTest {
    private val terms = SyncSetupQuestion.AcceptTerms("uid-1")
    private val termsAfterReplace = terms.copy(after = otherAccount)
    private val asksTerms = SyncSetupState.Asks(terms)
    private val termsStep = FirstSyncStep.StudentDataTerms(terms, isAskedAgain = false)
    private val termsStepAfterReplace = FirstSyncStep.StudentDataTerms(termsAfterReplace, isAskedAgain = false)

    /** The engine answers [answer] and stands at [next] then. */
    private fun FirstSyncTestRun.answerLeadsTo(answer: SyncSetupAnswer, next: SyncSetupState) {
        val gate = CompletableDeferred<Unit>()
        setup.answer = answer
        setup.gate = gate
        answer()
        reach(SyncSetupState.Looking, next)
        gate.complete(Unit)
        setup.gate = null
    }

    private fun FirstSyncTestRun.replaceLeadsToTerms() {
        send(FirstSyncCommand.ChooseReplace(true))
        answerLeadsTo(SyncSetupAnswer.AnotherQuestion, SyncSetupState.Asks(termsAfterReplace))
    }

    private fun FirstSyncTestRun.openAndCloseAccountWindow() =
        send(FirstSyncCommand.AccountWindowOpen(true), FirstSyncCommand.AccountWindowOpen(false))

    private fun FirstSyncTestRun.assertNothingSent() {
        assertEquals(emptyList<String>(), setup.calls)
        assertEquals(0, signOuts)
    }

    @Test
    fun `accepting is sent once the screens are closed and shows the progress`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Looking, asksTerms)
        assertEquals<FirstSyncStep>(termsStep, run.step)

        run.send(FirstSyncCommand.Continue)
        assertEquals(listOf<FirstSyncUIEvent>(FirstSyncUIEvent.LeaveScreens), run.events())
        run.assertNothingSent()
        run.send(FirstSyncCommand.ScreensLeft)
        run.reach(settingUp(SetupDirection.Upload))

        assertEquals(listOf("acceptTerms"), run.setup.calls)
        assertEquals(listOf<SyncSetupQuestion>(terms), run.setup.answered)
        assertIs<FirstSyncStep.Progress>(run.step)
    }

    @Test
    fun `the step stays and is busy while the acceptance is on its way`() = runTest {
        val run = FirstSyncTestRun(this)
        run.setup.gate = CompletableDeferred()
        run.reach(asksTerms)
        run.answer()

        run.reach(SyncSetupState.Looking)

        assertEquals<FirstSyncStep>(termsStep, run.step)
        assertTrue(run.sut.uiState.value.isBusy)
    }

    @Test
    fun `not now and swiping away keep the teacher signed in and answer nothing`() = runTest {
        listOf(FirstSyncCommand.NotNow, FirstSyncCommand.Dismissed).forEach { command ->
            val run = FirstSyncTestRun(this)
            run.reach(asksTerms)

            run.send(command)

            assertEquals(FirstSyncStep.Hidden, run.step, "$command")
            run.assertNothingSent()
            run.openAndCloseAccountWindow()
            assertEquals<FirstSyncStep>(termsStep, run.step, "$command")
        }
    }

    @Test
    fun `not now while the screens close takes the acceptance back`() = runTest {
        listOf(FirstSyncCommand.NotNow, FirstSyncCommand.Dismissed).forEach { command ->
            val run = FirstSyncTestRun(this)
            run.reach(asksTerms)

            run.send(FirstSyncCommand.Continue, command, FirstSyncCommand.ScreensLeft)

            run.assertNothingSent()
            assertEquals(FirstSyncStep.Hidden, run.step, "$command")
            assertFalse(run.sut.uiState.value.isBusy, "$command")
        }
    }

    @Test
    fun `not now after the acceptance is sent brings the window back`() = runTest {
        listOf(FirstSyncCommand.NotNow, FirstSyncCommand.Dismissed).forEach { command ->
            val run = FirstSyncTestRun(this)
            run.setup.gate = CompletableDeferred()
            run.reach(asksTerms)
            run.answer()
            val before = run.sut.uiState.value.presentation

            run.send(command)

            assertEquals<FirstSyncStep>(termsStep, run.step, "$command")
            assertTrue(run.sut.uiState.value.isBusy, "$command")
            assertEquals(before + 1, run.sut.uiState.value.presentation, "$command")
            assertEquals(0, run.signOuts, "$command")
        }
    }

    @Test
    fun `not now does nothing to another question`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)

        run.send(FirstSyncCommand.NotNow)

        assertIs<FirstSyncStep.BothHaveData>(run.step)
    }

    @Test
    fun `an account window which opens does not bring the terms back, one which closes does`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksTerms)
        run.send(FirstSyncCommand.NotNow, FirstSyncCommand.AccountWindowOpen(false))
        assertEquals(FirstSyncStep.Hidden, run.step)

        run.send(FirstSyncCommand.AccountWindowOpen(true))
        assertEquals(FirstSyncStep.Hidden, run.step)

        run.send(FirstSyncCommand.AccountWindowOpen(false))
        assertEquals<FirstSyncStep>(termsStep, run.step)
    }

    @Test
    fun `offline the acceptance changed nothing and can be tried again`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksTerms)

        run.answerLeadsTo(SyncSetupAnswer.NotNow, SyncSetupState.NotNow(SetupObstacle.Offline))
        assertEquals<FirstSyncStep>(FirstSyncStep.NothingChanged(SetupObstacle.Offline), run.step)

        run.send(FirstSyncCommand.TryAgain)
        run.reach(SyncSetupState.Looking, asksTerms)
        assertEquals<FirstSyncStep>(termsStep, run.step)
    }

    @Test
    fun `data on both sides is asked after the terms without a hint that something changed`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksTerms)

        run.answerLeadsTo(SyncSetupAnswer.AnotherQuestion, asksBoth)

        val step = assertIs<FirstSyncStep.BothHaveData>(run.step)
        assertFalse(step.isAskedAgain || step.usesAccountOnly || run.sut.uiState.value.isBusy)
    }

    @Test
    fun `the terms that are asked again say so`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksTerms)

        run.answerLeadsTo(SyncSetupAnswer.AskedAgain, asksTerms)

        assertEquals<FirstSyncStep>(termsStep.copy(isAskedAgain = true), run.step)
    }

    @Test
    fun `replace leads to the terms, and accepting them answers the question after it`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Asks(otherAccount))

        run.replaceLeadsToTerms()
        assertEquals<FirstSyncStep>(termsStepAfterReplace, run.step)
        run.answer()

        assertEquals(listOf("replaceOtherData", "acceptTerms"), run.setup.calls)
        assertEquals(listOf(otherAccount, termsAfterReplace), run.setup.answered)
    }

    /** A selected card is no consent: the engine can stand at the terms of an earlier "replace". */
    @Test
    fun `selecting replace alone never shows the terms`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Asks(termsAfterReplace))
        run.send(FirstSyncCommand.ChooseReplace(true))

        assertTrue(assertIs<FirstSyncStep.OtherAccount>(run.step).replaces)
    }

    @Test
    fun `not now after replace forgets it, and it can be agreed to again`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Asks(otherAccount))
        run.replaceLeadsToTerms()

        run.send(FirstSyncCommand.NotNow)
        assertEquals(FirstSyncStep.Hidden, run.step)
        run.openAndCloseAccountWindow()

        assertEquals<FirstSyncStep>(FirstSyncStep.OtherAccount(otherAccount, replaces = false, isAskedAgain = false), run.step)
        run.replaceLeadsToTerms()
        assertEquals<FirstSyncStep>(termsStepAfterReplace, run.step)
        assertEquals(listOf<SyncSetupQuestion>(otherAccount, otherAccount), run.setup.answered)
        assertEquals(0, run.signOuts)
    }

    @Test
    fun `more to lose takes the replace back`() = runTest {
        val more = otherAccount.copy(unsentChanges = 5)
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Asks(otherAccount))
        run.replaceLeadsToTerms()

        run.answerLeadsTo(SyncSetupAnswer.AskedAgain, SyncSetupState.Asks(more))
        assertEquals<FirstSyncStep>(FirstSyncStep.OtherAccount(more, replaces = false, isAskedAgain = true), run.step)

        run.reach(SyncSetupState.Asks(termsAfterReplace.copy(after = more)))
        assertIs<FirstSyncStep.OtherAccount>(run.step)
    }

    @Test
    fun `a replace is not kept for another account`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Asks(otherAccount))
        run.replaceLeadsToTerms()

        val next = otherAccount.copy(accountUid = "uid-2")
        run.reach(SyncSetupState.Asks(SyncSetupQuestion.AcceptTerms("uid-2", after = next)))

        assertEquals<FirstSyncStep>(FirstSyncStep.OtherAccount(next, replaces = false, isAskedAgain = false), run.step)
    }
}
