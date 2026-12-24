package de.felixlf.gradingscale2.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationCommand
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIModel
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow

/** Stores nothing: a test sends the answer itself through [events]. */
internal class FakeNewEvaluationUIModel(state: NewEvaluationUIState = NewEvaluationUIState.Loading) : NewEvaluationUIModel {
    override val scope = CoroutineScope(Dispatchers.Unconfined)
    override val events = Channel<NewEvaluationUIEvent>(Channel.BUFFERED)
    override val uiState = MutableStateFlow(state)
    val commands = mutableListOf<NewEvaluationCommand>()

    override fun sendCommand(command: NewEvaluationCommand) {
        commands += command
    }
}
