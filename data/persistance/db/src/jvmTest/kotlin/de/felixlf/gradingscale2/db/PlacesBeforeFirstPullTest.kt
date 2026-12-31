package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.BeforeFirstPull.combineWithoutPull
import de.felixlf.gradingscale2.db.BeforeFirstPull.startApp
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.ben
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scaleA
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * As [RubricBeforeFirstPullTest], for all other rows that both sides have and that only stand elsewhere in their list (#439).
 * The rubric stands in the same place on both sides, so that nothing here depends on it.
 */
class PlacesBeforeFirstPullTest {
    /** [place] says in SQL where a row stands. */
    private suspend fun SyncWorld.storeRowsAt(place: String) {
        storeTeacherData()
        PLACES.forEach { (table, column) -> driver.sql("UPDATE $table SET $column = $place") }
        driver.sql("UPDATE rubric SET sort_key = 1")
    }

    /** Another device has the data of this one in the account, each row but the rubric in another place. */
    private suspend fun SetupDevice.fillWithOtherPlaces(): SyncWorld {
        val laptop = fill { storeRowsAt("rowid") }
        world.storeRowsAt("100 - rowid")
        PLACES.keys.forEach { assertNotEquals(laptop.placesIn(it), world.placesIn(it), it) }
        return laptop
    }

    private suspend fun SyncWorld.placesIn(table: String): List<Map<String, String?>> = driver.rows("SELECT * FROM $table ORDER BY 1, 2")

    /** Nothing was sent since the account held [sent] at [revs], and both devices have what is there. */
    private suspend fun SetupDevice.assertNothingSentOver(laptop: SyncWorld, revs: Map<String, Long>, sent: Any) {
        assertEquals(revs, laptop.serverRevs(), "this device sent nothing over it")
        assertEquals(sent, serverData())
        assertInSync("uid-1")
        laptop.catchUp()
        laptop.assertInSync()
        assertEquals(revs, laptop.serverRevs())
        PLACES.keys.forEach { assertEquals(laptop.placesIn(it), world.placesIn(it), it) }
    }

    @Test
    fun an_edit_of_a_row_that_only_stands_elsewhere_survives() = setupTest {
        val laptop = fillWithOtherPlaces()
        combineWithoutPull()
        val sharper = scaleA.grades.map { if (it.uuid == "a2") it.copy(percentage = 0.55) else it }.toPersistentList()
        laptop.scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "Our scale", grades = sharper)).assertWritten()
        laptop.daos.classDao.renameClass("k1", "10b").assertWritten()
        laptop.daos.studentDao.upsertStudents(listOf(ben.copy(name = "Benjamin"))).assertWritten()
        laptop.daos.evaluationDao.renameEvaluation("e1", "Term 2").assertWritten()
        laptop.catchUp()
        val revs = laptop.serverRevs()
        val sent = serverData()

        startApp()

        val here = listOf(
            names("grade_scale", "grade_scale_name"),
            names("grade", "percentage"),
            names("school_class"),
            names("student"),
            names("evaluation"),
        )
        assertEquals(
            listOf(listOf("Our scale"), listOf("0.0", "0.55", "0.9"), listOf("10b"), listOf("Ada", "Benjamin"), listOf("Term 2")),
            here,
        )
        assertNothingSentOver(laptop, revs, sent)
    }

    @Test
    fun a_pupil_who_left_the_class_meanwhile_stays_marked() = setupTest {
        val laptop = fillWithOtherPlaces()
        combineWithoutPull()
        laptop.daos.classDao.removeMembers("k1", listOf("e1/s0")).assertWritten()
        laptop.catchUp()
        val revs = laptop.serverRevs()
        val sent = serverData()

        startApp()

        listOf(world, laptop).forEach {
            assertEquals("1", it.driver.value("SELECT left_class FROM evaluation_student WHERE student_id = 'e1/s0'"))
            assertEquals("0.81", it.driver.value("SELECT exact_percent FROM criterion_grade"))
        }
        assertNothingSentOver(laptop, revs, sent)
    }

    @Test
    fun a_row_deleted_meanwhile_goes_here_too() = setupTest {
        val laptop = fillWithOtherPlaces()
        combineWithoutPull()
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.catchUp()
        val revs = laptop.serverRevs()
        val sent = serverData()

        startApp()

        assertEquals(listOf("Ada"), names("student"))
        assertEquals(listOf("e1/s0"), names("evaluation_student", "student_id"))
        assertNothingSentOver(laptop, revs, sent)
    }

    @Test
    fun rows_that_only_stand_elsewhere_are_not_sent() = setupTest {
        val laptop = fillWithOtherPlaces()
        val revs = laptop.serverRevs()
        val sent = serverData()
        val counts = PLACES.keys.map { laptop.placesIn(it).size }
        combineWithoutPull()

        startApp()

        assertEquals(counts, PLACES.keys.map { world.placesIn(it).size }, "nothing is there twice")
        assertNothingSentOver(laptop, revs, sent)
    }

    private companion object {
        val PLACES = mapOf(
            "grade_scale" to "sort_key",
            "grade" to "sort_key",
            "school_class" to "sort_key",
            "student" to "sort_key",
            "evaluation" to "sort_key",
            "class_student" to "position",
            "evaluation_student" to "position",
        )
    }
}
