package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toImmutableList

/** Reads what deleteStudent is about to remove. Callers run it inside the delete transaction, so nothing can slip in. */
internal class StudentSnapshotSql(
    private val classesQueries: ClassesQueries,
) {
    suspend fun read(student: Student): DeletedStudent =
        DeletedStudent(
            student = student,
            classIds = classesQueries.selectClassIdsForStudent(student.id).awaitAsList().toImmutableList(),
            rosterEntries = classesQueries.selectRosterRowsForStudent(student.id) { evaluationId, leftClass ->
                DeletedRosterEntry(evaluationId = evaluationId, leftClass = leftClass != 0L)
            }.awaitAsList().toImmutableList(),
            grades = classesQueries.selectGradesForStudentEverywhere(
                student.id,
            ) { evaluationId, studentId, criterionId, levelKey, exactPercent ->
                CriterionGrade(evaluationId, studentId, criterionId, levelKey, exactPercent)
            }.awaitAsList().toImmutableList(),
        )
}
