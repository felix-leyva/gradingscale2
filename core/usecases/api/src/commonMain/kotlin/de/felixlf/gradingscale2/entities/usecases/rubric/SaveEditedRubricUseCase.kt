package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList

/**
 * Saves the editor's working copy and reports the criterion grades this save deleted. Persistence deletes the grades
 * of criteria that were removed or stopped being leaves, so without this the editor's Undo could bring a deleted
 * criterion back but not its grades (#20).
 *
 * [restoreGrades] are re-inserted after the write, each on its own, and only for criteria that are leaves of [rubric]
 * again. Re-inserting is idempotent (insert or replace), so a retried save is safe.
 * None ONLY when the rubric itself was not written: then nothing was deleted either (one transaction). Once the rubric
 * is written the result is always Some, so deleted grades are never lost to a failed restore and a grade that cannot be
 * restored never makes later saves fail.
 */
fun interface SaveEditedRubricUseCase {
    suspend operator fun invoke(
        rubric: Rubric,
        restoreGrades: ImmutableList<CriterionGrade>,
    ): Option<EditedRubricSave>
}
