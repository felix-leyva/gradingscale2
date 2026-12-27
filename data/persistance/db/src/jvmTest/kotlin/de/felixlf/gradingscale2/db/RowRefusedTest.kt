package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.left
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.emptyTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.seed
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PullProblem
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.path.absolutePathString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * SQLite refuses one row of a page. On a file database, as in production, what was stored is read through a second connection
 * after the commit: SQLDelight can roll the whole page back while the calls report success.
 */
class RowRefusedTest {
    private val directory: Path = Files.createTempDirectory("gradingscale-refused-test")
    private val url = "jdbc:sqlite:${directory.resolve("sync.db").absolutePathString()}"

    /** Its criteria belong to r1 already, so an insert fails after the row of the rubric is written. */
    private val refusedRubric = SyncItem.Rubric(SyncRowSamples.rubric1.copy(id = "r9"), sortKey = 1)
    private val eve = SyncItem.Student("eve", "Eve", sortKey = 20)
    private val scale = SyncItem.GradeScale("g7", "New", 10.0, sortKey = 30)

    @AfterTest
    fun tearDown() {
        directory.toFile().deleteRecursively()
    }

    private fun connect() = JdbcSqliteDriver(url, createJvmSqliteProperties())

    private fun fileTest(block: suspend PullTestDevice.() -> Unit) = runBlocking {
        val account = ServerAccount(FakeSyncServer())
        SyncWorld.open(account.server, driver = connect()).use { world ->
            PullTestDevice(world, account).run {
                seed()
                block()
            }
        }
    }

    private suspend fun PullTestDevice.committed(): Map<String, String> =
        connect().use { driver -> SyncWorld.reopen(driver).use { PullTestDevice(it, account).snapshot() } }

    private fun takenOver(item: SyncItem, rev: Long) = mapOf(row(item.key) to ContentHash.of(item), known(item.key) to alive(item, rev))

    @Test
    fun a_refused_row_at_the_end_or_in_the_middle_leaves_the_rows_around_it() {
        val atTheEnd = listOf(scale, refusedRubric)
        val inTheMiddle = listOf(scale, refusedRubric, eve)
        listOf(atTheEnd, inTheMiddle).forEach { items ->
            fileTest {
                val before = committed()
                account.put(items, rev = 1)
                assertPull()
                val expected = (items - refusedRubric).fold(before) { all, item -> all + takenOver(item, rev = 1) } +
                    mapOf(parked(refusedRubric.key) to waits(ParkReason.REFUSED, 1), "cursor" to "${account.now}")
                assertEquals(expected, committed())
                assertEquals("true", committed()["capture"])
                assertEquals(listOf("rubrics REFUSED"), reports)
            }
            Files.delete(directory.resolve("sync.db"))
        }
    }

    @Test
    fun a_refused_row_is_taken_over_by_an_empty_pull_once_the_cause_is_gone() = syncedTest {
        account.put(refusedRubric, rev = 1)
        assertPull()
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "refused again, without a trace")

