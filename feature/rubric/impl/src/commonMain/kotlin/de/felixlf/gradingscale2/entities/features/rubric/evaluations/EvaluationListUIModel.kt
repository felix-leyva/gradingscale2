package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** The evaluations of one rubric (#21): list with progress, and "New evaluation". */
internal interface EvaluationListUIModel :
    UIModelWithEvents<EvaluationListUIState, EvaluationListCommand, EvaluationListUIEvent>
