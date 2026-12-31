package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.ben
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
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The steps of a combination written to real tables, triggers and foreign keys, and what the server has afterwards. */
class CombineSqlTest {
    /** Stored, but no rubric can be built from it: its level mode is unknown. */
    private suspend fun SyncWorld.storeDamagedRubric(scaleId: String) {
        driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('bad', 'Half', '$scaleId', 'NO_SUCH_MODE')")
        driver.sql("INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('bad-c', 'bad', 'Only', 1.0, 0)")
    }

    private suspend fun SyncWorld.storeShipped() = scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED).assertWritten()

    /** With one level per grade, and a pupil who got the lowest. */
    private suspend fun SyncWorld.storeRubricOnShippedScale() {
        val criteria = persistentListOf(Criterion("t1", "Voice", 1.0))
        daos.rubricDao.upsertRubric(Rubric("talk", "Talk", gradeScaleId = "builtin-1", criteria = criteria)).assertWritten()
        daos.seedClass("k1", "9b", ben).assertWritten()
        daos.evaluationDao.upsertEvaluation(Evaluation("e1", "talk", "Oral", classId = "k1")).assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "t1", "builtin-1-3")).assertWritten()
    }

    private suspend fun SyncWorld.scaleOfTalk(): String =
        driver.rows("SELECT grade_scale_id FROM rubric WHERE name = 'Talk'").single().getValue("grade_scale_id")!!

    private suspend fun SyncWorld.gradesOf(scaleId: String): List<String?> =
        driver.rows("SELECT named_grade FROM grade WHERE scale_id = '$scaleId' ORDER BY named_grade").map { it["named_grade"] }

    private fun SetupDevice.serverRows(): Map<String, JsonObject> = serverData().jsonObject.mapValues { it.value.jsonObject }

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
        laptop.daos.deleteRubricWithEvaluations("r1").assertWritten()
        laptop.catchUp()
        world.storeTeacherData()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("r1"), names("rubric", "id"))
        assertEquals(listOf("e1"), names("evaluation", "id"))
        assertInSync("uid-1")
    }

    /**
     * The tablet has the evaluation still, with a rename it has not sent. Under the old id on the rubric's copy, the rename
     * would put the evaluation back on the old rubric and take the grade of this device along (gradingscale2#427).
     */
    @Test
    fun a_deleted_evaluation_whose_rubric_is_copied_keeps_its_grade_beside_an_unsent_rename_elsewhere() = setupTest {
        val laptop = fill()
        val tablet = otherDevice(name = "tablet")
        tablet.catchUp()
        tablet.daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "Renamed on the tablet", classId = "k1")).assertWritten()
        laptop.daos.evaluationDao.deleteEvaluation("e1").assertWritten()
        laptop.catchUp()
        world.storeTeacherData()
        world.daos.rubricDao.upsertRubric(rubric1.copy(name = "Essay of the phone")).assertWritten()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()
        tablet.catchUp()
        laptop.catchUp()
        pass(20.minutes)

        val graded = "SELECT rubric.name AS rubric, exact_percent FROM criterion_grade " +
            "JOIN evaluation ON evaluation.id = evaluation_id JOIN rubric ON rubric.id = rubric_id"
        listOf(world, tablet, laptop).forEach { device ->
            assertEquals(
                listOf(mapOf("rubric" to "Essay of the phone", "exact_percent" to "0.81")),
                device.driver.rows(graded),
                device.deviceId,
            )
        }
        assertTrue("e1" !in names("evaluation", "id"))
        assertInSync("uid-1")
    }

    /** R1: stale grades, only from where an earlier version of sync gave an evaluation another rubric. They must not stop anything. */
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
    fun a_scale_of_a_damaged_rubric_is_copied_and_the_account_keeps_its_version() = scaleOfADamagedRubric(isNewerHeader = false)

    /** The same if the account's scale was written by a newer app: what this app reads of it is stored, and nothing is sent. */
    @Test
    fun a_scale_of_a_damaged_rubric_is_copied_beside_one_of_a_newer_app() = scaleOfADamagedRubric(isNewerHeader = true)

    private fun scaleOfADamagedRubric(isNewerHeader: Boolean) = setupTest {
        fill("uid-1") {
            storeTeacherData()
            scaleDao.upsertGradeScale(scaleA.copy(gradeScaleName = "Laptop")).assertWritten()
        }
        if (isNewerHeader) world.server.write("users/uid-1/rows/gradeScales~scale-a/s", JsonPrimitive(2))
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
        assertEquals("Laptop", world.driver.rows("SELECT * FROM grade_scale WHERE id = 'scale-a'").single()["grade_scale_name"])
        val used = "SELECT grade_scale_name AS n FROM rubric JOIN grade_scale ON grade_scale.id = grade_scale_id WHERE rubric.id <> 'bad'"
        assertTrue("Phone" in world.driver.rows(used).map { it["n"] }, "the rubric here moves with its scale")
    }

    /** Rule 1: a rubric here grades with the shipped scale, so the account's version, with one grade less, must not replace it. */
    @Test
    fun a_shipped_scale_that_is_used_here_is_copied_if_the_account_has_changed_it() = setupTest {
        val laptop = fill("uid-1") {
            storeShipped()
            driver.sql("DELETE FROM grade WHERE uuid = 'builtin-1-3'")
        }
        world.storeShipped()
        world.storeRubricOnShippedScale()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("1", "2"), world.gradesOf("builtin-1"))
        val used = world.scaleOfTalk()
        assertNotEquals("builtin-1", used)
        assertEquals(listOf("1", "2", "6"), world.gradesOf(used))
        val level = "SELECT named_grade AS n FROM criterion_grade JOIN grade ON uuid = level_key AND scale_id = '$used'"
        assertEquals(listOf("6"), world.driver.rows(level).map { it["n"] })
        assertInSync("uid-1")
        laptop.catchUp()
        assertEquals(listOf("1", "2"), laptop.gradesOf("builtin-1"))
        assertEquals(listOf("1", "2", "6"), laptop.gradesOf(laptop.scaleOfTalk()))
    }

    /** Rule 5 must not run: a grade removed here would be deleted under a rubric of the account. */
    @Test
    fun a_shipped_scale_that_the_account_uses_keeps_the_grade_that_was_removed_here() = setupTest {
        val laptop = fill("uid-1") {
            storeShipped()
            storeRubricOnShippedScale()
        }
        world.storeShipped()
        world.driver.sql("DELETE FROM grade WHERE uuid = 'builtin-1-3'")
        val before = world.server.read("users/uid-1/rows/grades~builtin-1-3")
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(before, world.server.read("users/uid-1/rows/grades~builtin-1-3"))
        assertEquals("builtin-1", world.scaleOfTalk())
        assertEquals(listOf("1", "2", "6"), world.gradesOf("builtin-1"))
        assertEquals(listOf("1", "1", "1", "2", "2", "2", "6", "6"), names("grade", "named_grade"), "the copy has two grades")
        assertInSync("uid-1")
        laptop.catchUp()
        assertEquals(listOf("1", "2", "6"), laptop.gradesOf("builtin-1"))
    }

    /** The teacher added a grade there which nobody can read here, so what looks untouched is not: rule 5 must not run. */
    @Test
    fun a_shipped_scale_with_a_malformed_extra_grade_on_the_account_is_not_written_over() = setupTest {
        val laptop = fill("uid-1") { storeShipped() }
        world.server.write("users/uid-1/rows/grades~builtin-1-extra", malformedGrade(serverRows().getValue("grades~builtin-1-1")))
        world.storeShipped()
        world.driver.sql("DELETE FROM grade WHERE uuid = 'builtin-1-3'")
        world.driver.sql("UPDATE grade SET percentage = 0.95 WHERE uuid = 'builtin-1-1'")
        val before = serverRows()
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(before, serverRows().filterKeys { it in before }, "no row of the account changed or got a tombstone")
        val copy = names("grade_scale", "id").single { it !in setOf("builtin-1", "builtin-2") }
        assertTrue("gradeScales~$copy" in serverRows())
        assertEquals(emptyList(), world.driver.rows("SELECT * FROM syncable"), "nothing waits to be sent")
        laptop.catchUp()
        listOf(world, laptop).forEach { device ->
            assertEquals(listOf("0.9", "0.5", "0.0"), device.percentagesOf("builtin-1"), device.deviceId)
            assertEquals(listOf("0.95", "0.5"), device.percentagesOf(copy), device.deviceId)
        }
    }

    private suspend fun SyncWorld.percentagesOf(scaleId: String): List<String?> =
        driver.rows("SELECT percentage FROM grade WHERE scale_id = '$scaleId' ORDER BY percentage DESC").map { it["percentage"] }

    /** A row as [sound], but its content cannot be decoded. */
    private fun malformedGrade(sound: JsonObject) = JsonObject(sound + ("v" to JsonPrimitive("damaged")))

    /** Only a rubric can be unreadable here. Every other row with impossible values is a row: read, compared and kept. */
    @Test
    fun a_damaged_scale_and_a_damaged_evaluation_are_neither_missing_nor_removed() = setupTest {
        fill()
        world.storeTeacherData()
        world.daos.rubricDao.upsertRubric(rubric2).assertWritten()
        world.daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c2", "l1")).assertWritten()
        world.driver.sql("INSERT INTO grade_scale (id, grade_scale_name, total_points) VALUES ('no-points', 'No points', 0.0)")
        world.driver.sql("INSERT INTO grade (uuid, named_grade, percentage, scale_id) VALUES ('np-1', 'Far', 9e999, 'no-points')")
        world.driver.sql("UPDATE grade SET percentage = 2.0 WHERE uuid = 'a1'")
        world.driver.sql("UPDATE criterion_grade SET exact_percent = 9e999 WHERE student_id = 'ben'")
        world.driver.sql("PRAGMA foreign_keys = OFF")
        world.driver.sql("INSERT INTO evaluation (id, rubric_id, name, class_id) VALUES ('lost', 'r2', 'Classless', 'gone')")
        world.driver.sql("PRAGMA foreign_keys = ON")
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        // The scale differs from the account's, so both stay
        assertEquals(listOf("No points", "Scale scale-a", "Scale scale-a"), names("grade_scale", "grade_scale_name"))
        assertEquals(listOf("Far"), world.gradesOf("no-points"))
        assertEquals(listOf("0.0", "0.0", "0.5", "0.5", "0.9", "2.0", "Inf"), names("grade", "percentage"))
        assertTrue("Classless" in names("evaluation"))
        assertEquals(1, world.driver.rows("SELECT * FROM criterion_grade WHERE student_id = 'ben' AND exact_percent > 1").size)
        assertTrue(serverRows().none { (_, row) -> "deletedAt" in row && row["deletedAt"] != JsonNull }, "nothing is deleted there")
    }

    /** The account's version repairs the damaged one, and its criteria are others: the grades here are listed, not lost. */
    @Test
    fun the_grades_of_a_damaged_rubric_are_set_aside_if_the_accounts_has_other_criteria() = setupTest {
        fill("uid-1") {
            storeTeacherData()
            val other = rubric1.copy(criteria = persistentListOf(Criterion("n1", "New", 1.0)), descriptors = persistentListOf())
            daos.rubricDao.upsertRubric(other).assertWritten()
        }
        world.storeTeacherData()
        world.driver.sql("UPDATE rubric SET level_mode_type = 'NO_SUCH_MODE' WHERE id = 'r1'")
        openApp()

        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
        settle()

        assertEquals(listOf("n1"), names("criterion", "id"))
        assertEquals(emptyList(), world.grade("c1a"))
        val aside = world.inStore { setAsideGrades.all() }.single()
        assertEquals(SyncItem.CriterionGrade("e1", "e1/s0", "c1a", "l1", 0.81), aside.grade)
        assertEquals("Ada", aside.studentName)
        assertEquals("r1", aside.rubricId)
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
