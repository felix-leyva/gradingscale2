package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList

/** One group with its evaluations, newest first. A group without any is not in the list. */
internal data class EvaluationListSection(
    val group: EvaluationGroup,
    val items: ImmutableList<EvaluationListItem>,
)
