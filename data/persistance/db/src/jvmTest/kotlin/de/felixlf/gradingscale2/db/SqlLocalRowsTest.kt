package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.EncodeProblem
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** In every table a row that shares part of the key is stored before the one that is read. */
class SqlLocalRowsTest {

    private fun key(collection: SyncCollectionType, vararg ids: String) = RowKey(collection, ids.toList().toImmutableList())

    private suspend fun SyncWorld.read(key: RowKey): LocalRow = inStore { localRows.read(key) }

    private suspend fun SyncWorld.assertStored(expected: SyncItem) =
        assertEquals(expected, assertIs<LocalRow.Present>(read(expected.key), "${expected.key}").item)

    private suspend fun SyncWorld.storeRows() = listOf(
        "INSERT INTO grade_scale VALUES ('other', 'Other', 15.0, 1, NULL), ('g/s~1', 'Scale', 12.5, 7, 'share-1')",
        "INSERT INTO grade VALUES ('g1', '1', 0.9, 'other', 1), ('g/2~', '2+', 0.8099999999999999, 'g/s~1', 8)",
        "INSERT INTO rubric VALUES ('r0', 'Other', NULL, 'other', 'ONE_PER_GRADE', 0, 1, NULL)",
        "INSERT INTO school_class VALUES ('k0', '9a', 0, 1), ('k/1', '9b', 1, 9)",
        "INSERT INTO student VALUES ('s0', 'Ada', 1), ('e1/s0', 'Zoë', 10)",
        "INSERT INTO class_student VALUES ('k0', 'e1/s0', 1), ('k/1', 's0', 2), ('k/1', 'e1/s0', 3)",
        "INSERT INTO criterion VALUES ('c0', 'r0', NULL, 'A', 0.5, 0), ('c1', 'r0', NULL, 'B', 0.5, 1)",
        "INSERT INTO evaluation VALUES ('e0', 'r0', 'Test', 'k0', 1), ('e1', 'r0', 'Exam', 'k/1', 11)",
        "INSERT INTO evaluation_student VALUES ('e0', 'e1/s0', 1, 0), ('e1', 's0', 2, 0), ('e1', 'e1/s0', 4, 1)",
        "INSERT INTO criterion_grade VALUES ('e0', 'e1/s0', 'c1', 'l0', 0.1), ('e1', 's0', 'c1', 'l1', 0.2), " +
            "('e1', 'e1/s0', 'c0', 'l2', 0.3), ('e1', 'e1/s0', 'c1', 'l3', NULL)",
    ).forEach { driver.sql(it) }

    @Test
    fun reads_every_column_of_the_row_with_the_key() = syncTest {
        storeRows()

        assertStored(SyncItem.GradeScale("g/s~1", "Scale", 12.5, sortKey = 7, sourceShareId = "share-1"))
        assertStored(SyncItem.GradeScale("other", "Other", 15.0, sortKey = 1, sourceShareId = null))
        assertStored(SyncItem.Grade("g/2~", "2+", 0.8099999999999999, scaleId = "g/s~1", sortKey = 8))
        assertStored(SyncItem.SchoolClass("k/1", "9b", archived = true, sortKey = 9))
        assertStored(SyncItem.SchoolClass("k0", "9a", archived = false, sortKey = 1))
        assertStored(SyncItem.Student("e1/s0", "Zoë", sortKey = 10))
        assertStored(SyncItem.ClassMember("k/1", "e1/s0", position = 3))
        assertStored(SyncItem.Evaluation("e1", "r0", "Exam", "k/1", sortKey = 11))
        assertStored(SyncItem.RosterRow("e1", "e1/s0", position = 4, leftClass = true))
        assertStored(SyncItem.RosterRow("e1", "s0", position = 2, leftClass = false))
        assertStored(SyncItem.CriterionGrade("e1", "e1/s0", "c1", "l3", exactPercent = null))
        assertStored(SyncItem.CriterionGrade("e1", "e1/s0", "c0", "l2", exactPercent = 0.3))
    }

