package de.felixlf.gradingscale2.features.sharing

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIModel

internal class MySharedViewModel(
    uiModel: MySharedUIModel,
) : ViewModel(uiModel.scope),
    MySharedUIModel by uiModel
