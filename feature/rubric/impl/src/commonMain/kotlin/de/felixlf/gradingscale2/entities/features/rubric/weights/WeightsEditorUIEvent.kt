package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList

/**
 * Edge-triggered impulses emitted via a buffered channel to close the modal or commit changes.
 */
internal sealed interface WeightsEditorUIEvent {
    /** Emitted only on explicit Apply with all sibling weights quantized to sum to 100 %. */
    data class ApplyCriteria(
        val updatedCriteria: PersistentList<Criterion>,
    ) : WeightsEditorUIEvent

    /** Emitted on Cancel, scrim tap, or sheet swipe-dismiss without mutating caller state. */
    data object Dismiss : WeightsEditorUIEvent
}
