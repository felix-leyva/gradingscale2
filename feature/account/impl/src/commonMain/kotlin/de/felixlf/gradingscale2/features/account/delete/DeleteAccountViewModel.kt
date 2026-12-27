package de.felixlf.gradingscale2.features.account.delete

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIModel

internal class DeleteAccountViewModel(
    uiModel: DeleteAccountUIModel,
) : ViewModel(uiModel.scope),
    DeleteAccountUIModel by uiModel
