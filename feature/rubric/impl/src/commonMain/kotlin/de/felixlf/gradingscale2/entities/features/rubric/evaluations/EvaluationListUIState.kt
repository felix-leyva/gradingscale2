package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class EvaluationListUIState(
    val isLoading: Boolean,
    /** The filtered evaluations. Empty with [filterOptions] = there are only evaluations of archived classes. */
    val sections: ImmutableList<EvaluationListSection> = persistentListOf(),
    /** All, the active classes with evaluations A–Z, Archived if there are any. Empty without evaluations. */
    val filterOptions: ImmutableList<EvaluationFilterOption> = persistentListOf(),
    /** At least one saved rubric can be used for an evaluation. */
    val hasUsableRubric: Boolean = false,
) {
    val isEmpty: Boolean = !isLoading && filterOptions.isEmpty()

    /** The form would offer nothing, so the empty list leads to Rubrics instead. */
    val needsRubricFirst: Boolean = isEmpty && !hasUsableRubric

    companion object {
        val Loading = EvaluationListUIState(isLoading = true)
    }
}
