package de.felixlf.gradingscale2.features.rubric.components.weights

import kotlinx.collections.immutable.ImmutableList

/**
 * One-shot impulses collected inside `WeightsEditorOverlay` via `repeatOnLifecycle` on
 * `Dispatchers.Main.immediate`. Close and apply signals never live as flags in `UIState`.
 */
internal sealed interface WeightsEditorUIEvent {
    data class Applied(
        val weights: ImmutableList<Double>,
    ) : WeightsEditorUIEvent

    data object Dismissed : WeightsEditorUIEvent
}
