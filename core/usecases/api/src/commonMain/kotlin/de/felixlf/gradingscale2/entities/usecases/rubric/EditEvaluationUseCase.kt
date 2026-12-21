package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit

/**
 * Read-modify-write of one evaluation (details or students). Lives in the use-case layer so student ids come from
 * RubricIdGenerator and the edit is applied to the stored evaluation, not to a possibly stale UI copy.
 * None = the evaluation no longer exists or the write failed. An edit that changes nothing writes nothing (Some).
 * Not atomic across calls: the one caller (EvaluationUIModelImpl) serialises its edits.
 * Until #22 removes these edits, Rename and RemoveStudent act on the shared class: a rename renames the class for all
 * its evaluations, and a removed member also leaves the sibling evaluations (graded rows there stay as leavers).
 * The read of the stored evaluation is capped at [READ_TIMEOUT_MILLIS] (None when it never answers); the write is not
 * capped, so a slow write that commits still reports Some.
 */
fun interface EditEvaluationUseCase {
    companion object {
        const val READ_TIMEOUT_MILLIS: Long = 5_000L
    }

    suspend operator fun invoke(evaluationId: String, edit: EvaluationEdit): Option<Unit>
}
