package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.rubric1
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.rubric2
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scaleA
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scaleB
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The steps of a combination written to real tables, triggers and foreign keys, and what the server has afterwards. */
class CombineSqlTest {
    /** Stored, but no rubric can be built from it: its level mode is unknown. */
    private suspend fun SyncWorld.storeDamagedRubric(scaleId: String) {
        driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('bad', 'Half', '$scaleId', 'NO_SUCH_MODE')")
        driver.sql("INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('bad-c', 'bad', 'Only', 1.0, 0)")
    }

    /** The same name and grades under whatever ids. */
    private fun sameContent(id: String, gradeId: String) = GradeScale(
        id = id,
        gradeScaleName = "Mine",
        totalPoints = 10.0,
        grades = listOf("Good" to 0.8, "Bad" to 0.0)
            .mapIndexed { place, (name, percentage) -> Grade(name, percentage, id, "Mine", "$gradeId$place") }
            .toPersistentList(),
    )

    private suspend fun SyncWorld.gradeOfOtherRubric(evaluationId: String) = driver.sql(
        "INSERT INTO criterion_grade (evaluation_id, student_id, criterion_id, level_key) VALUES ('$evaluationId', 'ben', 'd1a', 'm1')",
    )

    private suspend fun SyncWorld.grade(cell: String) =
        driver.rows("SELECT * FROM criterion_grade WHERE criterion_id = '$cell' ORDER BY exact_percent").map { it["exact_percent"] }

