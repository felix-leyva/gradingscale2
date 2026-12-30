package de.felixlf.gradingscale2.features.sharing

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesUIModel

internal class SharingRulesViewModel(
    uiModel: SharingRulesUIModel,
) : ViewModel(uiModel.scope),
    SharingRulesUIModel by uiModel
