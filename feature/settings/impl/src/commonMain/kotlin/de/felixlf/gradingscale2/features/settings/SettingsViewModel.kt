package de.felixlf.gradingscale2.features.settings

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIModel

internal class SettingsViewModel(uiModel: SettingsUIModel) :
    ViewModel(uiModel.scope),
    SettingsUIModel by uiModel
