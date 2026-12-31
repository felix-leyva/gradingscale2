package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pull repeats the rows of the last 10 s, and an interrupted one starts again. */
class ApplyTwiceTest {
    /** One page with every line of the merge table and every reason to park. */
    private suspend fun PullTestDevice.everything() {
        edit(version(SyncRowSamples.criterionGrade, 1), version(SyncRowSamples.scale, 1))
        delete(SyncRowSamples.member.key, key(SyncCollectionType.Grades, "g0a"))
        val merged = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
        edit(version(merged, 1))
        val refusedRubric = SyncItem.Rubric(SyncRowSamples.rubric1.copy(id = "r9"), sortKey = 1)
        account.batch {
            put(version(SyncRowSamples.schoolClass, 1), rev = 4)
            put(version(SyncRowSamples.scale, 2), rev = 4)
            put(version(SyncRowSamples.member, 2), rev = 4)
            delete(key(SyncCollectionType.Grades, "g0a"), rev = 4)
            delete(SyncRowSamples.criterionGrade.key, rev = 4)
            delete(key(SyncCollectionType.Evaluations, "e2"), rev = 4)
            delete(key(SyncCollectionType.Classes, "k2"), rev = 4)
            delete(key(SyncCollectionType.RosterRows, "e1", "ben"), rev = 4)
            put(refusedRubric, rev = 1)
            put(merged.copy(rubric = merged.rubric.copy(subject = "There")), rev = 4)
            put(SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1), rev = 1)
            put(version(SyncRowSamples.student, 1), rev = 4, schema = 2)
            putRaw("comments~1") { JsonObject(mapOf("updatedAt" to JsonPrimitive(it))) }
        }
    }

    @Test
    fun the_same_page_again_changes_nothing() = syncedTest {
        everything()
        assertPull()
        val before = world.driver.dump()
        assertEquals(4, before.getValue("sync_parked").size, "${before["sync_parked"]}")
        world.driver.writes.clear()

        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump(), "all tables, with their rowids")
        assertTrue(world.driver.writes.none { "sync_parked" in it || "INTO sync_row" in it })
        assertEquals(4, reports.size, "$reports")
    }

    /**
     * What stands still must leave no trace, or sync would wake itself after every pull (#115): a class and a roster row that
     * came back and whose upload failed, a repair that SQLite refuses, a waiting row and a held one.
     */
    @Test
    fun a_pull_without_a_repair_marks_nothing() = syncedTest {
        val classK2 = key(SyncCollectionType.Classes, "k2")
        val rosterRow = SyncRowSamples.rosterRow.key
        everything()
        account.batch {
            delete(rosterRow, rev = 4)
            // Its rubric r2 needs the levels.
            delete(SyncRowSamples.scale.key, rev = 5)
        }
        world.driver.failOn = "INSERT INTO custom_level"
        assertPull()
        world.inStore { listOf(classK2, rosterRow).forEach { changes.settle(it, SyncableStatus.FAILED, "REFUSED") } }
        val before = world.driver.dump()
        val reasons = before.getValue("sync_parked").map { it["reason"] }.toSet()
        assertEquals(setOf<String?>("REFUSED", "MISSING_PARENT", "NEWER_SCHEMA", "UNDECODABLE"), reasons)
        assertEquals("REFUSED", before.getValue("sync_parked").first { it["row_key"] == "gradeScales~g1" }["reason"])
        val lastEntry = world.driver.rows("SELECT * FROM sqlite_sequence")

        repeat(2) { assertPull(isNews = false) }
        world.inStore { state.setCursor(0) }
        assertPull(isNews = false)
        assertEquals(before, world.driver.dump(), "all tables, with their rowids")
        assertEquals(lastEntry, world.driver.rows("SELECT * FROM sqlite_sequence"))
    }

    /** One repair of each kind, and beside them a row that cannot be decided and a repair whose upload failed. */
    @Test
    fun the_repairs_of_a_pull_are_made_once() = syncedTest {
        val club = key(SyncCollectionType.Classes, "k0")
        val exam = SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30)
        delete(club, SyncRowSamples.ungradedRosterRow.key, key(SyncCollectionType.GradeScales, "g0"))
        assertEquals(PushResult.Done, world.worker().push())
        val waiting = SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1)
        val childOfDead = SyncItem.Grade("g0z", "F", 0.1, scaleId = "g0", sortKey = 3)
        val kim = SyncItem.Student("kim", "Kim", sortKey = 20)
        account.batch {
            put(listOf(kim, SyncItem.ClassMember("k1", "kim", position = 5)), rev = 1)
            put(listOf(exam, SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false)), rev = 1)
            put(listOf(waiting, childOfDead, SyncItem.CriterionGrade("e1", "ben", "c9", "l1")), rev = 1)
            put(SyncItem.CriterionGrade("e2", "ben", "d1", "g1a"), rev = 1)
            delete(key(SyncCollectionType.Evaluations, "e3"), rev = 4)
        }
        assertPull()
        val marked = world.inStore { changes.pending() }.map { it.collection }.toSet()
        val repaired = setOf(
            SyncCollectionType.Classes,
            SyncCollectionType.ClassMembers,
            SyncCollectionType.RosterRows,
            SyncCollectionType.CriterionGrades,
            SyncCollectionType.Grades,
        )
        assertEquals(repaired, marked)
        assertTrue(key(SyncCollectionType.RosterRows, "e1", "kim") in world.inStore { changes.pending() })
        world.inStore { changes.settle(childOfDead.key, SyncableStatus.FAILED, "REFUSED") }
        val before = world.driver.dump()
        val lastEntry = world.driver.rows("SELECT * FROM sqlite_sequence")

        repeat(2) { assertPull(isNews = false) }
        world.inStore { state.setCursor(0) }
        assertPull(isNews = false)
        assertEquals(before - "sync_state", world.driver.dump() - "sync_state", "all tables, with their rowids")
        assertEquals(lastEntry, world.driver.rows("SELECT * FROM sqlite_sequence"))
    }

    /** Kept here, or deleted here and written back. Its entry waits for the push, unless the server never heard of the deletion. */
    @Test
    fun the_return_of_a_rubric_is_made_once() {
        val rubric = SyncRowSamples.debate
        val exam = SyncItem.Evaluation("e9", "r9", "New", "k1", sortKey = 30)
        val examRows = listOf("ben", SyncRowSamples.ADA).mapIndexed { index, pupil ->
            SyncItem.RosterRow("e9", pupil, position = index, leftClass = false)
        }
        val ways = mapOf<String, suspend PullTestDevice.() -> Unit>(
            "kept" to { account.delete(rubric.key, rev = 4, kept = version(rubric, 1)) },
            "kept, an edit merged" to {
                edit(rubric.copy(rubric = rubric.rubric.copy(subject = "Latin")))
                account.delete(rubric.key, rev = 4, kept = version(rubric, 1))
            },
            "deleted here" to {
                delete(rubric.key)
                assertEquals(PushResult.Done, world.worker().push())
            },
            "deleted here, not sent" to { delete(rubric.key) },
        )
        ways.forEach { (name, deleteRubric) ->
            syncedTest {
                account.put(rubric, rev = 3)
                assertPull()
                deleteRubric()
                account.put(examRows + exam, rev = 1)
                assertPull()
                assertTrue(row(rubric.key) in snapshot() && row(exam.key) in snapshot(), name)
                val marked = if (name == "deleted here, not sent") emptyList() else listOf(rubric.key)
                assertEquals(marked, world.inStore { changes.pending() }, name)
                val before = world.driver.dump()
                val lastEntry = world.driver.rows("SELECT * FROM sqlite_sequence")

                repeat(2) { assertPull(isNews = false) }
                world.inStore { state.setCursor(0) }
                assertPull(isNews = false)
                assertEquals(before - "sync_state", world.driver.dump() - "sync_state", name)
                assertEquals(lastEntry, world.driver.rows("SELECT * FROM sqlite_sequence"), name)
            }
        }
    }

    @Test
    fun the_same_rows_from_the_start_change_nothing() = syncedTest {
        everything()
        assertPull()
        val before = snapshot()
        world.inStore { state.setCursor(0) }
        assertPull(isNews = false)
        assertEquals(before, snapshot())
    }

    @Test
    fun an_older_page_after_a_newer_one_leaves_the_cursor() = syncedTest {
        val cursor = world.inStore { state.read() }.cursor
        world.inStore { state.setCursor(cursor + 5_000) }
        val changed = changesOf { assertPull(isNews = false) }
        assertEquals(emptyMap(), changed, "the rows of the overlap are older than the cursor")
    }
}
