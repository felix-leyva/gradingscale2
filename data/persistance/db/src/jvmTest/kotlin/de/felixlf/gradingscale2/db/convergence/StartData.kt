package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.CaptureWorld
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student

/** The data of [CaptureWorld], stored like the teacher's own work, so that the first round has to send it and the ledger knows it. */
internal object StartData {
    suspend fun store(teacher: TeacherAtDevice) = with(teacher) {
        listOf(CaptureWorld.scaleA, CaptureWorld.scaleB).forEach { save { scaleDao.upsertGradeScale(it) } }
        listOf(CaptureWorld.rubric1, CaptureWorld.rubric2).forEach { save { daos.rubricDao.upsertRubric(it) } }
        save { daos.studentDao.upsertStudents(listOf(Student("eve", "Eve"))) }
        save { daos.seedClass("k0", "Club", CaptureWorld.cem, CaptureWorld.dana) }
        save { daos.seedClass("k1", "9b", CaptureWorld.ana, CaptureWorld.ben, CaptureWorld.cem, CaptureWorld.fred) }
        save { daos.seedClass("k2", "9c", CaptureWorld.ben, CaptureWorld.dana) }
        listOf(
            CaptureWorld.evaluation1,
            Evaluation("e2", "r1", "Term 1", classId = "k2"),
            Evaluation("e3", "r2", "Talk", classId = "k1"),
        ).forEach { save { daos.evaluationDao.upsertEvaluation(it) } }
        listOf(
            CriterionGrade("e1", "ana", "c1a", "l1"),
            CriterionGrade("e1", "ana", "c2", "l1", choices.newPercent()),
            CriterionGrade("e1", "ben", "c1b", "l2"),
            CriterionGrade("e1", "fred", "c2", "l2"),
            CriterionGrade("e2", "ben", "c2", "l1"),
            CriterionGrade("e3", "ana", "d1a", "m1"),
        ).forEach { save { daos.gradeDao.upsertCriterionGrade(it) } }
        // Fred leaves and keeps his grade.
        save(LossReason.PUPIL_TAKEN_OUT) { daos.classDao.removeMembers("k1", listOf("fred")) }
    }
}
