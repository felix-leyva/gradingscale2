package de.felixlf.gradingscale2.features.rubric.wizard

import de.felixlf.gradingscale2.features.rubric.components.WeightEditRequest

/**
 * Transient view state of the wizard's pickers and modals. Held by the Stateful screen (never in UIState): it is pure
 * presentation, and the weights modal it opens needs Koin, which a Stateless composable must not touch.
 */
internal sealed interface WizardOverlay {
    /** Phone sheet or desktop dropdown of the Basics step. */
    data object ScalePicker : WizardOverlay

    data class Weights(val request: WeightEditRequest) : WizardOverlay

    /** Share-of-grade sheet/dialog from the tree's pie button (phone, and desktop without aside). */
    data object SharePie : WizardOverlay
}
