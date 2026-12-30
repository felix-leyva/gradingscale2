package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.SyncActivity
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AccountPanelSyncNowTest {
    private val running = SyncActivity(isRunning = true, lastSynced = null)
    private val ended = SyncActivity(isRunning = false, lastSynced = null)

    @Test
    fun `AC2_4 it shows until the round ends, also one which changes nothing, and runs once`() = runTest {
        val run = PanelTestRun(this)
        val sut = run.open()
        runCurrent()

        sut.sendCommand(AccountPanelCommand.SyncNow)
        sut.sendCommand(AccountPanelCommand.SyncNow)
        runCurrent()
        assertEquals(2, run.sync.requestedRounds, "one of them for the opening")
        assertTrue(sut.uiState.value.isSyncing)

        run.sync.activity.value = running
        advanceTimeBy(10.seconds)
        assertTrue(sut.uiState.value.isSyncing)

        run.sync.activity.value = ended
        runCurrent()
        assertFalse(sut.uiState.value.isSyncing)

        sut.sendCommand(AccountPanelCommand.SyncNow)
        assertEquals(3, run.sync.requestedRounds)
    }

    @Test
    fun `where no round starts the button comes back`() = runTest {
        val sut = PanelTestRun(this).open()
        runCurrent()

        sut.sendCommand(AccountPanelCommand.SyncNow)
        advanceTimeBy(2.seconds)
        assertTrue(sut.uiState.value.isSyncing)
        advanceTimeBy(2.seconds)

        assertFalse(sut.uiState.value.isSyncing)
    }

    @Test
    fun `it retries the first sync only while that is not set up`() = runTest {
        val done = PanelTestRun(this)
        val postponed = PanelTestRun(this).apply { setup.state.value = SyncSetupState.NotNow(SetupObstacle.Offline) }
        val doneModel = done.open()
        val postponedModel = postponed.open()
        runCurrent()
        assertEquals(PanelStateCard.NotStarted, postponedModel.uiState.value.card)

        doneModel.sendCommand(AccountPanelCommand.SyncNow)
        postponedModel.sendCommand(AccountPanelCommand.SyncNow)

        assertEquals(emptyList(), done.setup.calls)
        assertEquals(listOf("retry"), postponed.setup.calls)
        assertEquals(2, postponed.sync.requestedRounds)
    }
}
