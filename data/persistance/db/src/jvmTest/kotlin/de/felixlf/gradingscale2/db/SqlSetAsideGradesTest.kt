package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGradeBody
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SqlSetAsideGradesTest {
    private fun setAside(
        evaluationId: String = "e1",
        studentId: String = SyncRowSamples.ADA,
        criterionId: String = "c2",
        percent: Double? = 0.75,
    ) = SetAsideGrade(
        grade = SyncItem.CriterionGrade(evaluationId, studentId, criterionId, "l1", percent),
        rubricId = "r1",
        rubricName = "Essay",
        evaluationName = "Exam \"1\"",
        studentName = "Zoë 'O'",
        criterionName = "Style",
        levelName = "Good",
        percent = percent,
        levelText = "Clear, \"small\" slips",
    )

    private fun fields(grade: SetAsideGrade) = with(grade) {
        listOf(this.grade, rubricId, rubricName, evaluationName, studentName, criterionName, levelName, percent, levelText)
    }

    private suspend fun SyncWorld.put(vararg grades: SetAsideGrade) = inStore { grades.forEach { setAsideGrades.put(it) } }

    private suspend fun SyncWorld.assertStored(vararg expected: SetAsideGrade) =
        assertEquals(expected.map(::fields), inStore { setAsideGrades.all() }.map(::fields))

    @Test
    fun all_fields_come_back_also_without_names_and_with_any_id() = syncTest {
        val grade = SyncItem.CriterionGrade("e/1", "a~b:c", "c 2", "l:1")
        val unnamed = SetAsideGrade(grade, "r1", null, "", "", null, null, null, null)
        put(setAside(), unnamed)
        assertStored(unnamed, setAside())
    }

    /** NaN is not equal to itself, so its text is compared. */
    @Test
    fun a_damaged_percentage_comes_back() = syncTest {
        listOf(Double.NaN, Double.NEGATIVE_INFINITY).forEach { percent ->
            put(setAside(percent = percent))
            assertEquals("$percent", "${inStore { setAsideGrades.all() }.single().grade.exactPercent}")
        }
    }

    @Test
    fun one_per_cell_the_newer_one() = syncTest {
        put(setAside(criterionId = "c1"), setAside(), setAside(percent = null))
        assertStored(setAside(criterionId = "c1"), setAside(percent = null))
    }

    @Test
    fun the_engine_does_not_take_it_for_a_row_of_the_server() = syncTest {
        val rowKey = ServerAccount.encoded(setAside().grade.key)
        put(setAside())
        inStore {
            assertEquals(emptyList(), parkedRows.all())
            assertEquals(emptySet(), parkedRows.heldKeys())
            assertEquals(emptySet(), parkedRows.heldTombstoneKeys())
            parkedRows.park(ParkedRow(rowKey, 4, "{}", ParkReason.MISSING_PARENT, "7"))
        }
        assertStored(setAside())
        inStore { parkedRows.remove(rowKey) }
        assertStored(setAside())
    }

    @Test
    fun a_damaged_text_is_left_out() = syncTest {
        put(setAside(criterionId = "c1"), setAside(criterionId = "c1b"), setAside())
        val damaged = ServerAccount.encoded(setAside(criterionId = "c1").grade.key)
        driver.sql("UPDATE sync_parked SET body = '{' WHERE row_key = 'lost:$damaged'")
        assertStored(setAside(criterionId = "c1b"), setAside())
    }

    @Test
    fun only_grades_without_pupil_or_evaluation_are_removed_a_damaged_one_too() = syncTest {
        takeOver()
        val ownerless = listOf(setAside(evaluationId = "e0"), setAside(studentId = "ann"), setAside(studentId = "zoe"))
        put(setAside(), setAside(studentId = "ben"), *ownerless.toTypedArray())
        val damaged = ServerAccount.encoded(ownerless.last().grade.key)
        driver.sql("UPDATE sync_parked SET body = '{' WHERE row_key = 'lost:$damaged'")
        inStore { parkedRows.park(ParkedRow("students~gone", 4, "{}", ParkReason.REFUSED, "7")) }

        inStore { setAsideGrades.removeWithoutOwner() }
        assertStored(setAside(studentId = "ben"), setAside())
        assertEquals("3", driver.value("SELECT COUNT(*) FROM sync_parked"), "the row of the server stays")

        driver.writes.clear()
        inStore { setAsideGrades.removeWithoutOwner() }
        assertTrue(driver.writes.none { "sync_parked" in it })
    }

    /** Stored by a build without the field: unreadable, it would vanish from the list. */
    @Test
    fun a_body_stored_without_the_text_of_the_level_is_still_read() = syncTest {
        put(setAside())
        val body = """{"grade":{"evaluationId":"e1","studentId":"${SyncRowSamples.ADA}","criterionId":"c2",""" +
            """"levelKey":"l1","exactPercent":0.75},"rubricId":"r1","rubricName":"Essay","evaluationName":"Exam",""" +
            """"studentName":"Ada","criterionName":"Style","levelName":"Good","percent":0.75}"""
        driver.sql("UPDATE sync_parked SET body = '$body'")

        val read = inStore { setAsideGrades.all() }.single()

        assertEquals(listOf("Ada", "Style", "Good", null), listOf(read.studentName, read.criterionName, read.levelName, read.levelText))
    }

    /** No server ever had it, so it stays where it is: the caller's savepoint is undone. */
    @Test
    fun a_key_that_cannot_be_encoded_is_refused() = syncTest {
        val isWritten = inStore { savepoint { setAsideGrades.put(setAside(studentId = "x".repeat(700))) } }.isSome()
        assertFalse(isWritten)
        assertStored()
    }

    @Test
    fun no_name_is_printed() = listOf(setAside(), SetAsideGradeBody.of(setAside())).forEach { assertFalse("Zoë" in it.toString()) }
}
