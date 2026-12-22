package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal interface EvaluationRepository {
    fun getAllEvaluations(): Flow<ImmutableList<Evaluation>>

    fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>>

    fun getEvaluationById(id: String): Flow<Evaluation?>

    suspend fun upsertEvaluation(evaluation: Evaluation): Option<String>

    /** None when the evaluation is gone; never creates it (EvaluationDao). */
    suspend fun renameEvaluation(evaluationId: String, name: String): Option<Unit>

    suspend fun deleteEvaluation(evaluationId: String): Option<Unit>
}
