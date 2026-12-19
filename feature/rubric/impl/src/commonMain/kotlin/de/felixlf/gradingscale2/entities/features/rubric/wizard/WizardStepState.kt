package de.felixlf.gradingscale2.entities.features.rubric.wizard

/** One entry of the desktop rail and the phone progress bar, precomputed so both read the same rules. */
internal data class WizardStepState(
    val step: WizardStep,
    val isDone: Boolean,
    val isCurrent: Boolean,
    val isEnabled: Boolean,
) {
    val number: Int = step.ordinal + 1
}
