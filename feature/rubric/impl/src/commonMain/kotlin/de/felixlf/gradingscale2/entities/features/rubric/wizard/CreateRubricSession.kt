package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.rubric.RubricDraft

/** Local wizard state in ONE MutableStateFlow so a draft edit and a step change can never interleave. */
internal data class CreateRubricSession(
    val draft: RubricDraft,
    val step: WizardStep,
    val isLeaveDialogOpen: Boolean,
    val isSaving: Boolean,
) {
    /** × / back on an untouched wizard closes at once: nothing to lose (OQ-6). Ignores the auto-suggestion. */
    val isPristine: Boolean = draft.isUntouched

    companion object {
        val Initial: CreateRubricSession = CreateRubricSession(
            draft = RubricDraft.Empty,
            step = WizardStep.Basics,
            isLeaveDialogOpen = false,
            isSaving = false,
        )
    }
}
