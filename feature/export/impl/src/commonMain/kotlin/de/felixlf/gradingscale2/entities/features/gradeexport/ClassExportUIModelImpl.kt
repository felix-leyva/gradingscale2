package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.exportFileName
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class ClassExportUIModelImpl(
    override val scope: CoroutineScope,
    private val getClass: GetClassUseCase,
    private val getEvaluationGrades: GetEvaluationGradesUseCase,
    private val getResultRounding: GetResultRoundingUseCase,
    private val delivery: TableDelivery,
) : ClassExportUIModel {
    private val state = MutableStateFlow(ClassExportUIState())
    private var observing: Job? = null
    private var reading: Job? = null

    /** What the second step hands over: read when it opens, so it is what is stored then. */
    private var grades: ImmutableList<EvaluationGrades>? = null

    override val uiState: StateFlow<ClassExportUIState> = state.asStateFlow()
    override val events: Channel<ExportWindowEvent> = Channel(Channel.BUFFERED)

    override fun sendCommand(command: ClassExportCommand) {
        when (command) {
            is ClassExportCommand.Load -> observe(command.classId)
            is ClassExportCommand.Toggle -> select { if (it.evaluationId == command.evaluationId) !it.isSelected else it.isSelected }
            ClassExportCommand.SelectAll -> select { true }
            ClassExportCommand.DeselectAll -> select { false }
            ClassExportCommand.Continue -> readGrades()
            ClassExportCommand.Back -> backToChoice()
            is ClassExportCommand.Save -> deliver(command.texts) { table ->
                val fileName = exportFileName(state.value.className, command.texts.grades, fallback = command.texts.grades)
                delivery.save(table, fileName)
            }
            is ClassExportCommand.Copy -> deliver(command.texts) { table -> delivery.copy(table, command.decimalSeparator) }
        }
    }

    private fun observe(classId: String) {
        if (observing != null) return
        observing = scope.launch { getClass(classId).collect(::show) }
    }

    private fun show(details: ClassDetails?) {
        if (details == null) {
            events.trySend(ExportWindowEvent.Close)
            return
        }
        state.update { current ->
            val unticked = current.evaluations.filterNot { it.isSelected }.map { it.evaluationId }.toSet()
            current.copy(
                className = details.schoolClass.name,
                evaluations = classExportItems(details.evaluations, unticked),
                isLoading = false,
            )
        }
    }

    private fun select(isSelected: (ClassExportItem) -> Boolean) = state.update { current ->
        current.copy(evaluations = current.evaluations.map { it.copy(isSelected = isSelected(it)) }.toImmutableList())
    }

    private fun readGrades() {
        val current = state.value
        if (!current.canContinue || reading?.isActive == true) return
        grades = null
        state.update { it.copy(step = ClassExportStep.Deliver, hasGrades = false, hasReadFailed = false, error = null) }
        reading = scope.launch {
            val chosen = current.evaluations.filter { it.isSelected }.map { it.evaluationId }.toImmutableList()
            grades = getEvaluationGrades(chosen).getOrNull()
            state.update { it.copy(hasGrades = grades != null, hasReadFailed = grades == null) }
        }
    }

    private fun backToChoice() {
        if (state.value.isBusy) return
        reading?.cancel()
        state.update { it.copy(step = ClassExportStep.ChooseEvaluations, hasGrades = false, hasReadFailed = false, error = null) }
    }

    private fun deliver(texts: TableTexts, send: suspend (SheetTable) -> TableExportOutcome) {
        val chosen = grades?.takeIf { state.value.canDeliver } ?: return
        state.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            val outcome = send(ClassTable.of(chosen, texts, getResultRounding().first()))
            state.update { it.copy(isBusy = false, error = (outcome as? TableExportOutcome.Failed)?.error) }
            if (outcome == TableExportOutcome.Delivered) events.trySend(ExportWindowEvent.Close)
        }
    }
}
