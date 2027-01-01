package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Each collection in a database with other rows of it, some of which share a part of the key. */
class SqlLocalRowWriterTest {
    private val samples = SyncRowSamples

    /** One row per collection, and the same row with another value in every field that is not its key. */
    private val changes: List<Change> = listOf(
        Change(samples.scale, SyncItem.GradeScale("g1", "Punkte", 20.0, sortKey = 0, sourceShareId = "share-9")),
        Change(samples.grade, SyncItem.Grade("g1a", "sehr gut", 0.92, scaleId = "g0", sortKey = -3)),
        Change(samples.rubric, SyncItem.Rubric(changedRubric, sortKey = -1, sourceShareId = "share-8")),
        Change(samples.schoolClass, SyncItem.SchoolClass("k1", "10b", archived = true, sortKey = 0)),
        Change(samples.student, SyncItem.Student(ADA, "Ada L.", sortKey = 0)),
        Change(samples.member, SyncItem.ClassMember("k1", ADA, position = 0)),
        Change(samples.evaluation, SyncItem.Evaluation("e1", "r2", "Exam B", "k2", sortKey = 0)),
        Change(samples.rosterRow, SyncItem.RosterRow("e1", ADA, position = 0, leftClass = true)),
        Change(samples.criterionGrade, SyncItem.CriterionGrade("e1", ADA, "c1a", "l2", exactPercent = 0.0)),
    )

    private val gradesLostByRubricChange =
        samples.all.filter { it is SyncItem.CriterionGrade && it.criterionId in setOf("c1b", "c2") }.toSet()

    private val gradesLostByEvaluationChange =
        samples.all.filter { it is SyncItem.CriterionGrade && it.evaluationId == "e1" }.toSet()

    private class Change(val before: SyncItem, val after: SyncItem)

    private suspend fun SyncWorld.read(item: SyncItem): SyncItem =
        assertIs<LocalRow.Present>(inStore { localRows.read(item.key) }, "${item.key}").item

    private suspend fun SyncWorld.assertStored(items: List<SyncItem>) = items.forEach { item ->
        val stored = read(item)
        assertEquals(item, stored)
        assertEquals(ContentHash.of(item), ContentHash.of(stored), "${item.key}: it would be sent back for ever")
    }

    private suspend fun SyncWorld.entityRows() = driver.dump().filterKeys { table -> SyncedTable.entries.any { it.table == table } }

    @Test
    fun every_collection_is_covered() =
        assertEquals(SyncCollectionType.entries.toList(), changes.map { it.before.key.collection })

    @Test
    fun an_unknown_row_is_inserted_as_it_is_on_the_server() = syncTest {
        takeOver()
        assertStored(samples.all)
        assertEquals(emptyList(), driver.rows("SELECT * FROM syncable"), "no local change")
        assertEquals(0, daos.foreignKeyViolations())
    }

    @Test
    fun a_stored_row_is_updated_in_place_and_no_other_changes() = changes.forEach { change ->
        syncTest {
            takeOver()
            takeOver(listOf(change.after))

            val lost = when (change.after) {
                is SyncItem.Rubric -> gradesLostByRubricChange
                is SyncItem.Evaluation -> gradesLostByEvaluationChange
                else -> emptySet()
            }
            assertStored((samples.all - lost).map { if (it.key == change.after.key) change.after else it })
            assertEquals(emptyList(), driver.rows("SELECT * FROM syncable"))
        }
    }

    /** From the columns of the table, so that a new one cannot be forgotten in SyncApply.sq. */
    @Test
    fun an_update_writes_every_column_of_the_row() = syncTest {
        takeOver()
        val before = entityRows()
        val (evaluations, others) = changes.map { it.after }.partition { it is SyncItem.Evaluation }
        takeOver(others)
        val grades = entityRows().getValue(SyncedTable.CRITERION_GRADE.table)
        // Last, because it gets another rubric and takes its grades along.
        takeOver(evaluations)
        val after = entityRows() + (SyncedTable.CRITERION_GRADE.table to grades)

        SyncedTable.entries.forEach { synced ->
            val columns = driver.rows("PRAGMA table_info(${synced.table})").filter { it["pk"] == "0" }.map { it.getValue("name")!! }
            val oldRows = before.getValue(synced.table).associateBy { it.getValue("stored_rowid") }
            val changed = after.getValue(synced.table).flatMap { row ->
                oldRows[row["stored_rowid"]].orEmpty().filter { (column, value) -> row[column] != value }.keys
            }.toSet()
            val replaced = setOf(SyncedTable.CUSTOM_LEVEL, SyncedTable.DESCRIPTOR)
            // A criterion of another rubric is refused.
            val fixed = if (synced == SyncedTable.CRITERION) setOf("rubric_id") else emptySet()
            if (synced !in replaced) assertEquals(emptySet(), columns.toSet() - fixed - changed, synced.table)
        }
    }

