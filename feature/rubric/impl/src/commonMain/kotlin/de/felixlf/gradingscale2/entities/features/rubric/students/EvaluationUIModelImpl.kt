package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_delete_failed
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_deleted_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_save_failed
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin UIModel of one evaluation. The database flow is the only source of truth (no working copy): every action
 * is one discrete write through [EvaluationWriter]. The stored evaluation is a stateIn flow shared with uiState, so
 * sendCommand reads it synchronously instead of the lagging uiState.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EvaluationUIModelImpl(
    override val scope: CoroutineScope,
    private val getEvaluation: GetEvaluationUseCase,
    private val getEvaluationResults: GetEvaluationResultsUseCase,
    private val getRubric: GetRubricUseCase,
    private val renameEvaluation: RenameEvaluationUseCase,
    private val deleteEvaluation: DeleteEvaluationUseCase,
    getResultRounding: GetResultRoundingUseCase,
    showSnackbar: ShowSnackbarUseCase,
) : EvaluationUIModel {
    override val events: Channel<EvaluationUIEvent> = Channel(Channel.BUFFERED)

    private val evaluationId = MutableStateFlow<String?>(null)
    private val isBusy = MutableStateFlow(false)
    private val snackbars = EvaluationSnackbars(scope, showSnackbar)
    private var writer: EvaluationWriter? = null

    private val stored: StateFlow<Stored> = evaluationId
        .filterNotNull()
        .flatMapLatest { id -> getEvaluation(id).map { evaluation -> evaluation?.let(Stored::Found) ?: Stored.Missing } }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), Stored.Loading)

    /** Not from the results: without the grade scale there are none, and then the name says which rubric to repair. */
    private val rubricName: Flow<String?> = stored
        .map { (it as? Stored.Found)?.evaluation?.rubricId }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else getRubric(id).map { it?.name } }

    override val uiState: StateFlow<EvaluationUIState> = combine(
        stored,
        evaluationId.filterNotNull().flatMapLatest { id -> getEvaluationResults(id) },
        rubricName,
        isBusy,
        getResultRounding(),
        ::stateOf,
    ).stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), EvaluationUIState.Loading)

    override fun sendCommand(command: EvaluationCommand) {
        if (command is EvaluationCommand.Load) return load(command.evaluationId)
        // Loading or missing (deleted elsewhere, or by our own Delete before the pop): there is nothing to edit.
        val current = writer?.takeIf { stored.value is Stored.Found } ?: return
        when (command) {
            // Launched on the immediate scope in command order, so the writer's FIFO lock applies two renames in order.
            is EvaluationCommand.Rename -> scope.launch { current.rename(command.name) }
            EvaluationCommand.Delete -> delete(current)
            is EvaluationCommand.Load -> Unit
        }
    }

    private fun load(id: String) {
        if (evaluationId.value == id) return
        writer = EvaluationWriter(id, renameEvaluation, deleteEvaluation) { snackbars.show(Res.string.rubric_evaluation_save_failed) }
        evaluationId.value = id
    }

    private fun stateOf(
        stored: Stored,
        results: EvaluationResults?,
        rubricName: String?,
        busy: Boolean,
        rounding: ResultRounding,
    ): EvaluationUIState = when (stored) {
        Stored.Loading -> EvaluationUIState.Loading
        Stored.Missing -> EvaluationUIState(isLoading = false, isMissing = true, isBusy = busy)
        is Stored.Found -> EvaluationUIState(
            isLoading = false,
            evaluationId = stored.evaluation.id,
            name = stored.evaluation.name,
            classId = stored.evaluation.classId,
            className = stored.evaluation.className,
            rubricName = rubricName,
            students = StudentStatusItems.of(stored.evaluation, results, rounding),
            isBusy = busy,
        )
    }

    private fun delete(writer: EvaluationWriter) {
        if (!isBusy.compareAndSet(expect = false, update = true)) return
        scope.launch {
            if (writer.delete()) {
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
