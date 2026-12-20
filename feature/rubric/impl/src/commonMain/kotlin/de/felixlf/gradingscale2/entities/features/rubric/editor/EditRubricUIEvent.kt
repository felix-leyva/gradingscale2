package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome

/** One-shot impulses only; navigation itself is executed by the route through the entry callbacks. */
internal sealed interface EditRubricUIEvent {
    /**
     * The screen shows the scale snackbar; the UIModel stays free of Compose and formatted strings.
     * [previousGradeScaleId] null = the old scale no longer exists, so the snackbar offers no Undo.
     */
    data class ScaleChanged(
        val gradeScaleName: String,
        val previousGradeScaleId: String?,
        val outcome: ScaleChangeOutcome,
    ) : EditRubricUIEvent

    data class OpenRubric(val rubricId: String) : EditRubricUIEvent

    data class OpenEvaluation(val rubricId: String) : EditRubricUIEvent

    data object Closed : EditRubricUIEvent
}
