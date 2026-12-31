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

    /** The working copy took over changes of another device; the screen shows the quiet note. */
    data class OtherDeviceChanged(val note: OtherDeviceNote) : EditRubricUIEvent

    data class OpenRubric(val rubricId: String) : EditRubricUIEvent

    /** Every edit is stored: the "New evaluation" form may open over the editor. */
    data object OpenNewEvaluation : EditRubricUIEvent

    /** Every edit is stored: the share window may open over the editor. */
    data object OpenShare : EditRubricUIEvent

    /** Nothing was deleted: evaluations use the rubric, also if the screen has not heard of them yet. */
    data class RubricDeletionRefused(val evaluationCount: Int) : EditRubricUIEvent

    /** Nothing was deleted. Sent before the message about it. */
    data object RubricDeletionFailed : EditRubricUIEvent

    data object Closed : EditRubricUIEvent
}