    @Test
    fun a_nullable_field_becomes_null_and_back() = listOf(
        Change(samples.scale, samples.scale.copy(sourceShareId = null)),
        Change(samples.rubric, SyncItem.Rubric(samples.rubric1.copy(subject = null), sortKey = 5, sourceShareId = null)),
        Change(samples.criterionGrade, samples.criterionGrade.copy(exactPercent = null)),
    ).forEach { change ->
        syncTest {
            takeOver()
            listOf(change.after, change.before, change.after).forEach {
                takeOver(listOf(it))
                assertStored(listOf(it))
            }
        }
    }

    @Test
    fun an_updated_parent_keeps_its_children() = syncTest {
        takeOver()
        val sameRubric = SyncItem.Evaluation("e1", "r1", "Exam B", "k1", sortKey = 0)
        val parents = setOf(SyncCollectionType.GradeScales, SyncCollectionType.Classes, SyncCollectionType.Students)
        takeOver(changes.map { it.after }.filter { it.key.collection in parents } + sameRubric)
        assertStored(samples.all.filter { it.key.collection !in parents && it.key != sameRubric.key })
    }

    @Test
    fun a_rubric_loses_only_the_grades_of_criteria_that_are_gone_or_no_leaves() = syncTest {
        takeOver()
        takeOver(listOf(SyncItem.Rubric(changedRubric, sortKey = 5)))

        val grades = samples.all.filterIsInstance<SyncItem.CriterionGrade>()
        assertEquals(2, gradesLostByRubricChange.size)
        assertStored(grades - gradesLostByRubricChange)
        gradesLostByRubricChange.forEach { assertEquals(LocalRow.Gone, inStore { localRows.read(it.key) }, "${it.key}") }
    }

