package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome

/** Side effects decided by the pure reducer and executed by the UIModel. */
internal sealed interface WizardEffect {
    /** Carries the scale the reducer checked, so saving can never run without one. */
    data class Save(val isDraft: Boolean, val gradeScale: GradeScale) : WizardEffect

    data class FocusDescriptor(val cell: DescriptorCell) : WizardEffect

    /** Only for outcomes that the teacher must hear about (CreateRubricSessionReducer). */
    data class AnnounceDescriptors(val outcome: ScaleChangeOutcome) : WizardEffect

    data object Close : WizardEffect
}
