package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import de.felixlf.gradingscale2.entities.rubric.RubricScaleRule

/** One lookup for what the editor shows, saves and changes, and for the "New evaluation" form, so they never disagree. */
internal object EditorScaleResolver {
    /**
     * Null when the scale is gone. Also null when a scale with its id exists but is not the one the texts were written for:
     * then it is a shipped scale that a version before #97 created again after all scales were deleted ([RubricScaleRule]).
     */
    fun resolve(scales: List<GradeScale>, draft: RubricDraft): GradeScale? = scales
        .firstOrNull { it.id == draft.rubric.gradeScaleId }
        ?.takeIf { RubricScaleRule.belongsTo(draft.rubric, it) }
}
