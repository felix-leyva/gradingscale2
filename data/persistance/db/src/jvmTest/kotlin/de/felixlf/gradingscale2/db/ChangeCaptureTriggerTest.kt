package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.captureTest
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.rubric1
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The capture triggers (#107) below the DAOs: cascades, columns, coalescing and the switch. */
internal class ChangeCaptureTriggerTest {

    private val grade = CriterionGrade("e1", "ana", "c2", "l1", 0.7)
    private val gradeMark = "criterionGrades~e1~ana~c2"

    /** SQLite platforms differ in recursive_triggers, which decides whether REPLACE fires delete triggers. */
    private fun withAndWithoutRecursiveTriggers(block: suspend CaptureWorld.() -> Unit) = listOf("OFF", "ON").forEach { setting ->
        captureTest {
            driver.sql("PRAGMA recursive_triggers = $setting")
            block()
        }
    }

    @Test
    fun a_cascade_marks_every_descendant() = mapOf(
        "grade_scale WHERE id = 'scale-a'" to listOf("gradeScales~scale-a", "grades~a1", "grades~a2", "grades~a3"),
        "rubric WHERE id = 'r1'" to listOf(
            "rubrics~r1", "evaluations~e1", "evaluations~e2",
            "rosterRows~e1~ana", "rosterRows~e1~ben", "rosterRows~e1~cem", "rosterRows~e1~fred", "rosterRows~e2~ben", "rosterRows~e2~dana",
            "criterionGrades~e1~ana~c1a", gradeMark, "criterionGrades~e1~ben~c1b",
            "criterionGrades~e1~fred~c2", "criterionGrades~e2~ben~c2",
        ),
        "criterion WHERE id = 'c1'" to listOf("rubrics~r1", "criterionGrades~e1~ana~c1a", "criterionGrades~e1~ben~c1b"),
        "school_class WHERE id = 'k0'" to listOf("classes~k0", "classMembers~k0~cem", "classMembers~k0~dana"),
        "student WHERE id = 'ben'" to listOf(
            "students~ben", "classMembers~k1~ben", "classMembers~k2~ben", "rosterRows~e1~ben", "rosterRows~e2~ben", "rosterRows~e3~ben",
            "criterionGrades~e1~ben~c1b", "criterionGrades~e2~ben~c2",
        ),
        "evaluation WHERE id = 'e2'" to listOf(
            "evaluations~e2", "rosterRows~e2~ben", "rosterRows~e2~dana", "criterionGrades~e2~ben~c2",
        ),
    ).forEach { (row, expected) ->
        withAndWithoutRecursiveTriggers { assertMarks(*expected.toTypedArray()) { driver.sql("DELETE FROM $row") } }
    }

    @Test
    fun insert_or_replace_marks_once() = withAndWithoutRecursiveTriggers {
        assertMarks(gradeMark, "rubrics~r1") {
            repeat(2) {
                daos.gradeDao.upsertCriterionGrade(grade.copy(exactPercent = 0.1 * it)).assertWritten()
                daos.rubricDao.upsertDescriptor(rubric1.descriptors.first().copy(text = "Text $it")).assertWritten()
            }
        }
    }

    /**
     * Foreign keys are off, so that every column can get any value. A key column must mark both keys: the server knows the
     * row under the old one. The second row of a table is changed, so that a trigger which marks the first one fails.
     */
    @Test
    fun every_column_of_every_synced_table_counts() = captureTest(foreignKeys = false) {
        SyncedTable.entries.forEach { synced ->
            val rowid = driver.value("SELECT rowid FROM ${synced.table} ORDER BY rowid LIMIT 1 OFFSET 1")!!
            val columns = driver.rows("PRAGMA table_info(${synced.table})")
            assertTrue(columns.size > 1, synced.table)
            columns.forEach { column ->
                val name = column.getValue("name")!!
                val changed = if (column["type"] == "TEXT") "changed" else "0.375"
                val values = if (column["notnull"] == "1") listOf(changed) else listOf(changed, null, changed)
                values.forEach { value -> assertChangeMarksBothKeys(synced, rowid, name, value) }
                assertMarks { driver.sql("UPDATE ${synced.table} SET $name = $name WHERE rowid = $rowid") }
            }
        }
    }

    /** A DAO writes the parts of a rubric together, so only this shows that each part marks it by itself. */
    @Test
    fun a_deleted_or_inserted_row_of_every_synced_table_marks_its_key() = captureTest(foreignKeys = false) {
        SyncedTable.entries.forEach { synced ->
            val secondRow = "rowid = (SELECT rowid FROM ${synced.table} ORDER BY rowid LIMIT 1 OFFSET 1)"
            val mark = synced.markOf(driver.rows("SELECT * FROM ${synced.table} WHERE $secondRow").single())
            driver.sql("CREATE TEMP TABLE kept AS SELECT * FROM ${synced.table} WHERE $secondRow")

            assertMarks(mark) { driver.sql("DELETE FROM ${synced.table} WHERE $secondRow") }
            assertMarks(mark) { driver.sql("INSERT INTO ${synced.table} SELECT * FROM kept") }

            driver.sql("DROP TABLE kept")
        }
    }

    private suspend fun CaptureWorld.assertChangeMarksBothKeys(synced: SyncedTable, rowid: String, column: String, value: String?) {
        suspend fun row() = driver.rows("SELECT * FROM ${synced.table} WHERE rowid = $rowid").single()
        val before = row()
        val after = before + (column to value)
        assertNotEquals(before, after, "${synced.table}.$column")

        assertMarks(*setOf(synced.markOf(before), synced.markOf(after)).toTypedArray()) {
            driver.sql("UPDATE ${synced.table} SET $column = ${value?.let { "'$it'" } ?: "NULL"} WHERE rowid = $rowid")
        }
        assertEquals(after, row())
    }

    /** A new table must be decided on: synced with its three triggers, or named here as only for this device. */
    @Test
    fun every_table_is_captured_or_known_as_local() = captureTest {
        val localTables = setOf(
            "weighted_grade",
            "built_in_scales_created",
            "share_origin",
            "hidden_share",
            "blocked_sharer",
            "syncable",
            "sync_batch",
            "sync_row",
            "sync_parked",
            "sync_notice",
            "sync_device",
            "sync_state",
        )
        val tables = driver.rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")
            .map { it.getValue("name")!! }.toSet()
        val triggers = driver.rows("SELECT name, tbl_name FROM sqlite_master WHERE type = 'trigger'")
            .map { it.getValue("name") to it.getValue("tbl_name") }.toSet()

        assertEquals(SyncedTable.entries.map { it.table }.toSet() + localTables, tables)
        val expected = SyncedTable.entries.flatMap { synced ->
            listOf("insert", "update", "delete").map { "sync_${synced.table}_$it" to synced.table }
        }
        assertEquals(expected.toSet() + ("sync_mark_insert" to "sync_mark"), triggers)
    }

    @Test
    fun marks_have_the_names_and_key_sizes_of_the_wire_format() = captureTest {
        val started = System.currentTimeMillis()
        setCapture(true)
        SyncedTable.entries.forEach { driver.sql("DELETE FROM ${it.table}") }
        val finished = System.currentTimeMillis()

        val marks = driver.rows("SELECT * FROM syncable")
        assertEquals(SyncCollectionType.entries.map { it.wireName }.toSet(), marks.map { it["collection"] }.toSet())
        marks.forEach { mark ->
            val keySize = SyncCollectionType.entries.single { it.wireName == mark["collection"] }.keySize
            assertEquals(List(3) { it < keySize }, listOf("k1", "k2", "k3").map { mark.getValue(it)!!.isNotEmpty() }, "$mark")
            assertEquals(SyncableStatus.PENDING.name, mark["status"])
            // SQLite may round the clock to the millisecond before
            assertTrue(mark.getValue("created_at")!!.toLong() in started - 1..finished + 1, "$mark between $started and $finished")
        }
    }

    /** #116 marks what was stored before the first sign-in like this. */
    @Test
    fun all_stored_rows_can_be_marked_through_the_view() = captureTest {
        assertMarks("classMembers~k0~cem", "classMembers~k0~dana") {
            repeat(2) {
                driver.sql(
                    "INSERT INTO sync_mark (collection, k1, k2, k3) " +
                        "SELECT 'classMembers', class_id, student_id, '' FROM class_student WHERE class_id = 'k0'",
                )
            }
        }
    }

    /** Every entry with its id, in the order of the ids, and its status. */
    private suspend fun CaptureWorld.entries(): List<String> =
        driver.rows("SELECT id, collection, k1, k2, k3, status FROM syncable ORDER BY id").map { it.values.joinToString("~") }

    private suspend fun CaptureWorld.changeGrade(percent: Double) =
        daos.gradeDao.upsertCriterionGrade(grade.copy(exactPercent = percent)).assertWritten()

    /** Each of the other entries shares all but one id with the grade that changes. */
    private suspend fun CaptureWorld.markNeighbours(status: SyncableStatus): List<String> {
        listOf("'e2', 'ana', 'c2'", "'e1', 'ben', 'c2'", "'e1', 'ana', 'c1a'").forEach { key ->
            driver.sql(
                "INSERT INTO syncable (collection, k1, k2, k3, status, created_at) VALUES ('criterionGrades', $key, '${status.name}', 0)",
            )
        }
        return entries()
    }

    @Test
    fun ten_quick_changes_leave_one_entry() = captureTest {
        setCapture(true)
        val neighbours = markNeighbours(SyncableStatus.PENDING)

        repeat(5) { changeGrade(0.1 * it) }
        repeat(5) { driver.sql("UPDATE criterion_grade SET exact_percent = 0.01 * $it WHERE student_id = 'ana' AND criterion_id = 'c2'") }

        assertEquals(neighbours + "4~criterionGrades~e1~ana~c2~PENDING", entries())
    }

    @Test
    fun a_row_that_comes_and_goes_has_one_entry() = captureTest {
        assertMarks("criterionGrades~e1~cem~c2", gradeMark) {
            daos.gradeDao.upsertCriterionGrade(grade.copy(studentId = "cem")).assertWritten()
            daos.gradeDao.deleteCriterionGrade("e1", "cem", "c2").assertWritten()
            daos.gradeDao.deleteCriterionGrade("e1", "ana", "c2").assertWritten()
            changeGrade(0.7)
        }
    }

    /** What was sent stays as it is, and the edit made meanwhile gets its own entry (architecture §4.1). */
    @Test
    fun an_entry_that_was_sent_stays_beside_the_new_one() {
        val sent = SyncableStatus.entries - SyncableStatus.PENDING - SyncableStatus.FAILED
        sent.forEach { status ->
            captureTest {
                setCapture(true)
                changeGrade(0.1)
                driver.sql("UPDATE syncable SET status = '${status.name}', batch_id = 'b1', sent_rev = 7, sent_hash = 'h'")
                val sentEntry = driver.rows("SELECT * FROM syncable")

                repeat(2) { changeGrade(0.2 + it * 0.1) }

                assertEquals(listOf("1~$gradeMark~${status.name}", "2~$gradeMark~PENDING"), entries())
                assertEquals(sentEntry, driver.rows("SELECT * FROM syncable WHERE id = 1"))
            }
        }
    }

    @Test
    fun an_edit_replaces_a_failed_entry() = captureTest {
        setCapture(true)
        val neighbours = markNeighbours(SyncableStatus.FAILED)
        changeGrade(0.1)
        driver.sql("UPDATE syncable SET status = 'FAILED', batch_id = 'b1', last_error = 'refused'")

        changeGrade(0.2)

        assertEquals(neighbours + "5~$gradeMark~PENDING", entries())
        assertEquals(
            listOf(mapOf("batch_id" to null, "last_error" to null)),
            driver.rows("SELECT batch_id, last_error FROM syncable WHERE id = 5"),
        )
    }

    /** Edited while it was being sent, then refused: setting the entry back to PENDING would make a second one. */
    @Test
    fun an_edit_drops_a_failed_entry_beside_a_pending_one() = captureTest {
        setCapture(true)
        changeGrade(0.1)
        driver.sql("UPDATE syncable SET status = 'SENDING'")
        changeGrade(0.2)
        driver.sql("UPDATE syncable SET status = 'FAILED' WHERE status = 'SENDING'")

        changeGrade(0.3)

        assertEquals(listOf("2~$gradeMark~PENDING"), entries())
    }

    @Test
    fun saving_a_refused_row_unchanged_does_not_retry_it() = captureTest {
        setCapture(true)
        daos.classDao.renameClass("k1", "10b").assertWritten()
        driver.sql("UPDATE syncable SET status = 'FAILED'")

        daos.classDao.renameClass("k1", "10b").assertWritten()
        driver.sql("UPDATE school_class SET name = name")

        assertEquals(listOf("classes~k1 FAILED"), marks())
    }

    @Test
    fun without_an_account_nothing_is_recorded() = captureTest {
        assertEquals("0", driver.value("SELECT capture FROM sync_state"))

        changeGrade(0.1)
        daos.studentDao.deleteStudent("ana").assertWritten()
        SyncedTable.entries.forEach { driver.sql("DELETE FROM ${it.table}") }

        assertEquals("0", driver.value("SELECT COUNT(*) FROM syncable"))
    }

    /** As the engine applies server rows (#111). */
    @Test
    fun capture_can_be_off_for_a_part_of_a_transaction() = captureTest {
        setCapture(true)

        syncQueries.transaction {
            driver.sql("UPDATE school_class SET name = 'before' WHERE id = 'k1'")
            setCapture(false)
            driver.sql("UPDATE school_class SET name = 'from the server' WHERE id = 'k0'")
            setCapture(true)
            driver.sql("UPDATE school_class SET name = 'after' WHERE id = 'k2'")
        }

        assertEquals(listOf("classes~k1", "classes~k2"), marks())
    }

    @Test
    fun a_rollback_restores_the_switch() = captureTest {
        listOf(true, false).forEach { isOn ->
            setCapture(isOn)
            syncQueries.transaction {
                setCapture(!isOn)
                rollback()
            }
            assertEquals(if (isOn) "1" else "0", driver.value("SELECT capture FROM sync_state"))
        }
    }

    /** Nothing may delete that row, but if it is gone, the teacher can still save. */
    @Test
    fun without_the_state_row_a_write_still_succeeds() = captureTest {
        driver.sql("DELETE FROM sync_state")

        changeGrade(0.1)

        assertEquals(0L, syncQueries.setCapture(1L), "the caller sees that capture is not on")
        assertEquals(emptyList(), marks())
    }
}
