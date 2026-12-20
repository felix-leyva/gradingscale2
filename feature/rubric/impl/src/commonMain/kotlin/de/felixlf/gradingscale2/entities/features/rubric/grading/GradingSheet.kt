package de.felixlf.gradingscale2.entities.features.rubric.grading

/**
 * Phone overlays. Held by the UIModel (unlike #21's view-only overlays) because auto-advance needs the stored grades
 * and in-flight writes, and the typed percentage drives the preview (OQ-9).
 */
internal sealed interface GradingSheet {
    data class Level(val criterionId: String, val percentText: String) : GradingSheet

    data object Students : GradingSheet

    data object Calculation : GradingSheet
}
