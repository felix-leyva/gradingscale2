package de.felixlf.gradingscale2.features.import.examples

import androidx.lifecycle.ViewModel
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsEvent
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsUIModel
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsUIState
import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents

internal class ExampleRubricsViewModel(
    uiModel: ExampleRubricsUIModel,
) : ViewModel(uiModel.scope),
    UIModelWithEvents<ExampleRubricsUIState, ExampleRubricsCommand, ExampleRubricsEvent> by uiModel
