package de.felixlf.gradingscale2.features.account.setup

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIModel

internal class FirstSyncViewModel(
    uiModel: FirstSyncUIModel,
) : ViewModel(uiModel.scope),
    FirstSyncUIModel by uiModel
