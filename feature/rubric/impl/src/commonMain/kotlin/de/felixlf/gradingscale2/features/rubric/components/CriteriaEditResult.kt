package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet

@Immutable
internal data class CriteriaEditResult(
    val updatedCriteria: PersistentList<Criterion>,
    val updatedCollapsedIds: PersistentSet<String>,
)
