package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option

/**
 * The details dialog's only edit, since the class owns the roster and its own name (§5.5). Writes the trimmed name; a
 * blank name is allowed (§5.6) and an unchanged one writes nothing (Some). None = the evaluation is gone, its read did
 * not answer within [READ_TIMEOUT_MILLIS] or the write failed. Only the read is capped, so it cannot hold the caller's
 * lock forever, while a slow write that commits still reports Some.
 */
fun interface RenameEvaluationUseCase {
    companion object {
        const val READ_TIMEOUT_MILLIS: Long = 5_000L
    }

    suspend operator fun invoke(evaluationId: String, name: String): Option<Unit>
}
