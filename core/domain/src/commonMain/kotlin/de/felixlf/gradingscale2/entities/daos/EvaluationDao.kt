package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/**
 * Evaluations with their roster and class name joined in. The roster is derived from the class membership
 * (SchoolClassDao), so writes here never change it.
 */
interface EvaluationDao {
    fun getAllEvaluations(): Flow<ImmutableList<Evaluation>>

    fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>>

    fun getEvaluationById(id: String): Flow<Evaluation?>

    /**
     * Insert: needs an existing rubric and class, and materializes the roster from the class's current members.
     * Update: writes name and rubric only (a rubric switch clears the grades, which reference the old criteria); a
     * changed classId is refused with None, because moving an evaluation to another class is not offered (§10.2).
     * Evaluation.students and className are ignored on write.
     */
    suspend fun upsertEvaluation(evaluation: Evaluation): Option<Unit>

    /** Update only: None when the evaluation is gone, so a rename racing a delete never creates it again. */
    suspend fun renameEvaluation(evaluationId: String, name: String): Option<Unit>

    suspend fun deleteEvaluation(evaluationId: String): Option<Unit>
}
