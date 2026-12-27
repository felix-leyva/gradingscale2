package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * One savepoint for each server row in a transaction, on a file database as in production. What was stored is read through a
 * second connection after the commit: SQLDelight can roll the whole transaction back while the calls report success.
 */
class SqlSavepointTest {
    private val directory: Path = Files.createTempDirectory("gradingscale-savepoint-test")
    private val url = "jdbc:sqlite:${directory.resolve("sync.db").absolutePathString()}"

    private val first = SyncItem.Student("s1", "Eve", sortKey = 20)
    private val last = SyncItem.Student("s2", "Mia", sortKey = 21)

    /** Its criterion c2 belongs to r1, so the insert fails after the row of the rubric is written. */
    private val refusedRubric = SyncItem.Rubric(SyncRowSamples.rubric1.copy(id = "r9"), sortKey = 1)

    /** Not the student ben, but his grade; its write, its known row and its entry all have to be undone. */
    private val changedGrade = SyncItem.CriterionGrade("e1", "ben", "c1a", "l1", exactPercent = 0.9)

    @AfterTest
    fun tearDown() {
        directory.toFile().deleteRecursively()
    }

    private fun connect() = JdbcSqliteDriver(url, createJvmSqliteProperties())

    private fun fileTest(driver: SqlDriver = connect(), block: suspend SyncWorld.() -> Unit) = runBlocking {
        SyncWorld.open(driver = driver).use {
            it.takeOver()
            it.block()
        }
    }

    private suspend fun <T> fromSecondConnection(read: suspend (SqlDriver) -> T): T = connect().use { read(it) }

    private suspend fun committed() = fromSecondConnection { it.dump() }

    /** Everything that belongs to one row, as the applier will do it. */
    private suspend fun SyncTransaction.takeOverRow(item: SyncItem): Option<Unit> = savepoint {
        rowWriter.write(item)
        knownRows.put(KnownRow(item.key, rev = 4, isDeleted = false, hash = ContentHash.of(item), base = SyncBase.of(item)))
        changes.drop(item.key)
        parkedRows.remove("parked-${item.key.components.first()}")
    }

    /** One transaction like a page: capture off, [rows], cursor, capture on. */
    private suspend fun SyncWorld.page(rows: suspend SyncTransaction.() -> Unit): Option<Unit> = store.transaction {
        state.setCapture(false)
        rows()
        state.setCursor(77)
        state.setCapture(true)
    }

    private suspend fun assertCommitted(isTakenOver: Boolean, item: SyncItem) = fromSecondConnection { driver ->
        SyncWorld.reopen(driver).use { world ->
            val stored = world.inStore { localRows.read(item.key) }
            assertEquals(isTakenOver, (stored as? LocalRow.Present)?.item == item, "${item.key}")
            assertEquals(isTakenOver, world.inStore { knownRows.find(item.key) } != null, "${item.key}")
        }
    }

    private suspend fun assertPageEnd() = fromSecondConnection {
        assertEquals("77 1", it.value("SELECT cursor || ' ' || capture FROM sync_state"))
    }

    @Test
    fun a_refused_rubric_at_the_end_leaves_the_rows_before_it() = fileTest {
        val result = page {
            assertEquals(Some(Unit), takeOverRow(first))
            assertEquals(None, takeOverRow(refusedRubric))
        }
        assertEquals(Some(Unit), result)
        assertCommitted(true, first)
        assertCommitted(false, refusedRubric)
        assertEquals("0", fromSecondConnection { it.value("SELECT COUNT(*) FROM rubric WHERE id = 'r9'") })
        assertPageEnd()
    }

    @Test
    fun a_refused_rubric_in_the_middle_leaves_the_rows_around_it() = fileTest {
        val result = page {
            assertEquals(Some(Unit), takeOverRow(first))
            assertEquals(None, takeOverRow(refusedRubric))
            assertEquals(None, takeOverRow(refusedRubric), "and again")
            assertEquals(Some(Unit), takeOverRow(last))
        }
        assertEquals(Some(Unit), result)
        assertCommitted(true, first)
        assertCommitted(false, refusedRubric)
        assertCommitted(true, last)
        assertPageEnd()
    }

    @Test
    fun a_refused_delete_leaves_the_row_and_all_below_it() = fileTest {
        listOf("DELETE FROM rubric" to "r1", "DELETE FROM school_class" to "k0").forEach { (failingStatement, id) ->
            val collection = if (id == "r1") SyncCollectionType.Rubrics else SyncCollectionType.Classes
            val before = committed().filterKeys { it != "sync_state" }
            val result = page {
                driver.failOn = failingStatement
                assertEquals(None, savepoint { rowWriter.delete(key(collection, id)) })
                driver.failOn = null
            }
            assertEquals(Some(Unit), result)
            assertEquals(before, committed().filterKeys { it != "sync_state" })
        }
        page { assertEquals(None, savepoint { rowWriter.delete(key(SyncCollectionType.Classes, "k1")) }, "a foreign key") }
        assertEquals("2", fromSecondConnection { it.value("SELECT COUNT(*) FROM class_student WHERE class_id = 'k1'") })
        assertPageEnd()
    }

