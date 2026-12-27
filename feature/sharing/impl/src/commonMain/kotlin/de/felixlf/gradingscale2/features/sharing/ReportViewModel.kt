package de.felixlf.gradingscale2.features.sharing

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModel

internal class ReportViewModel(
    uiModel: ReportUIModel,
) : ViewModel(uiModel.scope),
    ReportUIModel by uiModel
