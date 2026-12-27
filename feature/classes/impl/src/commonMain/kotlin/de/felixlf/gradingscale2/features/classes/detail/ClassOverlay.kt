package de.felixlf.gradingscale2.features.classes.detail

/** View-only window state of the phone class screen (EvaluationOverlay precedent). One window at a time. */
internal enum class ClassOverlay {
    /** The ⋮ sheet: Export grades / Copy to a new class / Archive ↔ Restore / Delete class. */
    Actions,

    /** New class with copy mode and this class preselected. */
    CopyToNewClass,

    /** The window of the export feature. */
    ExportGrades,
}
