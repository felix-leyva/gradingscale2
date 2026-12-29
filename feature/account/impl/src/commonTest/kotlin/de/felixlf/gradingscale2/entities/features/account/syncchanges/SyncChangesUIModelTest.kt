package de.felixlf.gradingscale2.entities.features.account.syncchanges

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SyncChangesUIModelTest {
    private fun key(collection: SyncCollectionType, id: String) = RowKey(collection, persistentListOf(id))

    private val rubric = key(SyncCollectionType.Rubrics, "r")
    private val deleted = SyncNotice.DeletedElsewhere(1, key(SyncCollectionType.Students, "s"), null, "Lena", null, 3, 0)
    private val merge = SyncNotice.RubricCombined(2, rubric, null, "Oral exam", persistentSetOf(), persistentSetOf())
    private val setAside = SyncNotice.GradesSetAside(3, rubric, null, "Oral exam", persistentListOf(), isSeen = false)
    private val refused = refused("p")

    private fun refused(id: String) =
        SyncNotice.NotAccepted(key(SyncCollectionType.Rubrics, id), "Presentation", null, isDeletion = false, code = "X")

    private fun TestScope.createSUT(notices: FakeSyncNotices, service: FakeSyncService = FakeSyncService()) = SyncChangesUIModelImpl(
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        syncNotices = notices,
        syncService = service,
    )

    private suspend fun ReceiveTurbine<SyncChangesUIState>.loaded(): SyncChangesUIState {
        var state = awaitItem()
        while (!state.isLoaded) state = awaitItem()
        return state
    }

    @Test
    fun nothingIsReadUntilTheStateIsCollected() = runTest {
        val notices = FakeSyncNotices(deleted)

        val sut = createSUT(notices)

        assertEquals(0, notices.observers)
        assertFalse(sut.uiState.value.isLoaded)
        assertFalse(sut.uiState.value.isEmpty)
    }

    @Test
    fun theNoticesAreJoinedIntoLines() = runTest {
        createSUT(FakeSyncNotices(setAside, deleted, merge, refused)).uiState.test {
            val state = loaded()

            assertEquals(listOf(merge, deleted, refused), state.changes.map { it.notice })
            assertEquals(setOf(1L, 2L, 3L), state.idsToConfirm)
        }
    }

    @Test
    fun okConfirmsTheMergeAndKeepsItsGradesAsAQuietLine() = runTest {
        val notices = FakeSyncNotices(merge, setAside)
        val sut = createSUT(notices)
        sut.uiState.test {
            sut.sendCommand(SyncChangesCommand.Confirm(loaded().changes.single().idsToConfirm))

            val after = expectMostRecentItem()
            assertEquals(listOf(setOf(2L, 3L)), notices.confirmed)
            assertFalse(after.changes.single().isToLookAt)
            assertEquals(emptySet(), after.idsToConfirm)
            assertFalse(after.isEmpty)
        }
    }

    @Test
    fun okOnAMergeLine_takesItsGradesWithoutALevelToo_butNotThoseOfAnotherRubric() = runTest {
        val other = SyncNotice.LevelsGone(4, key(SyncCollectionType.Rubrics, "other"), null, "Talk", gradeCount = 1)
        val gone = SyncNotice.LevelsGone(5, rubric, null, "Oral exam", gradeCount = 3)
        val notices = FakeSyncNotices(other, merge, gone)
        val sut = createSUT(notices)
        sut.uiState.test {
            val state = loaded()
            assertEquals(listOf(other, merge), state.changes.map { it.notice })

            sut.sendCommand(SyncChangesCommand.Confirm(state.changes.last().idsToConfirm))

            assertEquals(listOf(other), expectMostRecentItem().changes.map { it.notice })
            assertEquals(listOf(setOf(2L, 5L)), notices.confirmed)
        }
    }

    @Test
    fun aDeletedScale_isAnotherLineThanTheMergeOfItsRubric_andOkToAllTakesBoth() = runTest {
        val gone = SyncNotice.ScaleGone(6, rubric, null, "Oral exam", isScaleLocked = true)
        val notices = FakeSyncNotices(merge, gone, refused)
        val sut = createSUT(notices)
        sut.uiState.test {
            val state = loaded()
            assertEquals(listOf(merge, gone, refused), state.changes.map { it.notice })
            assertEquals(setOf(2L, 6L), state.idsToConfirm)

            sut.sendCommand(SyncChangesCommand.Confirm(state.idsToConfirm))

            assertEquals(listOf(refused), expectMostRecentItem().changes.map { it.notice })
        }
    }

    @Test
    fun okToAll_keepsSetAsideGradesAndRefusedChanges() = runTest {
        val notices = FakeSyncNotices(deleted, setAside, refused)
        val sut = createSUT(notices)
        sut.uiState.test {
            sut.sendCommand(SyncChangesCommand.Confirm(loaded().idsToConfirm))

            val after = expectMostRecentItem()
            assertEquals(listOf(2, 0), listOf(after.changes.size, after.idsToConfirm.size))
            assertEquals(listOf(true, false), after.changes.map { it.notice is SyncNotice.NotAccepted }.reversed())
        }
    }

    @Test
    fun okThatCannotBeWritten_keepsTheEntry() = runTest {
        val notices = FakeSyncNotices(deleted).apply { fails = true }
        val sut = createSUT(notices)
        sut.uiState.test {
            val state = loaded()

            sut.sendCommand(SyncChangesCommand.Confirm(state.idsToConfirm))

            expectNoEvents()
            assertEquals(1, sut.uiState.value.changes.size)
        }
    }

    @Test
    fun okAfterTheLastEntry_leavesAnEmptyList() = runTest {
        val sut = createSUT(FakeSyncNotices(deleted))
        sut.uiState.test {
            sut.sendCommand(SyncChangesCommand.Confirm(loaded().idsToConfirm))

            assertTrue(expectMostRecentItem().isEmpty)
        }
    }

    @Test
    fun aWriteGoesOnWhenTheWindowClosesRightAfterTheTap() = runTest {
        val gate = CompletableDeferred<Unit>()
        val notices = FakeSyncNotices(deleted).apply { this.gate = gate }
        val sut = createSUT(notices)

        sut.sendCommand(SyncChangesCommand.Confirm(setOf(1L)))
        sut.scope.cancel()
        gate.complete(Unit)

        assertEquals(listOf(setOf(1L)), notices.confirmed)
    }

    @Test
    fun tryAgainNamesTheRefusedRow() = runTest {
        val notices = FakeSyncNotices(deleted, refused)
        val sut = createSUT(notices)
        sut.uiState.test {
            loaded()

            sut.sendCommand(SyncChangesCommand.TryAgain(refused.subject))

            assertEquals(listOf(refused.subject), notices.retried)
            assertEquals(listOf(deleted), expectMostRecentItem().changes.map { it.notice })
        }
    }

    @Test
    fun theOtherChangesAreOnlySaidToBeSynced_whenNothingElseWaitsOrIsRefused() = runTest {
        val service = FakeSyncService()
        val notices = FakeSyncNotices(deleted, refused)
        createSUT(notices, service).uiState.test {
            assertTrue(loaded().isAllElseSynced)

            service.status.value = service.status.value.copy(phase = SyncPhase.Syncing, waitingChanges = 1)
            assertFalse(awaitItem().isAllElseSynced)

            service.status.value = service.status.value.copy(phase = SyncPhase.Synced, waitingChanges = 0)
            assertTrue(awaitItem().isAllElseSynced)

            notices.notices.value = persistentListOf(refused, refused("other"))
            val twoRefused = awaitItem()
            assertFalse(twoRefused.isAllElseSynced)
            assertEquals(2, twoRefused.refusedCount)
        }
    }

    @Test
    fun aReportThatNoMailAppTook_isRemembered() = runTest {
        val sut = createSUT(FakeSyncNotices(refused))
        sut.uiState.test {
            assertNull(loaded().reportNotOpened)

            sut.sendCommand(SyncChangesCommand.ReportNotOpened(refused.subject))

            assertEquals(refused.subject, awaitItem().reportNotOpened)
        }
    }
}
