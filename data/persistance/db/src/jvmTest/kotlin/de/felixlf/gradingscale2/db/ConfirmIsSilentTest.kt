package de.felixlf.gradingscale2.db

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.testIn
import app.cash.turbine.turbineScope
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.sync.PushResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlin.test.Test
import kotlin.test.assertEquals

/** The screens observe these flows: an emission without a change would make them flicker. */
class ConfirmIsSilentTest {

    private fun SyncWorld.screenFlows(): List<Flow<Any?>> = listOf(
        scaleDao.getGradeScales(),
        gradesDao.getAllGradesFromGradeScale("scale-a"),
        daos.rubricDao.getRubrics(),
        daos.rubricDao.getDescriptorsForRubric("r1"),
        daos.classDao.getAllClasses(),
        daos.studentDao.getAllStudents(),
        daos.evaluationDao.getAllEvaluations(),
        daos.gradeDao.getGradesForEvaluation("e1"),
    )

    /** The control: each of the flows would have shown it. */
    private suspend fun SyncWorld.changeEverything() {
        scaleDao.upsertGradeScale(CaptureWorld.scaleA.copy(totalPoints = 20.0)).assertWritten()
        val grade = CaptureWorld.scaleA.grades.first().copy(namedGrade = "New")
        gradesDao.upsertGrade(grade).assertWritten()
        val rubric = CaptureWorld.rubric1
        val descriptors = rubric.descriptors.map { it.copy(text = "New") }
        daos.rubricDao.upsertRubric(rubric.copy(name = "New")).assertWritten()
        daos.rubricDao.upsertDescriptors(descriptors).assertWritten()
        daos.classDao.renameClass("k1", "New").assertWritten()
        saveStudent("ben", "New")
        daos.evaluationDao.renameEvaluation("e1", "New").assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "e1/s0", "c1a", "l2")).assertWritten()
    }

    /** A write also wakes flows of rows it leaves alone, so the first emission need not be the change. */
    private suspend fun ReceiveTurbine<Any?>.awaitOtherThan(before: Any?) {
        do {
            val item = awaitItem()
        } while (item == before)
    }

    @Test
    fun sending_and_confirming_every_kind_of_row_emits_nothing() = syncTest {
        storeTeacherData()
        turbineScope {
            val screens = screenFlows().map { it.testIn(this) }
            val shown = screens.map { it.awaitItem() }

            assertEquals(PushResult.Done, worker().push())
            assertInSync()
            delay(200)

            screens.forEach { it.expectNoEvents() }
            changeEverything()
            screens.zip(shown).forEach { (screen, before) -> screen.awaitOtherThan(before) }
            screens.forEach { it.cancelAndIgnoreRemainingEvents() }
        }
    }
}
