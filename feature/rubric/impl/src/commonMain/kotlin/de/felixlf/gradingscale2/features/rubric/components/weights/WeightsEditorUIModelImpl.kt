package de.felixlf.gradingscale2.features.rubric.components.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pure-Kotlin weights editor presentation engine (zero Molecule). Owns uncommitted weights, locks,
 * field drafts, and per-field 1.5 s debounce timers in [scope].
 */
internal class WeightsEditorUIModelImpl(
    private val scope: CoroutineScope,
    private val editorScope: WeightsEditorScope,
    private val siblings: ImmutableList<Criterion>,
    initialFocusedIndex: Int,
    private val inUseWarning: String? = null,
) : WeightsEditorUIModel {
    private val initialInput = WeightsEditorInputState(
        weights = siblings.map { criterion -> criterion.weight }.toImmutableList(),
        locks = List(siblings.size) { false }.toImmutableList(),
        focusedIndex = if (siblings.isEmpty()) 0 else initialFocusedIndex.coerceIn(0, siblings.lastIndex),
        drafts = persistentMapOf(),
    )

    private val inputState = MutableStateFlow(initialInput)
    private val debounceJobs = mutableMapOf<Int, Job>()

    private val _events = Channel<WeightsEditorUIEvent>(Channel.BUFFERED)
    override val events: Flow<WeightsEditorUIEvent> = _events.receiveAsFlow()

    override val uiState: StateFlow<WeightsEditorUIState> = inputState
        .map { input -> WeightsEditorStateMapper.toUiState(editorScope, siblings, inUseWarning, input) }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = WeightsEditorStateMapper.toUiState(editorScope, siblings, inUseWarning, initialInput),
        )

    override fun sendCommand(command: WeightsEditorCommand) {
        when (command) {
            is WeightsEditorCommand.FocusCriterion -> focusCriterion(command.index)
            is WeightsEditorCommand.DragHandle -> dragHandle(command.handle, command.targetFraction)
            is WeightsEditorCommand.ChangeSlider -> changeSlider(command.index, command.weight)
            is WeightsEditorCommand.ChangeFieldText -> changeFieldText(command.index, command.text)
            is WeightsEditorCommand.SubmitField -> commitFieldImmediately(command.index)
            is WeightsEditorCommand.BlurField -> commitFieldImmediately(command.index)
            is WeightsEditorCommand.ToggleLock -> toggleLock(command.index)
            WeightsEditorCommand.SplitEvenly -> splitEvenly()
            WeightsEditorCommand.Cancel -> cancel()
            WeightsEditorCommand.Apply -> apply()
        }
    }

    private fun focusCriterion(index: Int) {
        inputState.update { input -> if (index in input.weights.indices) input.copy(focusedIndex = index) else input }
    }

    private fun dragHandle(
        handle: WeightsDonutHandle,
        targetFraction: Double,
    ) {
        val current = inputState.value
        val validIndices = handle.leftIndex in current.weights.indices && handle.rightIndex in current.weights.indices
        if (!validIndices || current.locks[handle.leftIndex] || current.locks[handle.rightIndex]) return
        cancelAllDebounceJobs()
        val updatedWeights = WeightsDonutHitTester.rebalanceFromAngle(current.weights, current.locks, handle, targetFraction)
        inputState.value = current.copy(weights = updatedWeights, focusedIndex = handle.leftIndex, drafts = persistentMapOf())
    }

    private fun changeSlider(
        index: Int,
        weight: Double,
    ) {
        val current = inputState.value
        if (index !in current.weights.indices || !WeightMath.canChange(current.locks, index)) return
        cancelAllDebounceJobs()
        val updatedWeights = WeightMath.rebalance(current.weights, current.locks, index, weight).toImmutableList()
        inputState.value = current.copy(weights = updatedWeights, focusedIndex = index, drafts = persistentMapOf())
    }

    private fun changeFieldText(
        index: Int,
        text: String,
    ) {
        val current = inputState.value
        if (index !in current.weights.indices || !WeightMath.canChange(current.locks, index)) return
        debounceJobs.remove(index)?.cancel()
        val draft = WeightsEditorDraftResolver.buildDraft(current, index, text)
        inputState.value = current.copy(focusedIndex = index, drafts = current.drafts.toPersistentMap().putting(index, draft))
        debounceJobs[index] = scope.launch {
            delay(WeightsEditorPercentMath.FIELD_DEBOUNCE_MILLIS)
            debounceJobs.remove(index)
            inputState.update { state -> WeightsEditorDraftResolver.commitDraft(state, index) }
        }
    }

    private fun commitFieldImmediately(index: Int) {
        debounceJobs.remove(index)?.cancel()
        inputState.update { state -> WeightsEditorDraftResolver.commitDraft(state, index) }
    }

    private fun toggleLock(index: Int) {
        val current = inputState.value
        if (index !in current.locks.indices) return
        cancelAllDebounceJobs()
        val updatedLocks = current.locks.toPersistentList().replacingAt(index, !current.locks[index])
        inputState.value = current.copy(locks = updatedLocks, focusedIndex = index, drafts = persistentMapOf())
    }

    private fun splitEvenly() {
        val current = inputState.value
        if (current.weights.size < 2 || current.locks.count { locked -> !locked } < 2) return
        cancelAllDebounceJobs()
        val updatedWeights = WeightMath.splitEvenly(current.weights, current.locks).toImmutableList()
        inputState.value = current.copy(weights = updatedWeights, drafts = persistentMapOf())
    }

    private fun cancel() {
        cancelAllDebounceJobs()
        _events.trySend(WeightsEditorUIEvent.Dismissed)
    }

    private fun apply() {
        cancelAllDebounceJobs()
        val current = inputState.value
        val committedWeights = WeightsEditorDraftResolver.flushValidDrafts(current)
        if (committedWeights.isEmpty() || !WeightMath.sumsToTotal(committedWeights)) return
        inputState.value = current.copy(weights = committedWeights, drafts = persistentMapOf())
        _events.trySend(WeightsEditorUIEvent.Applied(committedWeights))
    }

    private fun cancelAllDebounceJobs() {
        debounceJobs.values.forEach { job -> job.cancel() }
        debounceJobs.clear()
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
