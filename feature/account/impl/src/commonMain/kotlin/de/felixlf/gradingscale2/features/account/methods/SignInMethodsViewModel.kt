package de.felixlf.gradingscale2.features.account.methods

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIModel

internal class SignInMethodsViewModel(
    uiModel: SignInMethodsUIModel,
) : ViewModel(uiModel.scope),
    SignInMethodsUIModel by uiModel
