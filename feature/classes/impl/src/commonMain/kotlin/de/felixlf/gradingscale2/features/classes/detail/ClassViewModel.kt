package de.felixlf.gradingscale2.features.classes.detail

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIModel

internal class ClassViewModel(
    uiModel: ClassUIModel,
) : ViewModel(uiModel.scope),
    ClassUIModel by uiModel
