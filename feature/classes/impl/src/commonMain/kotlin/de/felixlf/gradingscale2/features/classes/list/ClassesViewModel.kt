package de.felixlf.gradingscale2.features.classes.list

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIModel

internal class ClassesViewModel(
    uiModel: ClassesUIModel,
) : ViewModel(uiModel.scope),
    ClassesUIModel by uiModel