    /** Whatever this lists goes, and nothing else: the engine sets it aside, and what it misses would be gone without a word. */
    @Test
    fun an_evaluation_loses_the_grades_on_every_rubric_but_the_new_one() = syncTest {
        val debate = samples.debate
        val onDebate = SyncItem.CriterionGrade("e1", "ben", "n2", "m1")
        takeOver(samples.all + debate)
        inStore { state.setCapture(false) }
        driver.sql("INSERT INTO criterion_grade VALUES ('e1', 'ben', 'n2', 'm1', NULL)")
        driver.sql("UPDATE criterion_grade SET exact_percent = 7.5 WHERE evaluation_id = 'e1' AND criterion_id = 'c2'")
        inStore { state.setCapture(true) }
        suspend fun lostBy(evaluation: SyncItem.Evaluation) = inStore { rowWriter.gradesLostBy(evaluation) }.map { it.key }

        val moved = samples.evaluation.copy(rubricId = "r2")
        val ofBen = SyncItem.CriterionGrade("e1", "ben", "c1a", "l2")
        val inOrder = listOf(ofBen.key, onDebate.key, samples.criterionGrade.key, key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2"))
        assertEquals(inOrder, lostBy(moved), "by pupil and criterion, the damaged percentage too")
        assertEquals(listOf(onDebate.key), lostBy(samples.evaluation), "the rubric stays")
        assertEquals(inOrder - onDebate.key, lostBy(samples.evaluation.copy(rubricId = "r9")))
        assertEquals(emptyList(), lostBy(moved.copy(id = "e9")), "not stored")

        val before = driver.rows("SELECT * FROM criterion_grade")
        val lost = inOrder.map { it.components }
        takeOver(listOf(moved))
        val kept = before.filterNot { listOf(it["evaluation_id"], it["student_id"], it["criterion_id"]) in lost }
        assertEquals(before.size - 4, kept.size)
        assertEquals(kept, driver.rows("SELECT * FROM criterion_grade"))
    }

    @Test
    fun a_rubric_changes_between_its_own_levels_and_those_of_a_deleted_scale() = syncTest {
        val levels = persistentListOf(CustomLevel("g1b", "2", 0.4), CustomLevel("g1a", "1+", 0.0))
        val copied = SyncItem.Rubric(samples.rubric2.copy(deletedScaleLevels = levels), sortKey = 1)
        val empty = SyncItem.Rubric(
            Rubric(
                id = "r2",
                name = "Draft",
                gradeScaleId = "",
                levelMode = LevelMode.Custom(persistentListOf()),
                criteria = persistentListOf(),
                isDraft = true,
            ),
            sortKey = 1,
        )
        takeOver()
        listOf(copied, empty, SyncItem.Rubric(samples.rubric2, sortKey = 1)).forEach {
            takeOver(listOf(it))
            assertStored(listOf(it))
        }
    }

    @Test
    fun a_damaged_rubric_is_repaired() = syncTest {
        takeOver()
        driver.sql("UPDATE criterion SET weight = 0.9 WHERE rubric_id = 'r1'")
        assertEquals(LocalRow.Damaged, inStore { localRows.read(samples.rubric.key) })

        takeOver(listOf(samples.rubric))
        assertStored(samples.all)
    }

    @Test
    fun a_grade_without_its_target_is_not_written() = syncTest {
        takeOver()
        inStore { rowWriter.delete(samples.leaversRow.key) }
        val before = driver.dump()
        val grade = samples.criterionGrade
        listOf(
            grade.copy(criterionId = "gone"),
            grade.copy(criterionId = "c1"),
            grade.copy(criterionId = "d1"),
            grade.copy(evaluationId = "gone"),
            grade.copy(evaluationId = "e3", studentId = "ben"),
        ).forEach { assertFalse(inStore { rowWriter.write(it) }, "$it") }
        assertEquals(before, driver.dump())
        assertTrue(inStore { rowWriter.write(grade.copy(criterionId = "c1b")) }, "another leaf of the same rubric")
    }

    /** The DAOs add students to rosters and new rows at the end of the lists; the server has rows of its own for that. */
    @Test
    fun a_member_from_the_server_changes_no_roster() = syncTest {
        takeOver()
        val rosters = entityRows().getValue("evaluation_student")
        takeOver(listOf(SyncItem.ClassMember("k2", "ben", position = 1)))
        assertEquals(rosters, entityRows().getValue("evaluation_student"))
    }

    @Test
    fun every_written_table_is_reported_to_the_screens() = changes.forEach { change ->
        syncTest {
            takeOver()
            val before = entityRows()
            val reported = reportedTables { takeOver(listOf(change.after)) }
            val after = entityRows()
            val written = SyncedTable.entries.map { it.table }.filter { before.getValue(it) != after.getValue(it) }.toSet()
            assertNotEquals(emptySet(), written)
            assertEquals(emptySet(), written - reported, "${change.after.key}")
        }
    }

    @Test
    fun a_row_that_was_taken_over_can_be_edited_through_the_daos() = syncTest {
        takeOver()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", ADA, "c1a", "l2", 0.2)).assertWritten()
        assertEquals(listOf(samples.criterionGrade.key), inStore { changes.pending() })
    }

    private companion object {
        /** c1b is gone, c2 is no leaf any more, c1a is a main criterion now. */
        val changedRubric = Rubric(
            id = "r1",
            name = "Essay B",
            subject = "Latin",
            gradeScaleId = "g0",
            levelMode = LevelMode.OnePerGrade,
            criteria = persistentListOf(
                Criterion("c2", "Style B", 0.7, persistentListOf(Criterion("c2a", "Words", 0.2), Criterion("c2b", "Tone", 0.8))),
                Criterion("c1a", "Facts B", 0.3),
            ),
            descriptors = persistentListOf(Descriptor("r1", "c1a", "g0a", "Some facts"), Descriptor("r1", "c2a", "g0a", "Many")),
            isDraft = true,
        )
    }
}
