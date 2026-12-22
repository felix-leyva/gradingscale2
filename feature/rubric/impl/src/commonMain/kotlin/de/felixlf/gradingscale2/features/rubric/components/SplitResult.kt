package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet

/** A confirmed split with everything its Undo needs. */
@Immutable
internal data class SplitResult(
    val splitCriterion: Criterion,
    val updatedCriteria: PersistentList<Criterion>,
    val updatedCollapsedIds: PersistentSet<String>,
    val previousCriteria: PersistentList<Criterion>,
    val previousCollapsedIds: PersistentSet<String>,
)
