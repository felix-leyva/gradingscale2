package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent

/**
 * The five steps of StudentDao.restoreStudent. Callers run them inside one transaction; false means "roll back" (the id
 * exists again). Parts whose class, evaluation or criterion is gone are skipped, so restore never fails on them.
 */
internal class StudentRestoreSql(
    private val classesQueries: ClassesQueries,
    private val rubricQueries: RubricQueries,
    private val referenceValidator: RubricSqlReferenceValidator,
    private val rosterSync: RosterSyncSql,
) {
    suspend fun restore(deleted: DeletedStudent): Boolean {
        val student = deleted.student
        if (classesQueries.selectStudentById(student.id).awaitAsOneOrNull() != null) return false
        classesQueries.insertStudent(id = student.id, name = student.name)
        restoreRosterRows(deleted)
        restoreMemberships(deleted)
        restoreGrades(deleted.grades)
        classesQueries.deleteUngradedLeftRowsForStudent(studentId = student.id)
        return true
    }

    /** Before the memberships, so the roster add-sync finds these rows and keeps them (and their leftClass flag). */
    private suspend fun restoreRosterRows(deleted: DeletedStudent) {
        deleted.rosterEntries.forEach { entry ->
            classesQueries.appendRosterRow(
                studentId = deleted.student.id,
                leftClass = if (entry.leftClass) 1L else 0L,
                evaluationId = entry.evaluationId,
            )
        }
    }

    /** An evaluation created since the delete gets a "Not started" row through the regular add-sync. */
    private suspend fun restoreMemberships(deleted: DeletedStudent) {
        val studentId = deleted.student.id
        deleted.classIds
            .filter { classId -> classesQueries.selectClassById(classId).awaitAsOneOrNull() != null }
            .forEach { classId ->
                classesQueries.appendClassStudent(classId = classId, studentId = studentId)
                rosterSync.addToClassEvaluations(classId, listOf(studentId))
            }
    }

    /** INSERT OR REPLACE is safe here: criterion_grade is a leaf table, nothing cascades from it. */
    private suspend fun restoreGrades(grades: List<CriterionGrade>) {
        grades
            .filter { grade -> referenceValidator.isValidGradeTarget(grade) }
            .forEach { grade ->
                rubricQueries.upsertCriterionGrade(
                    evaluation_id = grade.evaluationId,
                    student_id = grade.studentId,
                    criterion_id = grade.criterionId,
                    level_key = grade.levelKey,
                    exact_percent = grade.exactPercent,
                )
            }
    }
}
