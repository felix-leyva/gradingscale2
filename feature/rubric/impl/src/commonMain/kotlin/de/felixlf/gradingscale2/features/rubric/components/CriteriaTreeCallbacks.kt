package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList

@Immutable
internal data class CriteriaTreeCallbacks(
    val onCriteriaChange: (PersistentList<Criterion>) -> Unit,
    val onWeightClick: (WeightEditRequest) -> Unit,
    val onPieClick: (() -> Unit)? = null,
    val confirmDelete: ((target: CriterionDeleteTarget, proceed: () -> Unit) -> Unit)? = null,
    /**
     * Asks before a split deletes grades. Returns false when there is nothing to ask; the edit is then made at once and
     * without an Undo snackbar. Null = never ask (wizard: a new rubric has no grades).
     */
    val confirmSplit: ((split: CriterionSplit, proceed: () -> Unit) -> Boolean)? = null,
    val onUndoDelete: ((DeletedCriterionSnapshot) -> Unit)? = null,
)
