package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** One evaluation (#21): details and student list; every action is one discrete, serialised write. */
internal interface EvaluationUIModel : UIModelWithEvents<EvaluationUIState, EvaluationCommand, EvaluationUIEvent>
