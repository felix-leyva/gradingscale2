package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow

/** Answers nothing by itself: the test sets [uiState] and sends [events]. */
internal class FakeEditRubricUIModel(state: EditRubricUIState) : EditRubricUIModel {
    override val scope = CoroutineScope(Dispatchers.Unconfined)
    override val events = Channel<EditRubricUIEvent>(Channel.BUFFERED)
    override val uiState = MutableStateFlow(state)
    val commands = mutableListOf<EditRubricCommand>()

    override fun sendCommand(command: EditRubricCommand) {
        commands += command
    }
}
