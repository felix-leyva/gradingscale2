package de.felixlf.gradingscale2.features.import.shared

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIModel
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.uimodel.UIModel

internal class SharedImportViewModel(
    uiModel: SharedImportUIModel,
) : ViewModel(uiModel.scope),
    UIModel<SharedImportUIState, SharedImportCommand> by uiModel
