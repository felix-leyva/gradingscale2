package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.uimodel.UIModel

/** All evaluations in groups, with the class filter. Creating one is NewEvaluationUIModel. */
internal interface EvaluationListUIModel : UIModel<EvaluationListUIState, EvaluationListCommand>
