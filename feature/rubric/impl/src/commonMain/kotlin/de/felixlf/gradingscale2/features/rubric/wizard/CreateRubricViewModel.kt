package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModel

internal class CreateRubricViewModel(
    uiModel: CreateRubricUIModel,
) : ViewModel(uiModel.scope),
    CreateRubricUIModel by uiModel