    /** Whatever statement of the row fails, nothing of the row is stored, and the rows around it are. */
    @Test
    fun each_statement_of_a_row_can_fail_alone() = fileTest {
        listOf(changedGrade, SyncItem.Rubric(SyncRowSamples.rubric1.copy(name = "Essay B"), sortKey = 6)).forEach { item ->
            prepare(item.key)
            val statements = statementsOf { takeOverRow(item) }.filterNot { it.contains("SAVEPOINT") || it.startsWith("RELEASE") }
            assertTrue(statements.size >= 4, "content, sync_row, syncable, sync_parked: $statements")
            statements.forEach { statement ->
                prepare(item.key)
                val before = committed()
                val result = page {
                    assertEquals(Some(Unit), takeOverRow(first))
                    driver.failOn = statement
                    assertEquals(None, takeOverRow(item), statement)
                    driver.failOn = null
                    assertEquals(Some(Unit), takeOverRow(last))
                }
                assertEquals(Some(Unit), result, statement)

                val after = committed()
                val untouched = before.keys - setOf("student", "sync_row", "sync_state")
                untouched.forEach { assertEquals(before[it], after[it], "$it after: $statement") }
                assertCommitted(false, item)
                assertCommitted(true, first)
                assertCommitted(true, last)
                assertPageEnd()
            }
        }
    }

    /** An unsent edit and a parked copy of the row, and nothing known; first and last are not here yet. */
    private suspend fun SyncWorld.prepare(key: RowKey) {
        driver.sql("DELETE FROM student WHERE id IN ('s1', 's2')")
        driver.sql("DELETE FROM sync_row")
        driver.sql("DELETE FROM syncable")
        inStore {
            changes.mark(key)
            parkedRows.park(ParkedRow("parked-${key.components.first()}", rev = 3, "{}", ParkReason.REFUSED, "1"))
        }
    }

    private suspend fun SyncWorld.statementsOf(write: suspend SyncTransaction.() -> Unit): List<String> {
        driver.writes.clear()
        store.transaction {
            write()
            error("only to see the statements")
        }
        return driver.writes.distinct()
    }

    @Test
    fun a_result_is_passed_on_and_null_is_one() = fileTest {
        assertEquals(Some("result"), inStore { savepoint { "result" } })
        assertEquals(Some(null), inStore { savepoint { null } })
    }

    @Test
    fun a_failure_after_a_savepoint_rolls_it_back_too() = fileTest {
        val before = committed()
        assertEquals(
            None,
            store.transaction {
                assertEquals(Some(Unit), takeOverRow(first))
                error("late")
            },
        )
        assertEquals(before, committed())
    }

    @Test
    fun a_cancellation_passes_and_undoes_everything() = fileTest {
        val before = committed()
        assertFailsWith<CancellationException> {
            page {
                takeOverRow(first)
                savepoint { throw CancellationException("stopped") }
            }
        }
        assertEquals(before, committed())
    }

    /** They are bugs of the engine, not refused rows, and must not end as parked ones. */
    @Test
    fun what_fails_the_transaction_does_so_in_a_savepoint_too() = fileTest {
        val student = first.key
        val calls = mapOf<String, suspend SyncTransaction.() -> Unit>(
            "mark with capture off" to { changes.mark(student) },
            "settle as SENT" to { changes.settle(student, SyncableStatus.SENT, null) },
            "no batch" to { outbox.clear("b1") },
            "not a state in flight" to { outbox.mark("b1", SyncableStatus.PENDING) },
        )
        val before = committed()
        calls.forEach { (name, call) -> assertEquals(None, page { savepoint { call() } }, name) }
        assertEquals(before, committed())

        driver.sql("DELETE FROM sync_state")
        assertEquals(None, store.transaction { savepoint { state.read() } }, "the state is lost")
    }

    /** On a full disk SQLite can roll back by itself. Then there is no savepoint left, and the rows before it are gone. */
    @Test
    fun a_transaction_that_sqlite_ended_is_not_stored() = fileTest {
        val before = committed()
        val result = page {
            takeOverRow(first)
            savepoint {
                driver.sql("ROLLBACK")
                error("database or disk is full")
            }
        }
        assertEquals(None, result)
        assertEquals(before, committed())
        repeat(20) { assertEquals(Some(Unit), page { takeOverRow(first) }, "$it") }
        assertCommitted(true, first)
    }

    @Test
    fun a_failing_savepoint_statement_fails_the_transaction() = fileTest {
        listOf("SAVEPOINT", "ROLLBACK TO", "RELEASE").forEach { statement ->
            val before = committed()
            val result = page {
                takeOverRow(first)
                driver.failOn = statement
                savepoint { error("refused") }
            }
            driver.failOn = null
            assertEquals(None, result, statement)
            assertEquals(before, committed(), statement)
        }
        assertNotEquals(None, page { takeOverRow(first) }, "the connection still works")
    }
}
