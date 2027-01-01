package de.felixlf.gradingscale2.db

import app.cash.turbine.test
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Every collection with children and with neighbours that share a part of the key. */
class SqlLocalRowDeleteTest {
    private val scale = key(SyncCollectionType.GradeScales, "g1")
    private val rubric = key(SyncCollectionType.Rubrics, "r1")
    private val club = key(SyncCollectionType.Classes, "k0")
    private val ada = key(SyncCollectionType.Students, ADA)
    private val exam = key(SyncCollectionType.Evaluations, "e1")
    private val rosterRow = key(SyncCollectionType.RosterRows, "e1", ADA)

    /** What the server knows as rows of their own below each key. */
    private val below: Map<RowKey, Set<RowKey>> = mapOf(
        scale to setOf(key(SyncCollectionType.Grades, "g1a"), key(SyncCollectionType.Grades, "g1b")),
        key(SyncCollectionType.Grades, "g1a") to emptySet(),
        rubric to setOf(
            exam,
            key(SyncCollectionType.Evaluations, "e3"),
            rosterRow,
            key(SyncCollectionType.RosterRows, "e1", "ben"),
            key(SyncCollectionType.RosterRows, "e3", ADA),
            key(SyncCollectionType.RosterRows, "e3", "ben"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"),
            key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a"),
            key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b"),
        ),
        club to setOf(key(SyncCollectionType.ClassMembers, "k0", "ben")),
        ada to setOf(
            key(SyncCollectionType.ClassMembers, "k1", ADA),
            key(SyncCollectionType.ClassMembers, "k2", ADA),
            rosterRow,
            key(SyncCollectionType.RosterRows, "e2", ADA),
            key(SyncCollectionType.RosterRows, "e3", ADA),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"),
            key(SyncCollectionType.CriterionGrades, "e2", ADA, "d1"),
            key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b"),
        ),
        key(SyncCollectionType.ClassMembers, "k1", ADA) to emptySet(),
        exam to setOf(
            rosterRow,
            key(SyncCollectionType.RosterRows, "e1", "ben"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"),
            key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a"),
        ),
        rosterRow to setOf(
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a"),
            key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"),
        ),
        key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a") to emptySet(),
    )

    private suspend fun SyncWorld.delete(key: RowKey) = inStore {
        state.setCapture(false)
        rowWriter.delete(key)
        state.setCapture(true)
    }

    private suspend fun SyncWorld.unsentBelow(key: RowKey): List<RowKey> = inStore { rowWriter.unsentBelow(key) }

    private suspend fun SyncWorld.isInUse(key: RowKey): Boolean = inStore { rowWriter.isInUse(key) }

    /** Marks as in `syncable`, of all entity tables. */
    private suspend fun SyncWorld.storedMarks(): Set<String> {
        val tables = driver.dump()
        return SyncedTable.entries.flatMap { synced -> tables.getValue(synced.table).map(synced::markOf) }.toSet()
    }

    private fun mark(key: RowKey) = (listOf(key.collection.wireName) + key.components).joinToString("~")

    @Test
    fun a_row_goes_with_everything_below_it_and_nothing_else() {
        assertEquals(SyncCollectionType.entries.toList(), below.keys.map { it.collection })
        below.forEach { (key, children) ->
            syncTest {
                takeOver()
                val before = storedMarks()
                delete(key)
                assertEquals((children + key).map(::mark).toSet(), before - storedMarks(), "$key")
                assertEquals(0, daos.foreignKeyViolations())
                assertEquals(emptyList(), driver.rows("SELECT * FROM syncable"), "no local change")

                val after = driver.dump()
                delete(key)
                assertEquals(after, driver.dump(), "a row that is not stored")
            }
        }
    }

    @Test
    fun every_table_that_lost_a_row_is_reported_to_the_screens() = below.keys.forEach { key ->
        syncTest {
            takeOver()
            val before = driver.dump()
            val reported = reportedTables { delete(key) }
            val after = driver.dump()
            val changed = SyncedTable.entries.map { it.table }.filter { before.getValue(it) != after.getValue(it) }.toSet()
            assertTrue(changed.isNotEmpty())
            assertEquals(emptySet(), changed - reported, "$key")
        }
    }

    @Test
    fun an_open_screen_loses_the_grades_of_a_deleted_student() = syncTest {
        takeOver()
        daos.gradeDao.getGradesForEvaluation("e1").test {
            assertEquals(3, awaitItem().size)
            delete(ada)
            assertEquals(listOf("ben"), awaitItem().map { it.studentId })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun a_class_with_evaluations_is_refused() = syncTest {
        takeOver()
        val before = driver.dump()
        assertTrue(store.transaction { rowWriter.delete(key(SyncCollectionType.Classes, "k1")) }.isNone())
        assertEquals(before, driver.dump())
    }

    @Test
    fun unsent_rows_below_a_key_are_those_that_go_with_it() = syncTest {
        takeOver()
        val keys = SyncRowSamples.all.map { it.key }
        inStore { keys.forEach { changes.mark(it) } }
        below.forEach { (key, children) ->
            val unsent = unsentBelow(key)
            assertEquals(children, unsent.toSet(), "$key")
            assertEquals(children.size, unsent.size, "$key: each once")
        }
        assertEquals(
            setOf(key(SyncCollectionType.ClassMembers, "k1", ADA), key(SyncCollectionType.ClassMembers, "k1", "ben")),
            unsentBelow(key(SyncCollectionType.Classes, "k1")).toSet(),
        )
    }

    @Test
    fun only_stored_rows_with_a_pending_or_failed_entry_are_unsent() = syncTest {
        takeOver()
        val pending = key(SyncCollectionType.CriterionGrades, "e1", ADA, "c1a")
        val failed = key(SyncCollectionType.RosterRows, "e2", ADA)
        val sending = key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2")
        val discarded = key(SyncCollectionType.CriterionGrades, "e2", ADA, "d1")
        val deletedHere = key(SyncCollectionType.ClassMembers, "k2", ADA)
        inStore {
            listOf(sending, discarded, failed, pending).forEach { changes.mark(it) }
            changes.settle(discarded, SyncableStatus.DISCARDED, "students~x")
            changes.settle(failed, SyncableStatus.FAILED, "REFUSED")
            outbox.freeze(FrozenBatch("b1", 1, "{}"), persistentListOf(FrozenRow(sending, rev = 2, hash = "h")))
        }
        driver.sql("DELETE FROM class_student WHERE class_id = 'k2'")
        assertEquals(SyncableStatus.PENDING, inStore { changes.unsent(deletedHere) })

        assertEquals(setOf(pending, failed), unsentBelow(ada).toSet())
        assertEquals(listOf(pending), unsentBelow(rubric))
        assertEquals(listOf(pending), unsentBelow(exam))
        assertEquals(listOf(pending), unsentBelow(rosterRow))
        assertEquals(emptyList(), unsentBelow(key(SyncCollectionType.Classes, "k2")))
    }

    /** The other device switched the rubric of the evaluation; the tombstones of its old grades are still on their way. */
    @Test
    fun a_grade_of_a_switched_evaluation_goes_with_its_criterion() = syncTest {
        takeOver()
        // Past the writer, which takes the grade along: older development data can have it
        inStore { state.setCapture(false) }
        driver.sql("UPDATE evaluation SET rubric_id = 'r2' WHERE id = 'e3'")
        inStore { state.setCapture(true) }
        val grade = key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b")
        inStore { changes.mark(grade) }

        assertEquals(listOf(grade), unsentBelow(rubric))
        assertEquals(listOf(grade), unsentBelow(key(SyncCollectionType.Rubrics, "r2")))
        delete(rubric)
        assertFalse(mark(grade) in storedMarks())
        assertTrue("evaluations~e3" in storedMarks())
    }

    @Test
    fun a_class_is_in_use_while_it_has_an_evaluation() = syncTest {
        takeOver()
        assertFalse(isInUse(club))
        assertTrue(isInUse(key(SyncCollectionType.Classes, "k2")))
        delete(key(SyncCollectionType.Evaluations, "e3"))
        assertFalse(isInUse(key(SyncCollectionType.Classes, "k2")))
        assertFalse(isInUse(key(SyncCollectionType.Classes, "gone")))
    }

    @Test
    fun a_rubric_is_in_use_while_it_has_an_evaluation() = syncTest {
        takeOver(SyncRowSamples.all + SyncRowSamples.unusedRubric)
        assertFalse(isInUse(SyncRowSamples.unusedRubric.key))
        assertTrue(isInUse(rubric))
        delete(key(SyncCollectionType.Evaluations, "e1"))
        assertTrue(isInUse(rubric), "one of two is left")
        delete(key(SyncCollectionType.Evaluations, "e3"))
        assertFalse(isInUse(rubric))
        assertFalse(isInUse(key(SyncCollectionType.Rubrics, "gone")))
    }

    @Test
    fun a_roster_row_is_in_use_while_it_has_a_grade() = syncTest {
        takeOver()
        assertFalse(isInUse(SyncRowSamples.ungradedRosterRow.key))
        val ofBen = key(SyncCollectionType.RosterRows, "e1", "ben")
        assertTrue(isInUse(ofBen))
        delete(key(SyncCollectionType.CriterionGrades, "e1", "ben", "c1a"))
        assertFalse(isInUse(ofBen), "grades of others in this evaluation do not count")
        assertTrue(isInUse(rosterRow))
        delete(rosterRow)
        assertFalse(isInUse(rosterRow))
    }

    @Test
    fun no_other_row_is_in_use() = syncTest {
        takeOver()
        val neededByOthers = setOf(SyncCollectionType.Classes, SyncCollectionType.Rubrics, SyncCollectionType.RosterRows)
        SyncRowSamples.all.filter { it.key.collection !in neededByOthers }.forEach { assertFalse(isInUse(it.key), "${it.key}") }
    }
}
