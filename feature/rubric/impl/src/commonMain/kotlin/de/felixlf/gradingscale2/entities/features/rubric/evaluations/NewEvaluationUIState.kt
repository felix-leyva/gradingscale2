package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class NewEvaluationUIState(
    val isLoading: Boolean,
    /** The form is for one rubric, so it offers none. Also while loading, so no field appears that goes away again. */
    val isRubricFixed: Boolean = true,
    /** That rubric; null while loading and when it was deleted. */
    val fixedRubric: EvaluationRubricOption? = null,
    /** Saved rubrics A–Z that can be used for an evaluation, no drafts. */
    val rubricOptions: ImmutableList<EvaluationRubricOption> = persistentListOf(),
    /** Also true when none of them can be used: "no rubrics yet" would then be wrong. */
    val hasSavedRubrics: Boolean = false,
    /** Active classes A–Z. */
    val classOptions: ImmutableList<EvaluationClassOption> = persistentListOf(),
    /** The write of a new evaluation runs. */
    val isCreating: Boolean = false,
) {
    /** Off while the write runs: New class would replace the form under it. */
    val isNewClassEnabled: Boolean = !isCreating

    /**
     * The ids live in the form. [classId] may name a class the options do not hold yet (just created). While loading,
     * a restored choice may be gone.
     */
    fun canCreate(chosenRubricId: String?, classId: String?): Boolean =
        !isLoading && !isCreating && classId != null && hasRubric(chosenRubricId)

    private fun hasRubric(chosenRubricId: String?): Boolean =
        if (isRubricFixed) fixedRubric != null else rubricOptions.any { it.rubricId == chosenRubricId }

    companion object {
        val Loading = NewEvaluationUIState(isLoading = true)
    }
}
