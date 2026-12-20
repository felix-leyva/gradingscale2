package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import kotlinx.collections.immutable.ImmutableList

/**
 * Inputs the reducer needs besides the session, read from the UIModel's own stateIn flows (never from uiState, which
 * lags the session). The current scale is resolved from the session's draft inside the reducer, so two quick scale
 * picks always remap from the scale the first one switched to.
 */
internal data class EditContext(
    val scales: ImmutableList<GradeScale>,
    val usage: RubricUsage?,
)
