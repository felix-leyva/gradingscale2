package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIModel

internal class NewEvaluationViewModel(
    uiModel: NewEvaluationUIModel,
) : ViewModel(uiModel.scope),
    NewEvaluationUIModel by uiModel
