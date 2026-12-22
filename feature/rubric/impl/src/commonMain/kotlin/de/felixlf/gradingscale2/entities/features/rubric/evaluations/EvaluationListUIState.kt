package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class EvaluationListUIState(
    val isLoading: Boolean,
    /** The rubric was deleted: the screen shows "This rubric no longer exists." and only the back arrow. */
    val isMissing: Boolean = false,
    val rubricName: String = "",
    val items: ImmutableList<EvaluationListItem> = persistentListOf(),
    /** Active classes A–Z for the "New evaluation" form; loaded with the list, so the form opens filled. */
    val classOptions: ImmutableList<EvaluationClassOption> = persistentListOf(),
    /** The write of a new evaluation runs. */
    val isCreating: Boolean = false,
) {
    /** The "New evaluation" form may start grading once a class is chosen; while loading, that class may be gone. */
    val canCreate: Boolean = !isLoading && !isCreating

    /** Off while the write runs: New class would replace the form under it. */
    val isNewClassEnabled: Boolean = !isCreating
    val isEmpty: Boolean = !isLoading && !isMissing && items.isEmpty()

    companion object {
        val Loading = EvaluationListUIState(isLoading = true)
    }
}
