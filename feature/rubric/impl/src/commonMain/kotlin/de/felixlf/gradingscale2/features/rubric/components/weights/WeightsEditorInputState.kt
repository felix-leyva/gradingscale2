package de.felixlf.gradingscale2.features.rubric.components.weights

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * Backing `MutableStateFlow` source of truth inside `WeightsEditorUIModelImpl`.
 * `sendCommand(...)` reads this backing flow directly (never `uiState.value`) so mutations remain
 * exact regardless of `SharingStarted.WhileSubscribed(5_000)` subscription timing.
 */
internal data class WeightsEditorInputState(
    val weights: ImmutableList<Double>,
    val locks: ImmutableList<Boolean>,
    val focusedIndex: Int,
    val drafts: ImmutableMap<Int, WeightsEditorFieldDraft>,
)
