package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome

/** Side effects decided by the pure reducer and run by the UIModel. */
internal sealed interface EditorEffect {
    data object Save : EditorEffect

    /** Writes the copy that is not saved yet, if any; nothing waits for it. */
    data object SaveNow : EditorEffect

    data class AnnounceScaleChange(
        val gradeScaleName: String,
        val previousGradeScaleId: String?,
        val outcome: ScaleChangeOutcome,
    ) : EditorEffect

    data class Duplicate(val copyName: String) : EditorEffect

    data class RestoreScale(val fallbackName: String) : EditorEffect

    data object OpenNewEvaluation : EditorEffect

    data object OpenShare : EditorEffect

    /** Closed when it is gone; else stay, not busy. */
    data object DeleteRubric : EditorEffect

    /** Flush, then Closed; on failure stay, not busy, leaveFailed. */
    data object Leave : EditorEffect

    /** Back right after a failed leave flush with no edit since: close without another attempt (the teacher was told). */
    data object Close : EditorEffect
}
