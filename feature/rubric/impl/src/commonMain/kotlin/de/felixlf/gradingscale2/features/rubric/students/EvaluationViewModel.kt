package de.felixlf.gradingscale2.features.rubric.students

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIModel

internal class EvaluationViewModel(
    uiModel: EvaluationUIModel,
) : ViewModel(uiModel.scope),
    EvaluationUIModel by uiModel
