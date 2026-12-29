package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.FirstSyncMarks
import de.felixlf.gradingscale2.sync.FakeSyncFeed
import de.felixlf.gradingscale2.sync.NoSyncStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class FirstSyncWatchTest {
    /** The counts go over whole tables, and every save of a teacher would run them again. */
    @Test
    fun the_rows_are_counted_only_while_setting_up() = runTest {
        val feed = FakeSyncFeed()
        val shown = mutableListOf<SyncSetupState>()
        backgroundScope.launch { FirstSyncWatch(NoSyncStore, feed, FirstSyncOutlines()).follow("uid-1") { shown += it } }
        runCurrent()
        assertEquals(1, feed.counts.subscriptionCount.value)
        assertIs<SyncSetupState.SettingUp>(shown.last())

        feed.marks.value = FirstSyncMarks(hasEpoch = true, isDone = true)
        runCurrent()

        assertEquals(SyncSetupState.Done, shown.last())
        assertEquals(0, feed.counts.subscriptionCount.value)
    }
}
