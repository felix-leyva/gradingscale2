package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModel

/** Also saves the wizard: only the ViewModel lives as long as the [SavedStateHandle], and the UIModel stays pure Kotlin. */
internal class CreateRubricViewModel(
    uiModel: CreateRubricUIModel,
    savedStateHandle: SavedStateHandle,
) : ViewModel(uiModel.scope),
    CreateRubricUIModel by uiModel {
    init {
        WizardSavedState.register(savedStateHandle, uiModel::snapshot)
    }
}
