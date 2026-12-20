package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome

/** Side effects decided by the pure reducer and run by the UIModel. */
internal sealed interface EditorEffect {
    data object Save : EditorEffect

    data class AnnounceScaleChange(
        val gradeScaleName: String,
        val previousGradeScaleId: String?,
        val outcome: ScaleChangeOutcome,
    ) : EditorEffect

    data class Duplicate(val copyName: String) : EditorEffect

    data object OpenEvaluation : EditorEffect

    /** Flush, then Closed; on failure stay, not busy, leaveFailed. */
    data object Leave : EditorEffect

    /** Back right after a failed leave flush with no edit since: close without another attempt (the teacher was told). */
    data object Close : EditorEffect
}
