package de.felixlf.gradingscale2.entities.features.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.network.ExampleRubricApi
import de.felixlf.gradingscale2.entities.uimodel.UIModelWithEvents
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleRubricUseCase
import de.felixlf.gradingscale2.entities.util.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The example rubrics on the server: read one before importing it, then get an own copy. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ExampleRubricsUIModel(
    override val scope: CoroutineScope,
    private val api: ExampleRubricApi,
    private val appLanguage: AppLanguage,
    private val importExampleRubric: ImportExampleRubricUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    private val getLastSelectedGradeScaleId: GetLastSelectedGradeScaleIdUseCase,
) : UIModelWithEvents<ExampleRubricsUIState, ExampleRubricsCommand, ExampleRubricsEvent> {
    private val attempt = MutableStateFlow(0)
    private val opened = MutableStateFlow<ExampleRubric?>(null)
    private val importState = MutableStateFlow<ExampleImportState>(ExampleImportState.Idle)

    override val events: Channel<ExampleRubricsEvent> = Channel(Channel.BUFFERED)

    /** The same scale as the wizard starts with. */
    private val scale: Flow<ExampleScaleState> =
        combine(getAllGradeScales(), flow { emit(getLastSelectedGradeScaleId()) }) { scales, lastSelectedId ->
            (scales.find { it.id == lastSelectedId } ?: scales.firstOrNull()).toState()
        }.onStart { emit(ExampleScaleState.Loading) }

    // Lazily: a stop while the app is in the background would ask the server again, and show an error if it is offline.
    override val uiState: StateFlow<ExampleRubricsUIState> =
        combine(attempt.flatMapLatest { examples() }, opened, scale, importState, ExampleRubricsUIState::of)
            .stateIn(scope, SharingStarted.Lazily, ExampleRubricsUIState())

    override fun sendCommand(command: ExampleRubricsCommand) {
        when (command) {
            ExampleRubricsCommand.Retry -> attempt.update { it + 1 }
            is ExampleRubricsCommand.Open -> open(command.example)
            ExampleRubricsCommand.Import -> uiState.value.preview?.let(::import)
            ExampleRubricsCommand.Close -> opened.value = null
        }
    }

    private fun examples(): Flow<ExampleListState> = flow {
        emit(ExampleListState.Loading)
        emit(
            api.rubrics(appLanguage()).fold(
                ifLeft = { ExampleListState.Failed },
                ifRight = { if (it.isEmpty()) ExampleListState.Empty else ExampleListState.Loaded(it) },
            ),
        )
    }

    private fun GradeScale?.toState(): ExampleScaleState =
        if (this == null) ExampleScaleState.Missing else ExampleScaleState.Chosen(id, gradeScaleName)

    private fun open(example: ExampleRubric) {
        importState.update { if (it is ExampleImportState.Failed) ExampleImportState.Idle else it }
        opened.value = example
    }

    /** One at a time, so that a double tap does not make two copies. [shown] can be a moment older than [opened]. */
    private fun import(shown: ExamplePreviewState) {
        val example = shown.example
        val chosen = shown.scale as? ExampleScaleState.Chosen ?: return
        if (opened.value != example || importState.value == ExampleImportState.Running) return
        importState.value = ExampleImportState.Running
        scope.launch {
            importExampleRubric(example, chosen.id).fold(
                ifLeft = { importState.value = ExampleImportState.Failed(example, it) },
                ifRight = { rubricId ->
                    importState.value = ExampleImportState.Idle
                    showCopy(example, rubricId)
                },
            )
        }
    }

    /** Closed meanwhile: the copy is stored, but the app must not jump away from where the teacher went. */
    private suspend fun showCopy(example: ExampleRubric, rubricId: String) {
        if (!opened.compareAndSet(example, null)) return
        events.send(ExampleRubricsEvent.Imported(rubricId))
    }
}
