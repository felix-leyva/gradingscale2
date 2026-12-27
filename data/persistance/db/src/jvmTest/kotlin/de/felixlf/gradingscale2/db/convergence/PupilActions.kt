package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

internal object PupilActions {
    val all = listOf(
        TeacherAction("rename a pupil", weight = 3) { rename() },
        TeacherAction("delete a pupil", weight = 3) { delete() },
        TeacherAction("delete and restore a pupil", weight = 4) { deleteAndRestore() },
    )

    private suspend fun TeacherAtDevice.rename(): String? {
        val pupil = pick("student") ?: return null
        save { daos.studentDao.upsertStudents(listOf(Student(pupil, choices.newId("Renamed")))) }
        return pupil
    }

    private suspend fun TeacherAtDevice.delete(): String? {
        val pupil = pick("student") ?: return null
        save { daos.studentDao.deleteStudent(pupil) }
        return pupil
    }

    /** "Undo", with whatever the device does before the teacher presses it. */
    private suspend fun TeacherAtDevice.deleteAndRestore(): String? {
        val pupil = pick("student") ?: return null
        var snapshot: DeletedStudent? = null
        save { daos.studentDao.deleteStudent(pupil).onSome { snapshot = it } }
        val deleted = snapshot ?: return pupil
        val meanwhile = interlude()
        ledger.restored += deleted.grades.map {
            SyncRowSamples.key(SyncCollectionType.CriterionGrades, it.evaluationId, it.studentId, it.criterionId)
        }
        save { daos.studentDao.restoreStudent(deleted) }
        return "$pupil, between: $meanwhile"
    }
}
