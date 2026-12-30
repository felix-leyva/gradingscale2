package de.felixlf.gradingscale2.features.account.setup

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNoticeUIModel

internal class FirstSyncNoticeViewModel(
    uiModel: FirstSyncNoticeUIModel,
) : ViewModel(uiModel.scope),
    FirstSyncNoticeUIModel by uiModel
