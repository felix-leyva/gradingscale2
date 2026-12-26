package de.felixlf.gradingscale2.features.account.signin

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModel

internal class SignInViewModel(
    uiModel: SignInUIModel,
) : ViewModel(uiModel.scope),
    SignInUIModel by uiModel
