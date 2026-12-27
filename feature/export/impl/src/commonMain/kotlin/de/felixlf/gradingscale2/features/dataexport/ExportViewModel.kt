package de.felixlf.gradingscale2.features.dataexport

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.dataexport.ExportUIModel

internal class ExportViewModel(
    uiModel: ExportUIModel,
) : ViewModel(uiModel.scope),
    ExportUIModel by uiModel
