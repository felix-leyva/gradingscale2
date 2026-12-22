package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable

/** A drag that ended over a target. Kept apart from the drag state, so it can still be made after a question. */
@Immutable
internal data class CriteriaDrop(
    val drag: ActiveCriteriaDrag,
    val target: CriteriaDropTarget,
)
