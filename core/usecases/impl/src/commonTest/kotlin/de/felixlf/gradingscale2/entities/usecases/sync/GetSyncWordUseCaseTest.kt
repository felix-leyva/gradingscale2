package de.felixlf.gradingscale2.entities.usecases.sync

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.usecases.account.FakeSyncService
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetSyncWordUseCaseTest {
    private val sync = FakeSyncService(mutableListOf())
    private val notices = FakeNotices()
    private val sut = GetSyncWordUseCaseImpl(sync, lazyOf(notices))

    private val key = RowKey(SyncCollectionType.Classes, persistentListOf("k"))
    private val classIsBack = SyncNotice.ClassIsBack(1, key, null, "9b", "Oral", wasDeletedHere = false)
    private val refused = SyncNotice.NotAccepted(key, "9b", null, isDeletion = false, code = "too_large")

    private suspend fun wordFor(phase: SyncPhase, waiting: Int = 0): SyncWord {
        sync.status.value = SyncStatus(phase, waiting)
        return sut().first()
    }

    @Test
    fun each_phase_has_its_word() = runTest {
        assertEquals(SyncWord.Unsaid, wordFor(SyncPhase.Off))
        assertEquals(SyncWord.Synced, wordFor(SyncPhase.Synced))
        assertEquals(SyncWord.Unsaid, wordFor(SyncPhase.Syncing, waiting = 2))
        assertEquals(SyncWord.OnlyHere(3), wordFor(SyncPhase.Offline, waiting = 3))
    }

    @Test
    fun every_pause_keeps_the_work_only_here() = runTest {
        SyncPause.entries.forEach { reason ->
            assertEquals(SyncWord.OnlyHere(4), wordFor(SyncPhase.Paused(reason), waiting = 4), "$reason")
        }
    }

    @Test
    fun a_refused_row_between_other_notices_never_gives_synced() = runTest {
        notices.notices.value = persistentListOf(classIsBack, refused, classIsBack)

        assertEquals(SyncWord.Unsaid, wordFor(SyncPhase.Synced))
    }

    @Test
    fun a_notice_which_is_no_refusal_leaves_synced() = runTest {
        notices.notices.value = persistentListOf(classIsBack)

        assertEquals(SyncWord.Synced, wordFor(SyncPhase.Synced))
    }

    @Test
    fun the_word_follows_the_status_and_the_refusals() = runTest {
        sut().test {
            assertEquals(SyncWord.Synced, awaitItem())
            notices.notices.value = persistentListOf(refused)
            assertEquals(SyncWord.Unsaid, awaitItem())
            sync.status.value = SyncStatus(SyncPhase.Offline, 1)
            assertEquals(SyncWord.OnlyHere(1), awaitItem())
            notices.notices.value = persistentListOf()
            sync.status.value = SyncStatus(SyncPhase.Synced, 0)
            assertEquals(SyncWord.Synced, awaitItem())
        }
    }

    @Test
    fun without_sync_the_notices_are_not_even_made() = runTest {
        sync.status.value = SyncStatus(SyncPhase.Off, 0)
        val untouched = GetSyncWordUseCaseImpl(sync, lazy { error("The notices were asked for") })

        assertEquals(SyncWord.Unsaid, untouched().first())
    }
}
