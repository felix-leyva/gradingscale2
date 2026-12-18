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
    val onUndoDelete: ((DeletedCriterionSnapshot) -> Unit)? = null,
)
