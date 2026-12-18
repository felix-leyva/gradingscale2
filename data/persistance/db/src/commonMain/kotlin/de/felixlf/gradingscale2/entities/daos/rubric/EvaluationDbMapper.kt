package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.SelectAllEvaluationsWithStudents
import de.felixlf.gradingscale2.SelectEvaluationByIdWithStudents
import de.felixlf.gradingscale2.SelectEvaluationsByRubricIdWithStudents
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

internal class EvaluationDbMapper {
    fun fromAllEvaluationRows(rows: List<SelectAllEvaluationsWithStudents>): ImmutableList<Evaluation> =
        mapEvaluationRows(rows) { row ->
            EvaluationJoinRow(
                evaluationId = row.evaluation_id,
                rubricId = row.rubric_id,
                evaluationName = row.evaluation_name,
                groupName = row.group_name,
                studentId = row.student_id,
                studentName = row.student_name,
                studentPosition = row.student_position,
            )
        }

    fun fromRubricEvaluationRows(rows: List<SelectEvaluationsByRubricIdWithStudents>): ImmutableList<Evaluation> =
        mapEvaluationRows(rows) { row ->
            EvaluationJoinRow(
                evaluationId = row.evaluation_id,
                rubricId = row.rubric_id,
                evaluationName = row.evaluation_name,
                groupName = row.group_name,
                studentId = row.student_id,
                studentName = row.student_name,
                studentPosition = row.student_position,
            )
        }

    fun fromEvaluationByIdRows(rows: List<SelectEvaluationByIdWithStudents>): Evaluation? =
        mapEvaluationRows(rows) { row ->
            EvaluationJoinRow(
                evaluationId = row.evaluation_id,
                rubricId = row.rubric_id,
                evaluationName = row.evaluation_name,
                groupName = row.group_name,
                studentId = row.student_id,
                studentName = row.student_name,
                studentPosition = row.student_position,
            )
        }.firstOrNull()

    private fun <T> mapEvaluationRows(
        rows: List<T>,
        transform: (T) -> EvaluationJoinRow,
    ): ImmutableList<Evaluation> {
        if (rows.isEmpty()) return persistentListOf()
        return rows
            .map(transform)
            .groupBy { it.evaluationId }
            .values
            .map { group ->
                val first = group.first()
                val students = group
                    .sortedBy { it.studentPosition ?: Long.MAX_VALUE }
                    .mapNotNull { row ->
                        val studentId = row.studentId
                        val studentName = row.studentName
                        if (studentId != null && studentName != null) {
                            Student(id = studentId, name = studentName)
                        } else {
                            null
                        }
                    }
                    .toPersistentList()
                Evaluation(
                    id = first.evaluationId,
                    rubricId = first.rubricId,
                    name = first.evaluationName,
                    groupName = first.groupName,
                    students = students,
                )
            }
            .toImmutableList()
    }
}
