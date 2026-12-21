package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Per evaluation one GetEvaluationResultsUseCase flow, combined. An empty list maps to an empty list, because combine
 * of no flows never emits (DeleteImpactsSource lesson).
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object EvaluationProgressSource {
    fun observe(
        evaluations: Flow<ImmutableList<Evaluation>>,
        getEvaluationResults: GetEvaluationResultsUseCase,
    ): Flow<ImmutableList<EvaluationListItem>> = evaluations.flatMapLatest { list ->
        if (list.isEmpty()) {
            flowOf(persistentListOf())
        } else {
            combine(list.map { evaluation -> getEvaluationResults(evaluation.id).map { itemOf(evaluation, it) } }) { items ->
                items.toImmutableList()
            }
        }
    }

    private fun itemOf(evaluation: Evaluation, results: EvaluationResults?) = EvaluationListItem(
        id = evaluation.id,
        name = evaluation.name,
        groupName = evaluation.className,
        studentCount = evaluation.students.size,
        doneCount = results?.let { doneCountOf(evaluation, it) },
        firstStudentId = evaluation.students.firstOrNull()?.student?.id,
    )

    /** Counted over the listed students, so a results flow that lags behind a removal never shows "3 of 2". */
    private fun doneCountOf(evaluation: Evaluation, results: EvaluationResults): Int = evaluation.students.count { student ->
        results.resultForStudent(student.student.id)?.let { StudentGradingStatus.of(it.result) } is StudentGradingStatus.Complete
    }
}
