package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.serialization.Serializable

/** Everything the teacher entered in the wizard; open dialogs and "saving" are left out on purpose. */
@Serializable
internal data class WizardSnapshot(
    val draft: RubricDraft,
    val step: WizardStep,
)