    @Test
    fun a_rubric_is_read_with_its_parts_and_the_columns_no_model_has() = syncTest {
        listOf(CaptureWorld.rubric2, CaptureWorld.rubric1).forEach { daos.rubricDao.upsertRubric(it).assertWritten() }
        driver.sql("UPDATE rubric SET sort_key = 5, source_share_id = 'share-2' WHERE id = 'r1'")

        assertStored(SyncItem.Rubric(CaptureWorld.rubric1, sortKey = 5, sourceShareId = "share-2"))
    }

    @Test
    fun a_row_that_is_not_stored_is_gone() = syncTest {
        storeRows()

        listOf(
            key(SyncCollectionType.GradeScales, "g1"),
            key(SyncCollectionType.Grades, "other"),
            key(SyncCollectionType.Rubrics, "r1"),
            key(SyncCollectionType.Classes, "s0"),
            key(SyncCollectionType.Students, "k0"),
            key(SyncCollectionType.ClassMembers, "k0", "s0"),
            key(SyncCollectionType.Evaluations, "r0"),
            key(SyncCollectionType.RosterRows, "e0", "s0"),
            key(SyncCollectionType.CriterionGrades, "e0", "e1/s0", "c0"),
        ).also { assertEquals(SyncCollectionType.entries.toList(), it.map(RowKey::collection)) }
            .forEach { assertEquals(LocalRow.Gone, read(it), "$it") }
    }

    @Test
    fun a_scale_is_read_with_its_grades() = syncTest {
        storeRows()
        driver.sql("INSERT INTO grade VALUES ('g/1~', '1-', 0.9, 'g/s~1', 7)")
        driver.sql("INSERT INTO grade_scale VALUES ('empty', 'Empty', 10.0, 2, NULL), ('damaged', 'Damaged', 0.0, 3, NULL)")
        suspend fun scale(id: String) = inStore { localRows.gradeScale(id) }.getOrNull()

        val grades = persistentListOf(
            Grade("1-", 0.9, idOfGradeScale = "g/s~1", nameOfScale = "Scale", uuid = "g/1~"),
            Grade("2+", 0.8099999999999999, idOfGradeScale = "g/s~1", nameOfScale = "Scale", uuid = "g/2~"),
        )
        assertEquals(GradeScale("g/s~1", "Scale", 12.5, grades), scale("g/s~1"))
        assertEquals(GradeScale("empty", "Empty", 10.0, persistentListOf()), scale("empty"))
        assertNull(scale("g1"), "the id of a grade")
        assertNull(scale("damaged"))
    }

    /** As gone they would be deleted on the server. */
    @Test
    fun a_damaged_rubric_is_not_gone() = syncTest {
        driver.sql("INSERT INTO rubric VALUES ('half', 'Half', NULL, 'gs', 'ONE_PER_GRADE', 0, 1, NULL)")
        driver.sql("INSERT INTO criterion VALUES ('c', 'half', NULL, 'C', 0.5, 0)")
        driver.sql("INSERT INTO rubric VALUES ('mode', 'Mode', NULL, 'gs', 'FUTURE', 0, 1, NULL)")

        listOf("half", "mode").forEach { assertEquals(LocalRow.Damaged, read(key(SyncCollectionType.Rubrics, it)), it) }
    }

    @Test
    fun a_value_the_server_must_not_get_is_present_and_refused_by_the_encoder() = syncTest {
        storeRows()
        driver.sql("UPDATE criterion_grade SET exact_percent = -0.1 WHERE criterion_id = 'c1'")
        driver.sql("UPDATE grade_scale SET total_points = 0.0")
        driver.sql("UPDATE grade SET percentage = 1.5")

        listOf(
            key(SyncCollectionType.CriterionGrades, "e1", "e1/s0", "c1"),
            key(SyncCollectionType.GradeScales, "other"),
            key(SyncCollectionType.Grades, "g1"),
        ).forEach {
            val item = assertIs<LocalRow.Present>(read(it), "$it").item
            assertEquals(EncodeProblem.INVALID_VALUE, SyncRowEncoder.encode(item).leftOrNull(), "$it")
        }
    }
}
