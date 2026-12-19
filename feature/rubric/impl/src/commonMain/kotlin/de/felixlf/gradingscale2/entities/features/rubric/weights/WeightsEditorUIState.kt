package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

/**
 * Immutable snapshot of the Weights Editor modal. All derived flags and donut geometry
 * (including [focusedItem]) are stored once at construction rather than recomputed in getters;
 * [isInitialized] guards the initial `StateFlow` emission before [WeightsEditorCommand.Open] settles.
 */
@Immutable
internal data class WeightsEditorUIState(
    val isInitialized: Boolean,
    val scope: WeightEditorScope,
    val items: ImmutableList<WeightCriterionItem>,
    val focusedIndex: Int,
    val focusedItem: WeightCriterionItem?,
    val slices: ImmutableList<DonutSlice>,
    val handles: ImmutableList<DonutHandle>,
    val isSplitEvenlyEnabled: Boolean,
    val unlockedCount: Int,
    val inUseWarning: String?,
)
