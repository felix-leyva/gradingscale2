package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

/** One evaluation (#21): name, progress and its class's students (read-only); every write is serialised. */
internal interface EvaluationUIModel : UIModelWithEvents<EvaluationUIState, EvaluationCommand, EvaluationUIEvent>
