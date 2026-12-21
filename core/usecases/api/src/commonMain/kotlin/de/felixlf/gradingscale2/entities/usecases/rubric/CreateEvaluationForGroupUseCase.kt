package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option

/**
 * Transitional until #22 replaces Create(name, groupName) with Create(name, classId): reuses the active class whose
 * name SchoolClassNames.matches(groupName), else creates one (blank group → new blank class, like the migration).
 * Some(evaluationId), or None when the rubric is missing or a write fails.
 */
fun interface CreateEvaluationForGroupUseCase {
    suspend operator fun invoke(rubricId: String, name: String, groupName: String): Option<String>
}
