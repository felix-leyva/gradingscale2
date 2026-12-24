package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class EvaluationListUIState(
    val isLoading: Boolean,
    /** The rubric was deleted: the screen shows "This rubric no longer exists." and only the back arrow. */
    val isMissing: Boolean = false,
    val rubricName: String = "",
    /** The filtered evaluations. Empty with [filterOptions] = there are only evaluations of archived classes. */
    val sections: ImmutableList<EvaluationListSection> = persistentListOf(),
    /** All, the active classes with evaluations A–Z, Archived if there are any. Empty without evaluations. */
    val filterOptions: ImmutableList<EvaluationFilterOption> = persistentListOf(),
) {
    val isEmpty: Boolean = !isLoading && !isMissing && filterOptions.isEmpty()

    companion object {
        val Loading = EvaluationListUIState(isLoading = true)
    }
}
