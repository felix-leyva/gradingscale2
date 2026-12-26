package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList

/**
 * Saves the editor's working copy without undoing what was stored by others while the editor was open, and reports the
 * criterion grades this save deleted.
 *
 * [base] is the rubric as the editor last had it in agreement with storage: as opened, then its own copy of the last
 * successful save. What [rubric] leaves as in [base] is taken from storage (RubricThreeWayMerge); what the editor changed
 * wins. [base] must never be the merged result: the working copy does not contain the other change, so the next save
 * would look like the teacher had undone it.
 *
 * Persistence deletes the grades of criteria that were removed or stopped being leaves, so without this report the
 * editor's Undo could bring a deleted criterion back but not its grades (#20).
 *
 * [restoreGrades] are re-inserted after the write, each on its own, and only for criteria that are leaves of the written
 * rubric again. Re-inserting is idempotent (insert or replace), so a retried save is safe.
 * None ONLY when the rubric itself was not written: then nothing was deleted either (one transaction). Once the rubric
 * is written the result is always Some, so deleted grades are never lost to a failed restore and a grade that cannot be
 * restored never makes later saves fail.
 */
fun interface SaveEditedRubricUseCase {
    suspend operator fun invoke(
        base: Rubric,
        rubric: Rubric,
        restoreGrades: ImmutableList<CriterionGrade>,
    ): Option<EditedRubricSave>
}
