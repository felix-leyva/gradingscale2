package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.FirstSyncMarks
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.SetupCount
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncQueue
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What wakes the worker (#115): each kind of write to the tables of the engine, and what the feed makes of it. */
class SqlSyncFeedTest {
    private class FeedRun(val world: SyncWorld, private val scope: TestScope) {
        val feed: SyncFeed = SqlSyncFeed(Database(world.driver).syncFeedQueries, OneDispatcher(StandardTestDispatcher(scope.testScheduler)))
        val owners = mutableListOf<SyncOwner>()
        val queues = mutableListOf<SyncQueue>()

        /** Of [owners] and [queues]. */
        lateinit var collectors: List<Job>

        fun collect() {
            collectors = listOf(collectInto(owners, feed.owner()), collectInto(queues, feed.queue()))
            scope.runCurrent()
        }

        fun <T> collectInto(seen: MutableList<T>, flow: Flow<T>): Job =
            scope.backgroundScope.launch { flow.collect { seen += it } }

        /** What [write] makes the queue say, all of it. */
        suspend fun queuesAfter(write: suspend SyncWorld.() -> Unit): List<SyncQueue> {
            queues.clear()
            world.write()
            scope.runCurrent()
            return queues.toList()
        }

        suspend fun SyncWorld.freeze(vararg studentIds: String) = inStore {
            val rows = studentIds.map { FrozenRow(student(it), rev = 1, hash = "hash") }.toImmutableList()
            outbox.freeze(FrozenBatch(BATCH, seq = 1, body = "{}"), rows)
        }
    }

    private fun feedTest(block: suspend FeedRun.() -> Unit) = runTest {
        SyncWorld.open(dispatcherProvider = OneDispatcher(StandardTestDispatcher(testScheduler))).use { world ->
            FeedRun(world, this).apply {
                collect()
                block()
            }
        }
    }

    @Test
    fun both_flows_begin_with_the_present_state_and_never_end() = feedTest {
        assertEquals(listOf(SyncOwner("uid-1", "device-1")), owners)
        assertEquals(listOf(SyncQueue(waiting = 0, newestEntry = 0)), queues)
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        queuesAfter { }
        assertTrue(collectors.all { it.isActive })
    }

    @Test
    fun a_later_collector_gets_the_present_state_without_a_change() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        listOf(owners, queues).forEach { it.clear() }
        collect()
        assertEquals(listOf(SyncOwner("uid-1", "device-1")), owners)
        assertEquals(listOf(SyncQueue(waiting = 2, newestEntry = 2)), queues)
    }

    @Test
    fun a_new_change_raises_the_newest_entry_and_a_second_edit_of_a_waiting_row_does_not() = feedTest {
        assertEquals(listOf(SyncQueue(1, 1)), queuesAfter { saveStudent("ana", "Ana") })
        assertEquals(emptyList(), queuesAfter { saveStudent("ana", "Anna") })
        assertEquals(listOf(SyncQueue(2, 2)), queuesAfter { saveStudent("ben", "Ben") })
    }

    @Test
    fun an_edited_row_that_had_failed_is_a_new_change() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        assertEquals(listOf(SyncQueue(1, 2)), queuesAfter { inStore { changes.settle(student("ana"), SyncableStatus.FAILED, "REFUSED") } })
        assertEquals(listOf(SyncQueue(2, 3)), queuesAfter { saveStudent("ana", "Anna") })
    }

    @Test
    fun one_save_of_many_rows_is_one_signal() = feedTest {
        assertEquals(listOf(SyncQueue(50, 50)), queuesAfter { saveStudents(PushSupport.studentIds(50)) })
    }

    /** The way of a batch that arrives. */
    @Test
    fun freezing_and_confirming_never_raise_the_newest_entry() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        assertEquals(emptyList(), queuesAfter { freeze("ana") })
        listOf(SyncableStatus.UNKNOWN, SyncableStatus.SENT, SyncableStatus.SENDING).forEach { status ->
            assertEquals(emptyList(), queuesAfter { inStore { outbox.mark(BATCH, status) } }, "$status")
        }
        assertEquals(listOf(SyncQueue(1, 2)), queuesAfter { inStore { outbox.clear(BATCH) } })
    }

    @Test
    fun the_newest_entry_falls_when_the_newest_is_settled_and_rises_above_it_with_the_next() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        assertEquals(listOf(SyncQueue(1, 1)), queuesAfter { inStore { changes.drop(student("ben")) } })
        assertEquals(listOf(SyncQueue(0, 0)), queuesAfter { inStore { changes.drop(student("ana")) } })
        assertEquals(listOf(SyncQueue(1, 3)), queuesAfter { saveStudent("cem", "Cem") })
    }

    @Test
    fun a_row_edited_while_it_is_sent_counts_once_also_when_its_batch_is_given_up() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        queuesAfter { freeze("ana", "ben") }
        assertEquals(listOf(SyncQueue(2, 3)), queuesAfter { saveStudent("ana", "Anna") })
        assertEquals(emptyList(), queuesAfter { inStore { outbox.release(BATCH) } })
        assertEquals("3", world.driver.value("SELECT MAX(id) FROM syncable"))
    }

    @Test
    fun failed_and_discarded_rows_do_not_wait() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben", "cem")) }
        listOf("ana" to SyncableStatus.FAILED, "cem" to SyncableStatus.DISCARDED).forEachIndexed { index, (id, status) ->
            val expected = SyncQueue(waiting = 2 - index, newestEntry = 3)
            assertEquals(listOf(expected), queuesAfter { inStore { changes.settle(student(id), status, "code") } }, "$status")
        }
    }

    /** They are only on this device until the full download has decided about them. */
    @Test
    fun changes_of_an_old_copy_still_wait_and_wake_nobody() = listOf(true, false).forEach { isKept ->
        feedTest {
            queuesAfter { saveStudents(listOf("ana", "ben")) }
            assertEquals(emptyList(), queuesAfter { inStore { changes.setAsOldCopy() } })
            assertEquals(listOf(SyncQueue(2, 3)), queuesAfter { saveStudent("ana", "Anna") }, "once, with both entries")

            val ben = student("ben")
            val afterDownload = queuesAfter { inStore { if (isKept) changes.settleOldCopy(ben) else changes.dropOldCopy(ben) } }
            assertEquals(if (isKept) emptyList() else listOf(SyncQueue(1, 3)), afterDownload, "kept: $isKept")
        }
    }

    /** The new device tries it again. */
    @Test
    fun a_refused_change_waits_once_it_belongs_to_an_old_copy() = feedTest {
        queuesAfter { saveStudents(listOf("ana", "ben")) }
        assertEquals(listOf(SyncQueue(1, 2)), queuesAfter { inStore { changes.settle(student("ana"), SyncableStatus.FAILED, "REFUSED") } })
        assertEquals(listOf(SyncQueue(2, 2)), queuesAfter { inStore { changes.setAsOldCopy() } })
    }

    /** All entity tables change, but nothing is this device's change. */
    @Test
    fun rows_from_the_server_give_no_signal() = feedTest {
        assertEquals(emptyList(), queuesAfter { takeOver() })
        assertEquals(1, owners.size, "Capture and cursor are in the same row as the owner")
        world.inStore { state.setCursor(7) }
        assertEquals(emptyList(), queuesAfter { })
        assertEquals(1, owners.size)
    }

    @Test
    fun with_capture_off_an_edit_gives_no_signal() = feedTest {
        world.driver.sql("UPDATE sync_state SET capture = 0")
        assertEquals(emptyList(), queuesAfter { saveStudent("ana", "Ana") })
        assertEquals("1", world.driver.value("SELECT COUNT(*) FROM student"))
    }

    /** By the generated queries, because nothing else reports a write. */
    @Test
    fun another_owner_is_reported_and_a_lost_state_row_is_nobody() = feedTest {
        world.driver.sql("UPDATE sync_state SET uid = 'uid-2', device_id = NULL")
        world.inStore { state.setCursor(1) }
        queuesAfter { }
        world.driver.sql("DELETE FROM sync_state")
        world.driver.notifyListeners("sync_state")
        queuesAfter { }
        assertEquals(listOf(SyncOwner("uid-1", "device-1"), SyncOwner("uid-2", null), SyncOwner(null, null)), owners)
    }

    /** What ends the first sync, also after a restart. */
    @Test
    fun the_marks_of_the_first_sync_are_reported_with_the_present_state_first() = feedTest {
        world.driver.sql("UPDATE sync_state SET epoch = NULL, first_sync_done = 0")
        val marks = mutableListOf<FirstSyncMarks>()
        val collector = collectInto(marks, feed.firstSync())
        queuesAfter { }
        queuesAfter { inStore { state.setEpoch(1) } }
        queuesAfter { inStore { state.setFirstSyncDone() } }

        assertEquals(
            listOf(
                FirstSyncMarks(hasEpoch = false, isDone = false),
                FirstSyncMarks(hasEpoch = true, isDone = false),
                FirstSyncMarks(hasEpoch = true, isDone = true),
            ),
            marks,
        )
        assertTrue(collector.isActive)
    }

    @Test
    fun the_counts_of_a_first_sync_tell_rows_the_server_has_from_rows_which_wait() = feedTest {
        world.driver.sql("DELETE FROM syncable")
        world.driver.sql("DELETE FROM sync_row")
        val counts = mutableListOf<List<SetupCount>>()
        collectInto(counts, feed.setupCounts())
        world.saveStudent("ana", "Ana")
        world.saveStudent("ben", "Ben")
        // Ana: the server has her and nothing waits. Ben: it has him, and an edit waits. Cy: deleted there.
        world.driver.sql("DELETE FROM syncable WHERE k1 = 'ana'")
        listOf("'ana', 1, 0", "'ben', 1, 0", "'cy', 2, 1").forEach {
            world.driver.sql("INSERT INTO sync_row (collection, k1, rev, deleted) VALUES ('students', $it)")
        }
        queuesAfter { inStore { state.setCursor(1) } }
        world.saveStudent("dee", "Dee")
        queuesAfter { }

        assertEquals(listOf(SetupCount(SyncCollectionType.Students, done = 1, waiting = 2)), counts.last())
    }

    /** A refused change is not on its way, so it does not count as waiting. */
    @Test
    fun a_refused_change_waits_for_nothing() = feedTest {
        world.driver.sql("DELETE FROM syncable")
        world.driver.sql("DELETE FROM sync_row")
        world.saveStudent("ana", "Ana")
        world.driver.sql("UPDATE syncable SET status = 'FAILED'")
        val counts = mutableListOf<List<SetupCount>>()
        collectInto(counts, feed.setupCounts())
        queuesAfter { }

        assertEquals(listOf(emptyList()), counts.toList())
    }

    @Test
    fun an_unchanged_rubric_is_a_signal_only_until_the_round_drops_it() = feedTest {
        world.scaleDao.upsertGradeScale(CaptureWorld.scaleA).assertWritten()
        world.daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        world.driver.sql("DELETE FROM syncable")
        queuesAfter { inStore { state.setCursor(1) } }
        val afterSave = queuesAfter { daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten() }
        assertEquals(listOf(1), afterSave.map { it.waiting })
    }

    private companion object {
        const val BATCH = "batch-1"

        fun student(id: String) = key(SyncCollectionType.Students, id)
    }
}
