package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** When the progress window shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirstSyncProgressTest {

    @Test
    fun `AC-6 after an answer the progress shows at once, until done`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)
        run.answer()

        val combining = settingUp(SetupDirection.Combine)
        run.reach(combining)
        assertEquals(FirstSyncStep.Progress(SetupDirection.Combine, combining.progress.parts), run.step)

        run.reach(SyncSetupState.Done)
        assertEquals(FirstSyncStep.Hidden, run.step)
    }

    @Test
    fun `no progress window while sync is paused`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)
        run.answer()
        run.reach(settingUp(SetupDirection.Combine))

        run.sync.status.value = SyncStatus(SyncPhase.Paused(SyncPause.APP_TOO_OLD), waitingChanges = 3)
        assertEquals(FirstSyncStep.Hidden, run.step)

        run.sync.status.value = SyncStatus(SyncPhase.Syncing, waitingChanges = 3)
        assertIs<FirstSyncStep.Progress>(run.step)
    }

    @Test
    fun `AC-6 continue in the background hides it for this sign-in only`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(asksBoth)
        run.answer()
        run.reach(settingUp(SetupDirection.Combine))

        run.send(FirstSyncCommand.ContinueInBackground)
        run.reach(settingUp(SetupDirection.Combine, done = 5))
        assertEquals(FirstSyncStep.Hidden, run.step)

        run.reach(SyncSetupState.Off, SyncSetupState.Looking, asksBoth)
        run.answer()
        run.reach(settingUp(SetupDirection.Combine))
        assertIs<FirstSyncStep.Progress>(run.step)
    }

    @Test
    fun `AC-6 an upload by itself shows after a second`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Looking, settingUp(SetupDirection.Upload))

        advanceTimeBy(999)
        run.reach(settingUp(SetupDirection.Upload, done = 2))
        assertEquals(FirstSyncStep.Hidden, run.step)

        advanceTimeBy(1)
        runCurrent()
        assertIs<FirstSyncStep.Progress>(run.step)
    }

    @Test
    fun `AC-6 an upload which is over within a second never shows`() = runTest {
        val run = FirstSyncTestRun(this)
        run.reach(SyncSetupState.Looking, settingUp(SetupDirection.Upload))
        advanceTimeBy(500)

        run.reach(SyncSetupState.Done)
        advanceTimeBy(5_000)

        assertEquals(FirstSyncStep.Hidden, run.step)
    }

    @Test
    fun `AC-6 no window after a restart, nor for a download by itself`() = runTest {
        val restarted = FirstSyncTestRun(this)
        restarted.reach(settingUp(SetupDirection.Upload))
        val download = FirstSyncTestRun(this)
        download.reach(SyncSetupState.Looking, settingUp(SetupDirection.Download))

        advanceTimeBy(5_000)

        assertEquals(FirstSyncStep.Hidden, restarted.step)
        assertEquals(FirstSyncStep.Hidden, download.step)
    }
}
