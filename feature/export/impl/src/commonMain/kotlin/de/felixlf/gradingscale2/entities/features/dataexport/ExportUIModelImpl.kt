package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.usecases.GetExportSummaryUseCase
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

internal class ExportUIModelImpl(
    override val scope: CoroutineScope,
    private val getSummary: GetExportSummaryUseCase,
    private val attempt: ExportAttempt,
    private val saver: ExportFileSaver,
) : ExportUIModel {
    private val state = MutableStateFlow(ExportUIState())

    /** Kept once read: the dialogs of the system hide the window, and coming back must not read everything again. */
    private val summary: Flow<ExportSummary?> = flow { emit(getSummary().getOrNull()) }.stateIn(scope, SharingStarted.Lazily, null)

    override val uiState: StateFlow<ExportUIState> = combine(state, summary) { state, summary -> state.copy(summary = summary) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ExportUIState())

    override fun sendCommand(command: ExportCommand) {
        when (command) {
            is ExportCommand.Toggle -> state.update { it.toggled(command.kind) }
            is ExportCommand.Export -> export(command)
            ExportCommand.ShowInFolder -> showInFolder()
        }
    }

    private fun ExportUIState.toggled(kind: ExportKind): ExportUIState = when {
        isBusy || step != ExportStep.Form -> this
        kind in selected -> copy(selected = (selected - kind).toImmutableSet())
        else -> copy(selected = (selected + kind).toImmutableSet())
    }

    private fun export(command: ExportCommand.Export) {
        val before = state.value
        if (!before.canExport) return
        val earlier = (before.step as? ExportStep.Failed)?.saved ?: SavedFiles()
        state.value = before.copy(isBusy = true)
        scope.launch {
            val step = attempt(before.selected, earlier, command)
            state.update { it.copy(step = step, isBusy = false) }
        }
    }

    private fun showInFolder() {
        val folder = (state.value.step as? ExportStep.Saved)?.saved?.place as? SavedPlace.Folder ?: return
        scope.launch { saver.showInFolder(folder) }
    }
}
