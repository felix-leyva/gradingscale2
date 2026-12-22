package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItems
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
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

    /** Counted over the listed students, so a results flow that lags behind a removal never shows "3 of 2". */
    private fun itemOf(evaluation: Evaluation, results: EvaluationResults?): EvaluationListItem {
        val students = StudentStatusItems.of(evaluation, results)
        return EvaluationListItem(
            id = evaluation.id,
            name = evaluation.name,
            className = evaluation.className,
            studentCount = students.size,
            doneCount = if (results == null) null else students.count { it.isDone },
            firstStudentId = students.firstOrNull()?.studentId,
        )
    }
}