    /** Scale, rubric and evaluation differ under the same ids: the account keeps the ids, the device's live on beside them. */
    @Test
    fun what_differs_is_kept_twice_with_everything_that_points_at_it() = setupTest {
        val laptop = fill("uid-1") {
            storeTeacherData()
            scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "Laptop")).assertWritten()
            daos.rubricDao.upsertRubric(rubric1.copy(name = "Essay of the laptop")).assertWritten()
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "e1/s0", "c1a", "l1", 0.2)).assertWritten()
        }
        world.storeTeacherData()
        world.scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "Phone")).assertWritten()
        world.daos.rubricDao.upsertRubric(rubric1.copy(name = "Essay of the phone")).assertWritten()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("Laptop", "Phone"), names("grade_scale", "grade_scale_name"))
        assertEquals(listOf("Essay of the laptop", "Essay of the phone"), names("rubric"))
        assertEquals(2, names("evaluation", "id").size)
        assertEquals(
            listOf("0.2", "0.81"),
            world.driver.rows("SELECT exact_percent FROM criterion_grade ORDER BY 1").map { it["exact_percent"] },
        )
        assertInSync("uid-1")
        laptop.catchUp()
        assertEquals(2, laptop.driver.rows("SELECT * FROM evaluation").size)
        assertInSync("uid-1")
    }

    /** Rule 5: the grade which was removed here is known as alive, is not stored, and so the repair deletes it for all. */
    @Test
    fun a_grade_removed_from_a_shipped_scale_is_removed_on_the_server_too() = setupTest {
        val laptop = fill("uid-1") { scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED.toImmutableList()).assertWritten() }
        world.scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED.toImmutableList()).assertWritten()
        world.driver.sql("DELETE FROM grade WHERE uuid = 'builtin-1-3'")

        openApp()
        settle()

        assertTrue("deletedAt" in world.serverRow("grades~builtin-1-3"))
        assertEquals(listOf("builtin-1-1", "builtin-1-2", "builtin-2-1", "builtin-2-2", "builtin-2-3"), names("grade", "uuid"))
        assertInSync("uid-1")
        laptop.catchUp()
        assertEquals(5, laptop.driver.rows("SELECT * FROM grade").size)
    }

    /** M1: two devices keep the same ids after an account was deleted with "keep", and both can join a new one. */
    @Test
    fun what_the_account_has_deleted_and_the_device_still_has_stays_and_comes_back() = setupTest {
        val laptop = fill("uid-1") {
            storeTeacherData()
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c2", "l1")).assertWritten()
        }
        laptop.daos.gradeDao.deleteCriterionGrade("e1", "e1/s0", "c1a").assertWritten()
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.daos.classDao.removeMembers("k1", listOf("e1/s0")).assertWritten()
        laptop.catchUp()
        world.storeTeacherData()
        world.daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c2", "l1")).assertWritten()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("Ada", "Ben"), names("student"))
        assertEquals(2, names("class_student", "student_id").size)
        assertEquals(2, names("criterion_grade", "student_id").size)
        assertInSync("uid-1")
    }

    @Test
    fun a_rubric_which_the_account_has_deleted_is_revived_with_its_evaluations() = setupTest {
        val laptop = fill()
        laptop.daos.rubricDao.deleteRubric("r1").assertWritten()
        laptop.catchUp()
        world.storeTeacherData()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("r1"), names("rubric", "id"))
        assertEquals(listOf("e1"), names("evaluation", "id"))
        assertInSync("uid-1")
    }

    /** R1: an evaluation that got another rubric keeps its old grades, which no save takes. They must not stop anything. */
    @Test
    fun stale_grades_are_dropped_and_the_take_over_completes_in_one_run() = setupTest {
        fill("uid-1") {
            storeTeacherData()
            daos.rubricDao.upsertRubric(rubric1.copy(name = "Changed")).assertWritten()
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "e1/s0", "c1a", "l1", 0.2)).assertWritten()
        }
        world.storeTeacherData()
        world.scaleDao.upsertGradeScale(scaleB).assertWritten()
        world.daos.rubricDao.upsertRubric(rubric2).assertWritten()
        world.daos.evaluationDao.upsertEvaluation(Evaluation("e4", "r1", "Second", classId = "k1")).assertWritten()
        world.gradeOfOtherRubric("e1")
        world.gradeOfOtherRubric("e4")
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(emptyList(), world.grade("d1a"))
        assertEquals(listOf("Changed", "Essay", "Talk"), names("rubric"))
        assertEquals(3, names("evaluation", "id").size)
        assertInSync("uid-1")
    }

    @Test
    fun stale_grades_are_dropped_in_an_upload_to_a_new_account_too() = setupTest {
        world.storeTeacherData()
        world.scaleDao.upsertGradeScale(scaleB).assertWritten()
        world.daos.rubricDao.upsertRubric(rubric2).assertWritten()
        world.gradeOfOtherRubric("e1")

        openApp()
        settle()

        assertEquals(emptyList(), world.grade("d1a"))
        assertInSync("uid-1")
    }

    /** R2: the damaged rubric keeps its scale under the old id, which is then the account's, and a copy holds this one. */
    @Test
    fun a_scale_of_a_damaged_rubric_is_copied_and_the_account_keeps_its_version() = setupTest {
        fill("uid-1") {
            storeTeacherData()
            scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "Laptop")).assertWritten()
        }
        world.storeTeacherData()
        world.scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "Phone")).assertWritten()
        world.storeDamagedRubric("scale-a")
        val before = world.server.read("users/uid-1/rows/gradeScales~scale-a")
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(before, world.server.read("users/uid-1/rows/gradeScales~scale-a"))
        assertEquals(listOf("Laptop", "Phone"), names("grade_scale", "grade_scale_name"))
        assertEquals(
            listOf("scale-a"),
            world.driver.rows("SELECT grade_scale_id FROM rubric WHERE id = 'bad'").map { it["grade_scale_id"] },
        )
    }

    /** Rules 10 and 11: the same content under other ids becomes one, the account's, and the references follow. */
    @Test
    fun equal_scales_under_other_ids_become_one() = setupTest {
        fill("uid-1") {
            storeTeacherData()
            scaleDao.upsertGradeScale(sameContent("twin", "x")).assertWritten()
        }
        world.scaleDao.upsertGradeScale(sameContent("own", "y")).assertWritten()
        world.daos.rubricDao.upsertRubric(rubric2.copy(gradeScaleId = "own")).assertWritten()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("scale-a", "twin"), names("grade_scale", "id"))
        assertEquals(listOf("twin"), world.driver.rows("SELECT grade_scale_id FROM rubric WHERE id = 'r2'").map { it["grade_scale_id"] })
        assertInSync("uid-1")
    }
}
