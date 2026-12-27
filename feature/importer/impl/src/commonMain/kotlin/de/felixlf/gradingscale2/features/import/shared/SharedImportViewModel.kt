package de.felixlf.gradingscale2.features.import.shared

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.features.shared.SharedImportEvent
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIModel
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

internal class SharedImportViewModel(
    uiModel: SharedImportUIModel,
) : ViewModel(uiModel.scope),
    UIModelWithEvents<SharedImportUIState, SharedImportCommand, SharedImportEvent> by uiModel
