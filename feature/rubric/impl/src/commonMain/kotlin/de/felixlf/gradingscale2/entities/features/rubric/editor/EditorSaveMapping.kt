package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.ImmutableList

/**
 * What the editor writes for its working copy. It writes the session's isDraft, which only "Use for evaluation" clears:
 * editing never publishes a draft (OQ-12).
 */
internal object EditorSaveMapping {
    /**
     * With a known scale, descriptors are pruned to leaf × active levels (toRubricForSave). Without one (the stored scale
     * was deleted, EditorScaleResolver) the stored levels and the descriptors of all levels are written back unchanged until the
     * teacher picks a scale. Also then the texts of criteria that are not graded are left out, as storage does itself: in the
     * editor's copy only, they would look like changes made here and win over another device's texts when the criterion returns.
     */
    fun rubricForSave(draft: RubricDraft, scales: ImmutableList<GradeScale>?): Rubric =
        scales?.let { EditorScaleResolver.resolve(it, draft) }
            ?.let { draft.toRubricForSave(it, isDraft = draft.rubric.isDraft) }
            ?: draft.rubric.withTextsOfGradedCriteria()

    private fun Rubric.withTextsOfGradedCriteria(): Rubric =
        copy(descriptors = descriptors.removingAll { it.criterionId !in leafCriterionIds })
}
