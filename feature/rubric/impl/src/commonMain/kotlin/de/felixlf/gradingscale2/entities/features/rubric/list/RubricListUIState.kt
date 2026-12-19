package de.felixlf.gradingscale2.entities.features.rubric.list

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Drafts listed separately because "Draft saved. Find it under Rubrics › Drafts." points there. */
internal data class RubricListUIState(
    val isLoading: Boolean,
    val drafts: ImmutableList<RubricListItem>,
    val rubrics: ImmutableList<RubricListItem>,
) {
    val isEmpty: Boolean = !isLoading && drafts.isEmpty() && rubrics.isEmpty()

    companion object {
        val Loading: RubricListUIState = RubricListUIState(isLoading = true, drafts = persistentListOf(), rubrics = persistentListOf())
    }
}
