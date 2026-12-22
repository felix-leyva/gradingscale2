package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import arrow.core.getOrElse
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_create_failed
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationsForRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pure-Kotlin list UIModel (injected scope, no Molecule). Repository order is kept (creation order on both backends).
 * Create is guarded synchronously on the backing isCreating flow, never on the lagging uiState, so a double tap in one
 * frame writes once; the write is NonCancellable so leaving the screen never drops a half-made evaluation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class EvaluationListUIModelImpl(
    override val scope: CoroutineScope,
    private val getRubric: GetRubricUseCase,
    private val getEvaluationsForRubric: GetEvaluationsForRubricUseCase,
    private val getEvaluationResults: GetEvaluationResultsUseCase,
    private val getClasses: GetClassesUseCase,
    private val upsertEvaluation: UpsertEvaluationUseCase,
    private val getEvaluation: GetEvaluationUseCase,
    private val showSnackbar: ShowSnackbarUseCase,
) : EvaluationListUIModel {
    override val events: Channel<EvaluationListUIEvent> = Channel(Channel.BUFFERED)

    private val rubricId = MutableStateFlow<String?>(null)
    private val isCreating = MutableStateFlow(false)

    override val uiState: StateFlow<EvaluationListUIState> = combine(
        rubricId.filterNotNull().flatMapLatest(::observeRubric),
        getClasses().map(::activeOptions),
        isCreating,
    ) { state, options, creating -> state.copy(classOptions = options, isCreating = creating) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), EvaluationListUIState.Loading)

    override fun sendCommand(command: EvaluationListCommand) {
        when (command) {
            is EvaluationListCommand.Load -> rubricId.value = command.rubricId
            is EvaluationListCommand.Create -> create(command)
        }
    }

    private fun observeRubric(rubricId: String): Flow<EvaluationListUIState> = combine(
        getRubric(rubricId),
        EvaluationProgressSource.observe(getEvaluationsForRubric(rubricId), getEvaluationResults),
        ::stateOf,
    )

    private fun stateOf(rubric: Rubric?, items: ImmutableList<EvaluationListItem>): EvaluationListUIState =
        if (rubric == null) {
            EvaluationListUIState(isLoading = false, isMissing = true)
        } else {
            EvaluationListUIState(isLoading = false, rubricName = rubric.name, items = items)
        }

    /** Archived classes are not offered (spec §5.2); the use case's A–Z order is kept. */
    private fun activeOptions(classes: ImmutableList<ClassSummary>): ImmutableList<EvaluationClassOption> =
        classes.filterNot { it.schoolClass.archived }.map { summary ->
            EvaluationClassOption(
                classId = summary.schoolClass.id,
                name = summary.schoolClass.name,
                studentNames = summary.students.map { it.name }.toImmutableList(),
            )
        }.toImmutableList()

    private fun create(command: EvaluationListCommand.Create) {
        val targetRubricId = rubricId.value ?: return
        if (!isCreating.compareAndSet(expect = false, update = true)) return
        scope.launch {
            val createdId = withContext(NonCancellable) {
                upsertEvaluation(Evaluation(id = "", rubricId = targetRubricId, name = command.name.trim(), classId = command.classId))
            }.getOrElse { null }
            if (createdId != null) {
                events.send(EvaluationListUIEvent.Created(createdId, firstStudentId = firstStudentIdOf(createdId)))
            } else {
                launchCreateFailedSnackbar()
            }
            isCreating.value = false
        }
    }

    /**
     * The write fills the roster from the class, so it is read back; bounded, so the form can never hang on it. First in
     * the order grading uses (no grades yet, and nobody has left).
     */
    private suspend fun firstStudentIdOf(evaluationId: String): String? = withTimeoutOrNull(ROSTER_TIMEOUT_MILLIS) {
        getEvaluation(evaluationId).filterNotNull().first()
    }?.let { RosterOrder.of(it.students, gradedStudentIds = null) }?.firstOrNull()?.student?.id

    /** UNDISPATCHED: the use case hands the message to its app-lived scope before this call returns. */
    private fun launchCreateFailedSnackbar() {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            showSnackbar(
                message = Res.string.rubric_evaluation_create_failed,
                actionLabel = null,
                duration = ShowSnackbarUseCase.SnackbarDuration.Short,
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val ROSTER_TIMEOUT_MILLIS = 5_000L
    }
}
