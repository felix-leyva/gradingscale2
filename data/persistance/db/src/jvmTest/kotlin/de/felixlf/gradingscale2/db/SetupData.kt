package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.scale
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.puller
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonElement
import kotlin.test.assertEquals

/** The two sets of a teacher's data for the tests of the first sign-in, and what the server holds. */
internal object SetupData {
    /** What [storeTeacherData] stores: a scale of the teacher's, a rubric, a class with two pupils, an evaluation with a grade. */
    val TEACHER_DATA = DataCounts(rubrics = 1, classes = 1, students = 2, evaluations = 1, ownScales = 1)

    /** What [storeOtherData] stores. */
    val OTHER_DATA = DataCounts(rubrics = 1, classes = 1, students = 1, evaluations = 1, ownScales = 1)

    /** Data which shares no id with that of [storeTeacherData]. */
    suspend fun SyncWorld.storeOtherData() {
        scaleDao.upsertGradeScale(scale("scale-p", "p1" to 0.8, "p2" to 0.0)).assertWritten()
        daos.rubricDao.upsertRubric(
            Rubric(
                id = "rp",
                name = "Talk",
                gradeScaleId = "scale-p",
                levelMode = LevelMode.Custom(persistentListOf(CustomLevel("lp1", "Good", 0.5), CustomLevel("lp2", "Basic", 0.0))),
                criteria = persistentListOf(Criterion("p-c1", "Voice", 1.0)),
            ),
        ).assertWritten()
        daos.seedClass("kp", "8a", Student("pia", "Pia")).assertWritten()
        daos.evaluationDao.upsertEvaluation(Evaluation("ep", "rp", "Oral", classId = "kp")).assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("ep", "pia", "p-c1", "lp1")).assertWritten()
    }

    /** Another device of the teacher with the data of [storeTeacherData] in the account. */
    suspend fun SetupDevice.fill(): SyncWorld = fill("uid-1") { storeTeacherData() }

    /** Another device of [uid] with [data] in the account. */
    suspend fun SetupDevice.fill(uid: String = "uid-1", data: suspend SyncWorld.() -> Unit): SyncWorld {
        val laptop = otherDevice(uid)
        laptop.data()
        assertEquals(PushResult.Done, laptop.worker().push())
        return laptop
    }

    /** The other device takes over what is new and sends what it has to say about it. */
    suspend fun SyncWorld.catchUp() {
        puller()().fold(ifLeft = { error("The pull failed: $it") }, ifRight = {})
        assertEquals(PushResult.Done, worker().push())
    }

    fun SetupDevice.serverData(uid: String = "uid-1"): JsonElement = world.server.read("users/$uid/rows")

    suspend fun SetupDevice.names(table: String, column: String = "name"): List<String> =
        world.driver.rows("SELECT $column AS n FROM $table ORDER BY $column").map { it.getValue("n")!! }

    suspend fun SyncWorld.saveCalculator() = driver.sql("INSERT INTO weighted_grade VALUES ('w1', 0.5, 1.0)")
}
