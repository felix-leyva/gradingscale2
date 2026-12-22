package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.rubric.RubricDraft

/** Local wizard state in ONE MutableStateFlow so a draft edit and a step change can never interleave. */
internal data class CreateRubricSession(
    val draft: RubricDraft,
    val step: WizardStep,
    val isLeaveDialogOpen: Boolean,
    val isSaving: Boolean,
    /** Saved or discarded: only the closing event is still on its way to the route. */
    val isFinished: Boolean,
) {
    /** × / back on an untouched wizard closes at once: nothing to lose (OQ-6). Ignores the auto-suggestion. */
    val isPristine: Boolean = draft.isUntouched

    /**
     * Null while there is nothing to lose, so a wizard already finished when Android saves does not come back. While
     * [isSaving] it is kept, as the write can still fail: if the write succeeds after that and then the process ends,
     * the wizard comes back and the rubric can be saved a second time.
     */
    fun toSnapshot(): WizardSnapshot? = if (isPristine || isFinished) null else WizardSnapshot(draft = draft, step = step)

    companion object {
        val Initial: CreateRubricSession = CreateRubricSession(
            draft = RubricDraft.Empty,
            step = WizardStep.Basics,
            isLeaveDialogOpen = false,
            isSaving = false,
            isFinished = false,
        )

        fun from(snapshot: WizardSnapshot?): CreateRubricSession =
            if (snapshot == null) Initial else Initial.copy(draft = snapshot.draft, step = snapshot.step)
    }
}
