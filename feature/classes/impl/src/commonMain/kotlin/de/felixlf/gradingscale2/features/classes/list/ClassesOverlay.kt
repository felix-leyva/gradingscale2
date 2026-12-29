package de.felixlf.gradingscale2.features.classes.list

/**
 * View-only window state of the list of classes, held by the stateful screen, never in UIState (EvaluationOverlay
 * precedent: an open form is lost on rotation).
 */
internal sealed interface ClassesOverlay {
    /** [copyFromClassId] = the desktop pane's "Copy to a new class" (copy mode, preselected); null = "New class". */
    data class NewClass(val copyFromClassId: String?) : ClassesOverlay

    /** The window of the export feature, opened from the desktop pane. */
    data class ExportGrades(val classId: String) : ClassesOverlay
}
