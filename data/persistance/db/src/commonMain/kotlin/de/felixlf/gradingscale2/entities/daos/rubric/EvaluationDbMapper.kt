package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** Folds the evaluation ⟕ roster join rows into Evaluation values, in the order of the rows. */
internal class EvaluationDbMapper {
    fun fromEvaluationRows(rows: List<EvaluationJoinRow>): ImmutableList<Evaluation> =
        rows
            .groupBy { it.evaluationId }
            .values
            .map(::evaluationOf)
            .toImmutableList()

    fun fromEvaluationByIdRows(rows: List<EvaluationJoinRow>): Evaluation? = fromEvaluationRows(rows).firstOrNull()

    private fun evaluationOf(rows: List<EvaluationJoinRow>): Evaluation {
        val first = rows.first()
        return Evaluation(
            id = first.evaluationId,
            rubricId = first.rubricId,
            name = first.evaluationName,
            classId = first.classId,
            className = first.className,
            students = rows.mapNotNull(::rosterStudentOf).toPersistentList(),
        )
    }

    private fun rosterStudentOf(row: EvaluationJoinRow): RosterStudent? {
        val studentId = row.studentId ?: return null
        val studentName = row.studentName ?: return null
        return RosterStudent(student = Student(id = studentId, name = studentName), leftClass = row.leftClass == LEFT_CLASS)
    }

    private companion object {
        const val LEFT_CLASS = 1L
    }
}
