package de.felixlf.gradingscale2.features.sharing

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModel

internal class ShareViewModel(
    uiModel: ShareUIModel,
) : ViewModel(uiModel.scope),
    ShareUIModel by uiModel
