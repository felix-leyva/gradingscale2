package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.exportFileName
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class EvaluationExportUIModelImpl(
    override val scope: CoroutineScope,
    private val getEvaluationGrades: GetEvaluationGradesUseCase,
    private val getResultRounding: GetResultRoundingUseCase,
    private val delivery: TableDelivery,
) : EvaluationExportUIModel {
    private val state = MutableStateFlow(EvaluationExportUIState())
    private var reading: Job? = null
    private var observing: Job? = null

    override val uiState: StateFlow<EvaluationExportUIState> = state.asStateFlow()
    override val events: Channel<ExportWindowEvent> = Channel(Channel.BUFFERED)

    override fun sendCommand(command: EvaluationExportCommand) {
        when (command) {
            is EvaluationExportCommand.Load -> load(command.evaluationId)
            EvaluationExportCommand.ToggleCriteria -> state.update { it.copy(showsCriteria = !it.showsCriteria) }
            is EvaluationExportCommand.Save -> deliver(command.texts) { grades, table ->
                val fileName = exportFileName(grades.evaluationName, grades.className, fallback = command.texts.grades)
                delivery.save(table, fileName)
            }
            is EvaluationExportCommand.Copy -> deliver(command.texts) { _, table -> delivery.copy(table, command.decimalSeparator) }
        }
    }

    private fun load(evaluationId: String) {
        if (state.value.grades != null || reading?.isActive == true) return
        observeRounding()
        state.update { it.copy(hasReadFailed = false) }
        reading = scope.launch {
            val grades = getEvaluationGrades(persistentListOf(evaluationId)).getOrNull()?.firstOrNull()
            state.update { it.copy(grades = grades, hasReadFailed = grades == null) }
        }
    }

    /** Started before the grades are read, so that the preview does not show them with other decimals first. */
    private fun observeRounding() {
        if (observing != null) return
        observing = scope.launch { getResultRounding().collect { rounding -> state.update { it.copy(rounding = rounding) } } }
    }

    private fun deliver(texts: TableTexts, send: suspend (EvaluationGrades, SheetTable) -> TableExportOutcome) {
        val current = state.value
        val grades = current.grades?.takeIf { current.canDeliver } ?: return
        state.update { it.copy(isBusy = true, error = null) }
        scope.launch {
            val outcome = send(grades, EvaluationTable.of(grades, current.showsCriteria, texts, current.rounding))
            state.update { it.copy(isBusy = false, error = (outcome as? TableExportOutcome.Failed)?.error) }
            if (outcome == TableExportOutcome.Delivered) events.trySend(ExportWindowEvent.Close)
        }
    }
}
