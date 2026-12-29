package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModel

internal class SyncChangesViewModel(uiModel: SyncChangesUIModel) : ViewModel(uiModel.scope), SyncChangesUIModel by uiModel
