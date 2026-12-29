package de.felixlf.gradingscale2.entities.features.rubric.weights

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates the isolated Weights Editor draft session, per-criterion 1.5 s numeric debounce
 * timers, and buffered one-off [WeightsEditorUIEvent] impulses.
 */
internal class WeightsEditorUIModelImpl(
    override val scope: CoroutineScope,
) : WeightsEditorUIModel {
    override val events: Channel<WeightsEditorUIEvent> = Channel(Channel.BUFFERED)

    private val draftFlow = MutableStateFlow(WeightsEditorDraftState.Empty)
    private val debounceJobs = mutableMapOf<String, Job>()

    override val uiState: StateFlow<WeightsEditorUIState> = draftFlow
        .map(WeightsEditorReducer::toUIState)
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = WeightsEditorReducer.toUIState(WeightsEditorDraftState.Empty),
        )

    override fun sendCommand(command: WeightsEditorCommand) {
        when (command) {
            is WeightsEditorCommand.Open -> handleOpen(command)

            is WeightsEditorCommand.FocusCriterion -> {
                draftFlow.update { current ->
                    WeightsEditorReducer.focusCriterion(current, command.index)
                }
            }

            is WeightsEditorCommand.DragBoundary -> {
                cancelAllDebounceJobs()
                draftFlow.update { current ->
                    WeightsEditorReducer.applyBoundaryDrag(
                        draft = current,
                        leftIndex = command.leftIndex,
                        newLeftFraction = command.newLeftFraction,
                    )
                }
            }

            is WeightsEditorCommand.SetSliderPercent -> {
                cancelAllDebounceJobs()
                draftFlow.update { current ->
                    WeightsEditorReducer.applyWeightPercent(
                        draft = current,
                        index = command.index,
                        percent = command.percent,
                    )
                }
            }

            is WeightsEditorCommand.ChangeFieldText -> handleChangeFieldText(command.index, command.text)

            is WeightsEditorCommand.CommitField -> handleCommitField(command.index)

            is WeightsEditorCommand.ToggleLock -> {
                cancelAllDebounceJobs()
                draftFlow.update { current ->
                    WeightsEditorReducer.toggleLock(current, command.index)
                }
            }

            WeightsEditorCommand.SplitEvenly -> {
                cancelAllDebounceJobs()
                draftFlow.update { current ->
                    WeightsEditorReducer.splitEvenly(current)
                }
            }

            WeightsEditorCommand.Apply -> handleApply()

            WeightsEditorCommand.Cancel -> {
                cancelAllDebounceJobs()
                events.trySend(WeightsEditorUIEvent.Dismiss)
            }
        }
    }

    private fun handleOpen(command: WeightsEditorCommand.Open) {
        val moved = WeightsEditorReducer.moveTo(draftFlow.value, command.criteria, command.request, command.inUseWarning)
        if (moved != null) {
            draftFlow.value = moved
            return
        }
        cancelAllDebounceJobs()
        draftFlow.value = WeightsEditorReducer.createInitialDraft(command.criteria, command.request, command.inUseWarning)
    }

    private fun handleChangeFieldText(
        index: Int,
        text: String,
    ) {
        val currentDraft = draftFlow.value
        val criterionId = WeightsEditorReducer.criterionIdAt(currentDraft, index) ?: return
        if (!WeightsEditorReducer.canEditAt(currentDraft, index)) return

        draftFlow.update { draft ->
            WeightsEditorReducer.evaluateFieldInput(draft, index, text)
        }
        restartDebounceTimer(criterionId)
    }

    private fun handleCommitField(index: Int) {
        val criterionId = WeightsEditorReducer.criterionIdAt(draftFlow.value, index) ?: return
        debounceJobs.remove(criterionId)?.cancel()
        draftFlow.update { draft ->
            WeightsEditorReducer.resolveFieldCommitById(draft, criterionId)
        }
    }

    private fun handleApply() {
        cancelAllDebounceJobs()
        when (val result = WeightsEditorReducer.resolveForApply(draftFlow.value)) {
            is WeightsEditorApplyResult.Applied -> {
                draftFlow.value = result.updatedDraft
                events.trySend(WeightsEditorUIEvent.ApplyCriteria(result.updatedCriteria))
            }

            is WeightsEditorApplyResult.RevertedInvalid -> {
                draftFlow.value = result.updatedDraft
            }
        }
    }

    private fun restartDebounceTimer(criterionId: String) {
        debounceJobs.remove(criterionId)?.cancel()
        if (!scope.isActive) return
        // UNDISPATCHED registers delay(1_500L) synchronously at the exact call timestamp.
        debounceJobs[criterionId] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            delay(FIELD_DEBOUNCE_MILLIS)
            debounceJobs.remove(criterionId)
            draftFlow.update { current ->
                WeightsEditorReducer.resolveFieldCommitById(current, criterionId)
            }
        }
    }

    private fun cancelAllDebounceJobs() {
        debounceJobs.values.forEach { it.cancel() }
        debounceJobs.clear()
    }

    private companion object {
        const val FIELD_DEBOUNCE_MILLIS = 1_500L
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
