package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** "New evaluation": what can be chosen, and the write. Apart from the list, so that other screens can open the form. */
internal interface NewEvaluationUIModel :
    UIModelWithEvents<NewEvaluationUIState, NewEvaluationCommand, NewEvaluationUIEvent>
