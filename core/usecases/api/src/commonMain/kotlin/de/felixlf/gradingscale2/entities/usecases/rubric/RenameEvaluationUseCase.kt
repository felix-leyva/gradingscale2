package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option

/**
 * The details dialog's only edit, since the class owns the roster and its own name (§5.5). Writes the trimmed name; a
 * blank name is allowed (§5.6). None = the evaluation is gone (it is never created again) or the write failed.
 */
fun interface RenameEvaluationUseCase {
    suspend operator fun invoke(evaluationId: String, name: String): Option<Unit>
}
