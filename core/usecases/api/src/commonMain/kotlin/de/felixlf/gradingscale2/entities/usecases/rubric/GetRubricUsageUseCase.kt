package de.felixlf.gradingscale2.entities.usecases.rubric

import kotlinx.coroutines.flow.Flow

/**
 * Observes whether a rubric is actively in use across evaluations and graded students to drive
 * scale-locking and recalculation warnings.
 */
fun interface GetRubricUsageUseCase {
    operator fun invoke(rubricId: String): Flow<RubricUsage>
}
