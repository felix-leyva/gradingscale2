package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_failed
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_deleted_snackbar
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import de.felixlf.gradingscale2.entities.rubric.StudentNameParser
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EditEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin UIModel of one evaluation. The database flow is the only source of truth (no working copy): every action
 * is one discrete write through [EvaluationSession]'s writer, the remove/Undo flow lives in [StudentRemoval]. The stored
 * evaluation is a stateIn flow shared with uiState, so sendCommand reads it synchronously instead of the lagging uiState.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EvaluationUIModelImpl(
    override val scope: CoroutineScope,
    private val getEvaluation: GetEvaluationUseCase,
    private val getEvaluationResults: GetEvaluationResultsUseCase,
    private val editEvaluation: EditEvaluationUseCase,
    private val deleteEvaluation: DeleteEvaluationUseCase,
    showSnackbar: ShowSnackbarUseCase,
) : EvaluationUIModel {
    override val events: Channel<EvaluationUIEvent> = Channel(Channel.BUFFERED)

    private val evaluationId = MutableStateFlow<String?>(null)
    private val isBusy = MutableStateFlow(false)
    private val snackbars = EvaluationSnackbars(scope, showSnackbar)
    private var session: EvaluationSession? = null

    private val stored: StateFlow<Stored> = evaluationId
        .filterNotNull()
        .flatMapLatest { id -> getEvaluation(id).map { evaluation -> evaluation?.let(Stored::Found) ?: Stored.Missing } }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), Stored.Loading)

    override val uiState: StateFlow<EvaluationUIState> = combine(
        stored,
        evaluationId.filterNotNull().flatMapLatest { id -> getEvaluationResults(id) },
        isBusy,
        ::stateOf,
    ).stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), EvaluationUIState.Loading)

    override fun sendCommand(command: EvaluationCommand) {
        if (command is EvaluationCommand.Load) return load(command.evaluationId)
        // Loading or missing (deleted elsewhere, or by our own Delete before the pop): there is nothing to edit.
        val current = session?.takeIf { stored.value is Stored.Found } ?: return
        when (command) {
            is EvaluationCommand.UpdateDetails -> launchEdit(current, EvaluationEdit.Rename(command.name, command.groupName))
            is EvaluationCommand.AddStudents -> StudentNameParser.parse(command.text)
                .takeIf { it.isNotEmpty() }
                ?.let { names -> launchEdit(current, EvaluationEdit.AddStudents(names)) }
            is EvaluationCommand.RenameStudent -> launchEdit(current, EvaluationEdit.RenameStudent(command.studentId, command.name))
            is EvaluationCommand.RemoveStudent -> scope.launch { current.removal.remove(command.studentId, command.confirmed) }
            EvaluationCommand.Delete -> delete(current)
            is EvaluationCommand.Load -> Unit
        }
    }

    private fun load(id: String) {
        if (evaluationId.value == id) return
        session = EvaluationSession(id, editEvaluation, deleteEvaluation, getEvaluationResults, snackbars) { studentId ->
            events.trySend(EvaluationUIEvent.ConfirmRemoval(studentId))
        }
        evaluationId.value = id
    }

    private fun stateOf(stored: Stored, results: EvaluationResults?, busy: Boolean): EvaluationUIState = when (stored) {
        Stored.Loading -> EvaluationUIState.Loading
        Stored.Missing -> EvaluationUIState(isLoading = false, isMissing = true, isBusy = busy)
        is Stored.Found -> EvaluationUIState(
            isLoading = false,
            evaluationId = stored.evaluation.id,
            name = stored.evaluation.name,
            groupName = stored.evaluation.className,
            students = StudentStatusItems.of(stored.evaluation, results),
            isBusy = busy,
        )
    }

    /** Launched on the immediate scope in command order, so the FIFO lock applies two quick adds in order. */
    private fun launchEdit(session: EvaluationSession, edit: EvaluationEdit) {
        scope.launch { session.writer.edit(edit) }
    }

    private fun delete(session: EvaluationSession) {
        if (!isBusy.compareAndSet(expect = false, update = true)) return
        scope.launch {
            if (session.writer.delete()) {
                snackbars.show(Res.string.rubric_evaluation_deleted_snackbar)
                events.send(EvaluationUIEvent.Deleted)
            } else {
                // DeleteFailed closes the confirmation, so the snackbar is not hidden under the sheet or dialog.
                events.send(EvaluationUIEvent.DeleteFailed)
                snackbars.show(Res.string.rubric_evaluation_delete_failed)
                isBusy.value = false
            }
        }
    }

    private sealed interface Stored {
        data object Loading : Stored

        data object Missing : Stored

        data class Found(val evaluation: Evaluation) : Stored
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
