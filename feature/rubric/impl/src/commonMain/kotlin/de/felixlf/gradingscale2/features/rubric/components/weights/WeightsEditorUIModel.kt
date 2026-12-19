package de.felixlf.gradingscale2.features.rubric.components.weights

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Pure-Kotlin presentation contract for the weights editor (zero Molecule, zero Compose UI imports).
 * Changes stay isolated inside the editor until [WeightsEditorUIEvent.Applied] fires on Apply.
 */
internal interface WeightsEditorUIModel {
    val uiState: StateFlow<WeightsEditorUIState>
    val events: Flow<WeightsEditorUIEvent>

    fun sendCommand(command: WeightsEditorCommand)
}
