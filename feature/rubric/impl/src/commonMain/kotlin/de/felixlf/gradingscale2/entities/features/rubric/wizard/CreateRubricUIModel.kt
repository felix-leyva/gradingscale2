package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** The create-rubric wizard (#18): one draft, five steps, saved as rubric or draft through UpsertRubricUseCase. */
internal interface CreateRubricUIModel :
    UIModelWithEvents<CreateRubricUIState, CreateRubricCommand, CreateRubricUIEvent> {
    /** What has to come back after Android ended the app; null while there is nothing to lose. */
    fun snapshot(): WizardSnapshot?
}
