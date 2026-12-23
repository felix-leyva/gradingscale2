package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/** The evaluations of one rubric (#21) in groups, with the class filter. Creating one is NewEvaluationUIModel. */
internal interface EvaluationListUIModel : UIModel<EvaluationListUIState, EvaluationListCommand>
