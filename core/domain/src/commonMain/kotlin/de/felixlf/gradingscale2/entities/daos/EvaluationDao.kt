package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

interface EvaluationDao {
    fun getAllEvaluations(): Flow<ImmutableList<Evaluation>>

    fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>>

    fun getEvaluationById(id: String): Flow<Evaluation?>

    suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit>

    suspend fun deleteEvaluation(evaluationId: String): Option<Unit>
}
