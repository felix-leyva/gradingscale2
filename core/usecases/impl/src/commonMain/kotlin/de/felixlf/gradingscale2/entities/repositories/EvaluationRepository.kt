package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

internal interface EvaluationRepository {
    fun getAllEvaluations(): Flow<ImmutableList<Evaluation>>

    fun getEvaluationsByRubricId(rubricId: String): Flow<ImmutableList<Evaluation>>

    fun getEvaluationById(id: String): Flow<Evaluation?>

    suspend fun upsertEvaluation(evaluation: Evaluation): Option<String>

    suspend fun deleteEvaluation(evaluationId: String): Option<Unit>

    /** Transitional until #22 (TransitionalEvaluationClassDao): remove a student from this evaluation and its class. */
    suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit>

    /** Transitional until #22: the old details dialog renames the evaluation and its class in one write. */
    suspend fun updateDetails(evaluationId: String, name: String, className: String): Option<Unit>

    /** Transitional until #22: interim create with a new class; Some(evaluation id) like [upsertEvaluation]. */
    suspend fun insertWithNewClass(evaluation: Evaluation, newClass: SchoolClass): Option<String>
}