        delete(SyncRowSamples.rubric.key)
        val changed = changesOf { assertPull() }
        assertEquals(takenOver(refusedRubric, rev = 1) + (parked(refusedRubric.key) to GONE), changed)
    }

    @Test
    fun a_local_edit_of_a_refused_row_frees_it() = syncedTest {
        val ada = SyncRowSamples.student
        account.put(version(ada, 1), rev = 4)
        world.driver.failOn = "UPDATE student"
        assertPull()
        assertEquals(waits(ParkReason.REFUSED, 4), snapshot()[parked(ada.key)])
        world.driver.failOn = null

        edit(version(ada, 2))
        world.driver.failOn = "UPDATE student"
        val changed = changesOf { assertPull() }
        assertEquals(mapOf(known(ada.key) to alive(version(ada, 1), 4), parked(ada.key) to GONE), changed, "nothing SQLite could refuse")
        assertEquals(PENDING, snapshot()[entry(ada.key)])
    }

    @Test
    fun a_refused_delete_leaves_the_row_and_is_tried_again() = syncedTest {
        val rubric = SyncRowSamples.rubric
        account.batch {
            delete(rubric.key, rev = 4)
            put(eve, rev = 1)
        }
        world.driver.failOn = "DELETE FROM rubric "
        val refused = changesOf { assertPull() }
        val waiting = mapOf(parked(rubric.key) to waits(ParkReason.REFUSED, 4), "cursor" to "${account.now}")
        assertEquals(takenOver(eve, rev = 1) + waiting, refused)

        world.driver.failOn = null
        val changed = changesOf { assertPull() }
        assertEquals(GONE, changed[row(rubric.key)])
        assertEquals(GONE, changed[parked(rubric.key)])
    }

    /**
     * Whatever write of the page fails: if it belongs to a row, that row alone is missing and parked; if not, nothing of the
     * page is stored. Here one row has all a row can have: content, `sync_row`, an entry and a parked copy.
     */
    @Test
    fun each_write_of_a_page_can_fail_alone() {
        val target = version(SyncRowSamples.rubric, 1) as SyncItem.Rubric
        var place = 0
        var ofTheRow = 0
        var ofThePage = 0
        var isPastTheEnd = false
        while (!isPastTheEnd) {
            syncedTest {
                mark(target.key)
                account.put(target.copy(sortKey = 99), rev = 4)
                world.driver.failOn = "UPDATE rubric"
                assertPull()
                world.driver.failOn = null
                account.batch {
                    put(scale, rev = 1)
                    put(target, rev = 5)
                    put(eve, rev = 1)
                }
                val before = snapshot()
                val tables = world.driver.dump()
                val savepoints = mutableListOf<Int>()
                var isInTarget = false
                world.driver.writes.clear()
                world.driver.onWrite = { index, sql ->
                    if (sql.startsWith("SAVEPOINT")) savepoints += index
                    if (index == place) {
                        isInTarget = savepoints.size == 2 && sql != "SAVEPOINT sync_row" && !sql.startsWith("RELEASE")
                        error("disk full")
                    }
                }
                val result = pull()
                world.driver.onWrite = { _, _ -> }
                isPastTheEnd = world.driver.writes.size <= place
                when {
                    isPastTheEnd -> assertTrue(result.isRight())
                    isInTarget -> {
                        ofTheRow++
                        val expected = before + takenOver(scale, 1) + takenOver(eve, 1) +
                            mapOf(parked(target.key) to waits(ParkReason.REFUSED, 5), "cursor" to "${account.now}")
                        assertEquals(expected, snapshot(), world.driver.writes[place])
                    }
                    result.isLeft() -> {
                        ofThePage++
                        assertEquals(PullProblem.NotStored.left(), result)
                        assertEquals(tables, world.driver.dump(), world.driver.writes[place])
                    }
                }
                if (!isPastTheEnd) {
                    assertPull()
                    val expected = before + takenOver(scale, 1) + takenOver(target, 5) + takenOver(eve, 1) + ("cursor" to "${account.now}")
                    assertEquals(expected - parked(target.key) - entry(target.key), snapshot(), "the next pull repairs it")
                }
            }
            place++
        }
        assertTrue(ofTheRow >= 6, "$ofTheRow")
        assertTrue(ofThePage >= 6, "$ofThePage")
    }

    /** On a full disk SQLite can end the transaction by itself. Then there is no savepoint left. */
    @Test
    fun a_page_whose_transaction_sqlite_ended_is_not_stored() = fileTest {
        account.put(listOf(scale, eve), rev = 1)
        val before = committed()
        world.driver.onWrite = { _, sql ->
            if (sql.startsWith("INSERT INTO student")) {
                world.driver.onWrite = { _, _ -> }
                world.driver.execute(null, "ROLLBACK", 0)
                error("database or disk is full")
            }
        }
        assertEquals(PullProblem.NotStored.left(), pull())
        assertEquals(before, committed(), "cursor and capture too")
        assertPull()
        assertEquals(before + takenOver(scale, 1) + takenOver(eve, 1) + ("cursor" to "${account.now}"), committed())
    }

    @Test
    fun a_cancellation_passes_and_leaves_nothing() = fileTest {
        account.put(listOf(scale, eve), rev = 1)
        val before = committed()
        world.driver.onWrite = { _, sql -> if (sql.startsWith("INSERT INTO student")) throw CancellationException("stopped") }
        assertFailsWith<CancellationException> { pull() }
        world.driver.onWrite = { _, _ -> }
        assertEquals(before, committed())
    }

    @Test
    fun a_row_of_a_refused_parent_waits_for_it() = emptyTest {
        account.put(SyncRowSamples.all, rev = 1)
        world.driver.failOn = "INSERT INTO evaluation "
        assertPull()
        assertNull(snapshot()[row(SyncRowSamples.evaluation.key)])
        assertEquals(waits(ParkReason.REFUSED, 1), snapshot()[parked(SyncRowSamples.evaluation.key)])
        assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(SyncRowSamples.criterionGrade.key)])
        world.driver.failOn = null
        assertPull()
        SyncRowSamples.all.forEach { assertEquals(ContentHash.of(it), snapshot()[row(it.key)], "${it.key}") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }
}
