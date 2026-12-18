package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeEvaluationDao(
    private val state: FakeRubricStateHolder,
) : EvaluationDao {
    override fun getAllEvaluations(): Flow<ImmutableList<Evaluation>> =
        state.snapshot.map { it.evaluations }.distinctUntilChanged()

    override fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>> =
        state.snapshot
            .map { snap -> snap.evaluations.filter { it.rubricId == rubricId }.toImmutableList() }
            .distinctUntilChanged()

    override fun getEvaluationById(id: String): Flow<Evaluation?> =
        state.snapshot
            .map { snap -> snap.evaluations.firstOrNull { it.id == id } }
            .distinctUntilChanged()

    override suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit> = option {
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.rubrics.any { it.id == evaluation.rubricId })
        state.snapshot.update { current ->
            val previous = current.evaluations.firstOrNull { it.id == evaluation.id }
            val updatedEvaluations = if (previous != null) {
                current.evaluations.map { if (it.id == evaluation.id) evaluation else it }.toImmutableList()
            } else {
                (current.evaluations + evaluation).toImmutableList()
            }
            val updatedGrades = when {
                previous == null -> current.grades
                previous.rubricId != evaluation.rubricId ->
                    current.grades.filterNot { it.evaluationId == evaluation.id }.toImmutableList()
                else -> {
                    val keptStudents = evaluation.students.map { it.id }.toSet()
                    val removedStudents = previous.students.map { it.id }.toSet() - keptStudents
                    if (removedStudents.isEmpty()) {
                        current.grades
                    } else {
                        current.grades
                            .filterNot { it.evaluationId == evaluation.id && it.studentId in removedStudents }
                            .toImmutableList()
                    }
                }
            }
            current.copy(evaluations = updatedEvaluations, grades = updatedGrades)
        }
    }

    override suspend fun deleteEvaluation(evaluationId: String): Option<Unit> = option {
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.evaluations.any { it.id == evaluationId })
        state.snapshot.update { current ->
            current.copy(
                evaluations = current.evaluations.filterNot { it.id == evaluationId }.toImmutableList(),
                grades = current.grades.filterNot { it.evaluationId == evaluationId }.toImmutableList(),
            )
        }
    }
}
