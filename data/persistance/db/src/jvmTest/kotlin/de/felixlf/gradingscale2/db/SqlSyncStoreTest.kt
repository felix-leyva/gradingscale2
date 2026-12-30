package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.NewOwner
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.util.Properties
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.path.absolutePathString
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SqlSyncStoreTest {
    private val ana = student("ana")
    private val ben = student("ben")
    private val cem = student("cem")
    private val member = RowKey(SyncCollectionType.ClassMembers, persistentListOf("k1", "ana"))
    private val grade = RowKey(SyncCollectionType.CriterionGrades, persistentListOf("e1", "ana", "c1"))
    private val newOwner = NewOwner("uid-b", "b@school.test", "device-b", "installation-b")
    private val batch = FrozenBatch(id = "b1", seq = 4, body = """{"rows":1}""")

    private fun student(id: String) = RowKey(SyncCollectionType.Students, persistentListOf(id))

    private fun frozen(vararg keys: RowKey) = keys.map { FrozenRow(it, rev = 2, hash = "h") }.toImmutableList()

    /** `k1 status`, in the order of the entries. */
    private suspend fun SyncWorld.entries(): List<String> =
        driver.rows("SELECT k1, status FROM syncable ORDER BY id").map { "${it["k1"]} ${it["status"]}" }

    private suspend fun SyncWorld.mark(vararg keys: RowKey) = inStore { keys.forEach { changes.mark(it) } }

    private suspend fun SyncWorld.assertRefused(message: String = "", block: suspend SyncTransaction.() -> Unit) {
        val before = driver.dump()
        assertEquals(None, store.transaction(block), message)
        assertEquals(before, driver.dump(), message)
    }

    @Test
    fun a_failure_at_the_end_rolls_everything_back() = syncTest {
        mark(ana)
        assertRefused {
            changes.mark(ben)
            changes.drop(ana)
            knownRows.put(KnownRow(ana, 3, isDeleted = false, hash = "h", base = null))
            state.setCursor(9)
            error("late")
        }
        assertEquals(Some("result"), store.transaction { "result" })
        assertEquals(Some(null), store.transaction { changes.unsent(ben) }, "null is a result, not a failure")
    }

    @Test
    fun a_failed_nested_transaction_reports_the_outer_one_as_not_stored() = syncTest {
        val result = store.transaction {
            changes.mark(student("a"))
            assertEquals(None, store.transaction<Unit> { error("inner") })
        }

        assertEquals(None, result)
        assertEquals(emptyList(), entries())
    }

    @Test
    fun a_statement_that_fails_rolls_back_the_ones_before() = syncTest {
        driver.failOn = "sync_row"
        assertRefused {
            changes.mark(ana)
            knownRows.put(KnownRow(ana, 3, isDeleted = false, hash = "h", base = null))
        }
    }

    @Test
    fun a_cancellation_is_not_a_failure_and_rolls_back() = syncTest {
        assertFailsWith<CancellationException> {
            store.transaction {
                changes.mark(ana)
                throw CancellationException("stopped")
            }
        }
        assertEquals(emptyList(), entries())
    }

    @Test
    fun a_mark_is_recorded_once_like_one_of_a_trigger() = syncTest {
        mark(ana, member, grade)
        mark(ana)
        assertEquals(listOf(ana, member, grade), inStore { changes.pending() })

        inStore { changes.settle(ana, SyncableStatus.FAILED, "REFUSED") }
        mark(ana)
        assertEquals(listOf(member, grade, ana), inStore { changes.pending() }, "replaces the FAILED entry")
        assertEquals(3, entries().size)
    }

    @Test
    fun a_mark_while_capture_is_off_fails_instead_of_getting_lost() = syncTest {
        assertRefused {
            state.setCapture(false)
            changes.mark(ana)
        }
        inStore {
            state.setCapture(false)
            state.setCapture(true)
            changes.mark(ana)
        }
        assertEquals(listOf("ana PENDING"), entries())
    }

    @Test
    fun an_edit_through_a_dao_is_pending() = syncTest {
        daos.studentDao.upsertStudents(listOf(Student("ben", "Ben"), Student("ana", "Ana"))).assertWritten()
        assertEquals(listOf(ben, ana), inStore { changes.pending() })
    }

    @Test
    fun unsent_is_pending_or_failed_and_never_a_frozen_or_finished_entry() = syncTest {
        mark(ben, ana, cem)
        inStore {
            assertEquals(SyncableStatus.PENDING, changes.unsent(ana))
            changes.settle(ben, SyncableStatus.FAILED, "REFUSED")
            assertEquals(SyncableStatus.FAILED, changes.unsent(ben))
            assertEquals(SyncableStatus.PENDING, changes.unsent(ana), "the other entry is untouched")
            outbox.freeze(batch, frozen(ana))
            assertNull(changes.unsent(ana))
            changes.settle(cem, SyncableStatus.DISCARDED, "classes~k1")
            assertNull(changes.unsent(cem))
            assertNull(changes.unsent(student("dana")))
            assertEquals(emptyList(), changes.pending())
        }
    }

    @Test
    fun a_key_is_compared_as_a_whole() = syncTest {
        val sameFirstId = RowKey(SyncCollectionType.RosterRows, persistentListOf("e1", "ana"))
        val sameFirstTwo = RowKey(SyncCollectionType.CriterionGrades, persistentListOf("e1", "ana", "c2"))
        mark(sameFirstId, sameFirstTwo, grade)
        inStore { changes.drop(grade) }
        assertEquals(listOf(sameFirstId, sameFirstTwo), inStore { changes.pending() })
    }

    @Test
    fun drop_forgets_an_unsent_change_but_not_a_frozen_one() = syncTest {
        mark(ana, ben, cem)
        inStore { outbox.freeze(batch, frozen(ana)) }
        mark(ana)
        inStore {
            changes.settle(ben, SyncableStatus.FAILED, "REFUSED")
            changes.drop(ana)
            changes.drop(ben)
            changes.drop(student("dana"))
        }
        assertEquals(listOf("ana SENDING", "cem PENDING"), entries())
    }

    @Test
    fun settle_ends_the_unsent_entry_with_its_reason() = syncTest {
        mark(ana, ben)
        inStore { outbox.freeze(batch, frozen(ana)) }
        mark(ana)
        inStore {
            changes.settle(ana, SyncableStatus.DISCARDED, "students~ana")
            changes.settle(cem, SyncableStatus.DISCARDED, "students~cem")
        }
        assertEquals(listOf("ana SENDING", "ben PENDING", "ana DISCARDED"), entries())
        assertEquals(
            listOf(null, null, "students~ana"),
            driver.rows("SELECT last_error FROM syncable ORDER BY id").map { it["last_error"] },
        )
        (SyncableStatus.entries - SyncableStatus.FAILED - SyncableStatus.DISCARDED).forEach { status ->
            assertRefused(status.name) { changes.settle(ben, status, null) }
        }
    }

    @Test
    fun failed_rows_are_found_per_code_and_collection_oldest_first() = syncTest {
        mark(cem, ana, ben, member, grade)
        inStore {
            assertEquals(emptyList(), changes.failed("REFUSED", SyncCollectionType.Students))
            changes.settle(ana, SyncableStatus.FAILED, "INVALID_VALUE")
            changes.settle(member, SyncableStatus.FAILED, "REFUSED")
            changes.settle(grade, SyncableStatus.DISCARDED, "REFUSED")
            changes.settle(ben, SyncableStatus.FAILED, "REFUSED")
            changes.settle(cem, SyncableStatus.FAILED, "REFUSED")
            assertEquals(listOf(cem, ben), changes.failed("REFUSED", SyncCollectionType.Students))
            assertEquals(listOf(member), changes.failed("REFUSED", SyncCollectionType.ClassMembers))
            assertEquals(emptyList(), changes.failed("REFUSED", SyncCollectionType.CriterionGrades))
        }
    }

    @Test
    fun a_failed_row_is_found_with_any_code_and_only_while_it_is_failed() = syncTest {
        mark(ana, ben, member)
        inStore {
            changes.settle(ana, SyncableStatus.DISCARDED, "REFUSED")
            assertFalse(changes.hasFailed())
            changes.settle(member, SyncableStatus.FAILED, "INVALID_VALUE")
            assertTrue(changes.hasFailed())
            changes.drop(member)
            assertFalse(changes.hasFailed())
        }
    }

    @Test
    fun a_known_row_is_replaced_as_a_whole() = syncTest {
        inStore {
            assertNull(knownRows.find(grade))
            knownRows.put(KnownRow(member, rev = 7, isDeleted = false, hash = "other", base = "other"))
            knownRows.put(KnownRow(grade, rev = 1, isDeleted = false, hash = "h1", base = "base"))
            assertKnown(assertNotNull(knownRows.find(grade)), rev = 1, isDeleted = false, hash = "h1", base = "base")

            knownRows.put(KnownRow(grade, rev = 2, isDeleted = true, hash = null, base = null))
            assertKnown(assertNotNull(knownRows.find(grade)), rev = 2, isDeleted = true, hash = null, base = null)
            assertKnown(assertNotNull(knownRows.find(member)), rev = 7, isDeleted = false, hash = "other", base = "other")
            assertNull(knownRows.find(grade.copy(components = persistentListOf("e1", "ana", "c2"))))
        }
    }

    private fun assertKnown(row: KnownRow, rev: Long, isDeleted: Boolean, hash: String?, base: String?) =
        assertEquals(listOf(rev, isDeleted, hash, base), listOf(row.rev, row.isDeleted, row.hash, row.base))

    @Test
    fun freeze_keeps_the_batch_and_takes_only_its_rows() = syncTest {
        mark(ana, ben, cem)
        val rows = persistentListOf(FrozenRow(cem, rev = 5, hash = null), FrozenRow(ana, rev = 1, hash = "h1"))
        inStore {
            assertNull(outbox.batch())
            outbox.freeze(batch, rows)
        }
        assertEquals(listOf("ana SENDING", "ben PENDING", "cem SENDING"), entries())
        inStore {
            val stored = assertNotNull(outbox.batch())
            assertEquals(listOf(batch.id, batch.seq, batch.body), listOf(stored.id, stored.seq, stored.body))
            assertEquals(rows.reversed(), outbox.rows("b1"))
        }
    }

    @Test
    fun freeze_fails_beside_a_batch_and_for_a_row_without_a_pending_entry() = syncTest {
        mark(ana, ben, cem)
        inStore { changes.settle(cem, SyncableStatus.FAILED, "REFUSED") }
        assertRefused("one row is not marked") { outbox.freeze(batch, frozen(ana, student("dana"))) }
        assertRefused("one row is FAILED") { outbox.freeze(batch, frozen(ana, cem)) }
        assertRefused("one row twice") { outbox.freeze(batch, frozen(ana, ana)) }

        inStore { outbox.freeze(batch, frozen(ana)) }
        assertRefused("a batch exists") { outbox.freeze(FrozenBatch("b2", 5, "{}"), frozen(ben)) }
        assertRefused("the same batch again") { outbox.freeze(batch, frozen(ben)) }
    }

    @Test
    fun a_batch_only_gets_states_of_a_batch_in_flight() = syncTest {
        mark(ana, ben)
        inStore { outbox.freeze(batch, frozen(ana)) }
        mark(ana)
        listOf(SyncableStatus.UNKNOWN, SyncableStatus.SENT, SyncableStatus.SENDING).forEach { status ->
            inStore { outbox.mark("b1", status) }
            assertEquals(listOf("ana $status", "ben PENDING", "ana PENDING"), entries())
        }
        (SyncableStatus.entries - setOf(SyncableStatus.UNKNOWN, SyncableStatus.SENT, SyncableStatus.SENDING)).forEach {
            assertRefused(it.name) { outbox.mark("b1", it) }
        }
    }

    @Test
    fun a_released_batch_goes_back_to_pending_and_an_edit_made_meanwhile_stands_for_its_row() = syncTest {
        mark(ana, ben, cem, member)
        inStore {
            outbox.freeze(batch, frozen(ana, ben, cem))
            outbox.mark("b1", SyncableStatus.UNKNOWN)
        }
        mark(ben, cem)
        inStore {
            changes.settle(cem, SyncableStatus.FAILED, "INVALID_VALUE")
            outbox.release("b1")
        }

        assertEquals(listOf("ana PENDING", "k1 PENDING", "ben PENDING", "cem FAILED"), entries())
        assertEquals("0", driver.value("SELECT COUNT(batch_id) + COUNT(sent_rev) + COUNT(sent_hash) FROM syncable"))
        inStore {
            assertNull(outbox.batch())
            outbox.freeze(FrozenBatch("b2", 5, "{}"), frozen(ana, ben))
        }
    }

    @Test
    fun a_cleared_batch_takes_only_its_own_entries_along() = syncTest {
        mark(ana, ben)
        inStore { outbox.freeze(batch, frozen(ana)) }
        mark(ana)
        inStore {
            outbox.clear("b1")
            assertNull(outbox.batch())
        }
        assertEquals(listOf("ben PENDING", "ana PENDING"), entries())
    }

    /** A late answer to a batch that another worker has replaced since. */
    @Test
    fun a_call_for_another_batch_changes_nothing() = syncTest {
        mark(ana)
        val calls = mapOf<String, suspend SyncTransaction.(String) -> Unit>(
            "rows" to { outbox.rows(it) },
            "mark" to { outbox.mark(it, SyncableStatus.SENT) },
            "release" to { outbox.release(it) },
            "clear" to { outbox.clear(it) },
        )
        calls.forEach { (name, call) -> assertRefused("$name without a batch") { call("b1") } }
        inStore { outbox.freeze(batch, frozen(ana)) }
        calls.forEach { (name, call) -> assertRefused("$name of another batch") { call("b0") } }
        calls.forEach { (name, call) -> assertRefused("$name of its own, failing later") { call("b1").also { error(name) } } }
    }

    @Test
    fun every_parked_server_row_is_held_but_no_local_grade() = syncTest {
        val tombstone = """{"c":"classes","rev":4,"deletedAt":1782500000000}"""
        val alive = """{"c":"classes","rev":4,"deletedAt":null,"v":{"deletedAt":1}}"""
        ParkReason.entries.forEach { reason ->
            driver.park("$reason-alive", alive, reason)
            driver.park("$reason-deleted", tombstone, reason)
        }
        listOf("not json", "", "[1]", "\"text\"", "{}").forEach { driver.park("unreadable $it", it, ParkReason.UNDECODABLE) }

        val serverReasons = ParkReason.entries - ParkReason.LOST_CRITERION
        val held = inStore { parkedRows.heldKeys() }
        assertEquals(serverReasons.size * 2 + 5, held.size)
        assertEquals(serverReasons.flatMap { listOf("$it-alive", "$it-deleted") }.toSet(), held.filterNot { "unreadable" in it }.toSet())
        assertEquals(serverReasons.map { "$it-deleted" }.toSet(), inStore { parkedRows.heldTombstoneKeys() })
    }

    private suspend fun FailingDriver.park(key: String, body: String, reason: ParkReason) =
        sql("INSERT INTO sync_parked (row_key, rev, body, reason, app_version) VALUES ('$key', 4, '$body', '$reason', '1')")

    @Test
    fun the_state_is_read_and_each_field_written_alone() = syncTest {
        val start = SyncState(
            uid = "uid-1",
            deviceId = "device-1",
            accountEmail = null,
            epoch = null,
            nextSeq = 1,
            cursor = 0,
            isCapturing = true,
            isFirstSyncDone = false,
            installationId = "installed-device-1",
            resync = null,
        )
        inStore {
            assertEquals(start, state.read())
            state.setNextSeq(8)
            assertEquals(start.copy(nextSeq = 8), state.read())
            state.setEpoch(3)
            state.setCursor(17)
            state.setCapture(false)
            assertEquals(start.copy(nextSeq = 8, epoch = 3, cursor = 17, isCapturing = false), state.read())
        }
        inStore { state.setFirstSyncDone() }
        assertEquals(
            start.copy(nextSeq = 8, epoch = 3, cursor = 17, isCapturing = false, isFirstSyncDone = true),
            inStore { state.read() },
        )
        driver.sql("UPDATE sync_state SET uid = NULL, device_id = NULL")
        inStore { assertEquals(null to null, state.read().let { it.uid to it.deviceId }) }
    }

    @Test
    fun a_lost_state_row_fails_every_call() = syncTest {
        driver.sql("DELETE FROM sync_state")
        assertRefused("read") { state.read() }
        assertRefused("capture") { state.setCapture(true) }
        assertRefused("seq") { state.setNextSeq(2) }
        assertRefused("epoch") { state.setEpoch(2) }
        assertRefused("cursor") { state.setCursor(2) }
        assertRefused("mark") { changes.mark(ana) }
        assertRefused("adopt") { state.adopt(newOwner) }
        assertRefused("old copy") { state.beginOldCopy("device-2", "installation-2") }
        assertRefused("other epoch") { state.beginOtherEpoch(2) }
        assertRefused("end of the download") { state.endResync() }
        assertRefused("first sync") { state.setFirstSyncDone() }
        assertRefused("mark all") { localData.markAll() }
        assertRefused("remove all") { localData.removeAll(keepsCalculator = false) }
    }

    /** Whatever an earlier owner or a crash left in the row. */
    @Test
    fun a_new_owner_starts_from_the_beginning() = syncTest {
        driver.sql(
            "UPDATE sync_state SET uid = NULL, device_id = 'old', account_email = 'old@school.test', capture = 0, next_seq = 9, " +
                "epoch = 3, cursor = 17, last_synced_at = 5, first_sync_done = 1, installation_id = 'old', " +
                "resync = 'OLD_COPY', resync_epoch = 3",
        )
        inStore { state.adopt(newOwner) }

        val expected = mapOf(
            "only_row" to "1",
            "capture" to "1",
            "mode" to "ACCOUNT",
            "uid" to "uid-b",
            "device_id" to "device-b",
            "next_seq" to "1",
            "epoch" to null,
            "cursor" to "0",
            "last_synced_at" to null,
            "account_email" to "b@school.test",
            "first_sync_done" to "0",
            "installation_id" to "installation-b",
            "resync" to null,
            "resync_epoch" to null,
        )
        assertEquals(listOf(expected), driver.rows("SELECT * FROM sync_state"))
        assertEquals("b@school.test", inStore { state.read() }.accountEmail)
    }

    @Test
    fun an_account_without_an_address_can_be_the_owner() = syncTest {
        inStore {
            localData.forgetAccount()
            state.adopt(newOwner.copy(email = null))
            assertEquals("uid-b" to null, state.read().let { it.uid to it.accountEmail })
        }
    }

    /** Also the same account again: it would start with a used sequence and lose what is known about the server. */
    @Test
    fun nobody_is_adopted_beside_an_owner() = syncTest {
        assertRefused("another account") { state.adopt(newOwner) }
        assertRefused("the same account") { state.adopt(newOwner.copy(uid = "uid-1")) }
        assertRefused("twice") {
            localData.forgetAccount()
            state.adopt(newOwner)
            state.adopt(newOwner)
        }
    }

    @Test
    fun only_an_owner_has_a_first_sync_to_finish() = syncTest {
        assertRefused {
            localData.forgetAccount()
            state.setFirstSyncDone()
        }
    }

    /** Both types get printed with the error of an assertion or a log line. */
    @Test
    fun the_address_of_an_account_is_not_printed() = syncTest {
        inStore {
            localData.forgetAccount()
            state.adopt(newOwner)
            listOf(newOwner, state.read()).forEach {
                assertContains(it.toString(), "uid-b")
                assertFalse("b@school.test" in it.toString(), "$it")
            }
        }
    }

    @Test
    fun a_device_id_that_the_server_would_refuse_never_gets_into_the_database() {
        listOf("", "123", "a/b", "a.b").forEach { id ->
            assertFailsWith<IllegalArgumentException>(id) { newOwner.copy(deviceId = id) }
        }
    }

    /** As in production: a file, and one connection and transaction for each thread of the pool. */
    @Test
    fun transactions_hold_on_a_file_database_with_many_threads() = runBlocking {
        val directory = Files.createTempDirectory("gradingscale-sync-test")
        val driver = JdbcSqliteDriver(
            "jdbc:sqlite:${directory.resolve("sync.db").absolutePathString()}",
            Properties().apply { put("foreign_keys", "true") },
        )
        try {
            SyncWorld.open(driver = driver, dispatcherProvider = PooledDispatchers).use { world ->
                (1..40).forEach { number ->
                    val result = world.store.transaction {
                        changes.mark(student("s$number"))
                        state.setCursor(number.toLong())
                        check(number % 2 == 0) { "odd" }
                    }
                    assertEquals(number % 2 == 0, result.isSome())
                }
                assertEquals(20, world.inStore { changes.pending() }.size)
                assertEquals(40, world.inStore { state.read() }.cursor)

                (1..20).map { async(Dispatchers.IO) { world.store.transaction { changes.pending().size } } }.awaitAll()
                    .forEach { assertEquals(Some(20), it) }
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private object PooledDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.IO
    }
}
