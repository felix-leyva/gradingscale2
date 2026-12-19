package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList

/**
 * Result of flushing pending field edits when the user taps Apply.
 */
internal sealed interface WeightsEditorApplyResult {
    /** All pending edits were valid and applied onto [updatedCriteria]. */
    data class Applied(
        val updatedDraft: WeightsEditorDraftState,
        val updatedCriteria: PersistentList<Criterion>,
    ) : WeightsEditorApplyResult

    /** One or more pending edits were invalid, reverted to previous valid values, and modal remains open. */
    data class RevertedInvalid(
        val updatedDraft: WeightsEditorDraftState,
    ) : WeightsEditorApplyResult
}
