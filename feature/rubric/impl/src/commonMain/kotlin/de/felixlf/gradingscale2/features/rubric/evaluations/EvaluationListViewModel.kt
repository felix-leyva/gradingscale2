package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIModel

internal class EvaluationListViewModel(
    uiModel: EvaluationListUIModel,
) : ViewModel(uiModel.scope),
    EvaluationListUIModel by uiModel
