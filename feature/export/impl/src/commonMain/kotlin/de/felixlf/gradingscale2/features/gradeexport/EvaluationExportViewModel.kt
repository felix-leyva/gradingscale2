package de.felixlf.gradingscale2.features.gradeexport

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationExportUIModel

internal class EvaluationExportViewModel(uiModel: EvaluationExportUIModel) :
    ViewModel(uiModel.scope),
    EvaluationExportUIModel by uiModel
