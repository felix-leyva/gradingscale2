package de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog

import de.felixlf.gradingscale2.entities.uimodel.UIModel
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUsingScaleUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Says which rubrics lose their results. The deletion itself stays with the list, which also chooses the next scale. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DeleteGradeScaleUIModel(
    override val scope: CoroutineScope,
    private val getRubricsUsingScale: GetRubricsUsingScaleUseCase,
) : UIModel<DeleteGradeScaleUIState, DeleteGradeScaleCommand> {
    private val gradeScaleId = MutableStateFlow<String?>(null)

    override val uiState: StateFlow<DeleteGradeScaleUIState> = gradeScaleId
        .filterNotNull()
        .flatMapLatest(::rubricsOrTimeout)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialValue = DeleteGradeScaleUIState.Loading)

    override fun sendCommand(command: DeleteGradeScaleCommand) = when (command) {
        is DeleteGradeScaleCommand.Load -> gradeScaleId.value = command.gradeScaleId
    }

    /** An answer that comes after the timeout still counts. */
    private fun rubricsOrTimeout(id: String): Flow<DeleteGradeScaleUIState> = channelFlow {
        val timeout = launch {
            delay(READ_TIMEOUT_MILLIS)
            send(DeleteGradeScaleUIState.CannotTell)
        }
        getRubricsUsingScale(id)
            .map<_, DeleteGradeScaleUIState>(DeleteGradeScaleUIState::Known)
            .catch { emit(DeleteGradeScaleUIState.CannotTell) }
            .collect {
                timeout.cancel()
                send(it)
            }
    }

    companion object {
        /** As long as the deletion itself waits for a read. */
        const val READ_TIMEOUT_MILLIS: Long = 5_000L
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
