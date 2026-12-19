package de.felixlf.gradingscale2.entities.features.rubric.weights

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

/**
 * Isolated mutable-session snapshot held inside [WeightsEditorUIModelImpl] so caller criteria
 * stay untouched on Cancel and raw pending field edits survive unrelated state projections.
 */
@Immutable
internal data class WeightsEditorDraftState(
    val isInitialized: Boolean,
    val sourceCriteria: PersistentList<Criterion>,
    val request: WeightEditRequest?,
    val scope: WeightEditorScope,
    val resolvedParentIndex: Int?,
    val weights: PersistentList<Double>,
    val locks: PersistentList<Boolean>,
    val focusedIndex: Int,
    val rawFieldTexts: PersistentMap<String, String>,
    val fieldFeedbacks: PersistentMap<String, WeightFieldFeedback>,
    val inUseWarning: String?,
) {
    companion object {
        val Empty: WeightsEditorDraftState = WeightsEditorDraftState(
            isInitialized = false,
            sourceCriteria = persistentListOf(),
            request = null,
            scope = WeightEditorScope.MainCriteria,
            resolvedParentIndex = null,
            weights = persistentListOf(),
            locks = persistentListOf(),
            focusedIndex = -1,
            rawFieldTexts = persistentMapOf(),
            fieldFeedbacks = persistentMapOf(),
            inUseWarning = null,
        )
    }
}
