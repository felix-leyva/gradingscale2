package de.felixlf.gradingscale2.features.account.panel

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIModel

internal class AccountPanelViewModel(
    uiModel: AccountPanelUIModel,
) : ViewModel(uiModel.scope),
    AccountPanelUIModel by uiModel
