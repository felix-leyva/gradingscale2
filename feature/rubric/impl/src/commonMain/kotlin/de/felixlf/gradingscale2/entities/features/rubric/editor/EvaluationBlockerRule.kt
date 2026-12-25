package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricDraft

/**
 * Whether a rubric can get an evaluation. One rule for the button in the editor, the rubrics that the "New evaluation"
 * form offers, and the empty list of evaluations, so they never disagree.
 */
internal object EvaluationBlockerRule {
    fun of(draft: RubricDraft, gradeScale: GradeScale?): EvaluationBlocker? = when {
        gradeScale == null -> EvaluationBlocker.NoGradeScale
        !draft.levels.canProceed(gradeScale) || draft.activeLevels(gradeScale).isEmpty() -> EvaluationBlocker.NoValidLevels
        else -> null
    }

    /** Saved, so no draft, and nothing blocks it: one that a new evaluation can be created with from anywhere. */
    fun isUsable(rubric: Rubric, gradeScales: List<GradeScale>): Boolean =
        !rubric.isDraft && blockerOf(RubricDraft.fromRubric(rubric), gradeScales) == null

    private fun blockerOf(draft: RubricDraft, gradeScales: List<GradeScale>): EvaluationBlocker? =
        of(draft, EditorScaleResolver.resolve(gradeScales, draft))
}
