package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.PersistentList

/**
 * User and lifecycle intents handled by [WeightsEditorUIModel].
 */
internal sealed interface WeightsEditorCommand {
    /**
     * Seeds an isolated editing session, cancelling any prior timers before rebuilding draft state. Sent again when the tree
     * changes under the open editor: then the weights set here stay if they still fit ([WeightsEditorReducer.moveTo]).
     */
    data class Open(
        val criteria: PersistentList<Criterion>,
        val request: WeightEditRequest,
        val inUseWarning: String? = null,
    ) : WeightsEditorCommand

    /** Updates the criterion highlighted in the donut center without changing weights. */
    data class FocusCriterion(
        val index: Int,
    ) : WeightsEditorCommand

    /** Transfers weight between adjacent unlocked slices [leftIndex] and `leftIndex + 1`. */
    data class DragBoundary(
        val leftIndex: Int,
        val newLeftFraction: Double,
    ) : WeightsEditorCommand

    /** Rebalances an unlocked criterion from its whole-percentage slider position. */
    data class SetSliderPercent(
        val index: Int,
        val percent: Int,
    ) : WeightsEditorCommand

    /** Records immediate keystrokes for validation and restarts the 1.5 s debounce timer. */
    data class ChangeFieldText(
        val index: Int,
        val text: String,
    ) : WeightsEditorCommand

    /** Immediately validates/commits or reverts a field on blur or keyboard Enter/Done. */
    data class CommitField(
        val index: Int,
    ) : WeightsEditorCommand

    /** Toggles lock status for a criterion, snapping locked integers so they cannot drift. */
    data class ToggleLock(
        val index: Int,
    ) : WeightsEditorCommand

    /** Distributes unlocked remainder evenly via [de.felixlf.gradingscale2.entities.rubric.WeightMath.splitEvenly]. */
    data object SplitEvenly : WeightsEditorCommand

    /** Cancels timers, flushes pending valid edits, and emits [WeightsEditorUIEvent.ApplyCriteria] when safe. */
    data object Apply : WeightsEditorCommand

    /** Cancels pending timers and emits [WeightsEditorUIEvent.Dismiss] without saving. */
    data object Cancel : WeightsEditorCommand
}
