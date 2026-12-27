package de.felixlf.gradingscale2.features.account.status

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModel

internal class AccountStatusViewModel(
    uiModel: AccountStatusUIModel,
) : ViewModel(uiModel.scope),
    AccountStatusUIModel by uiModel
