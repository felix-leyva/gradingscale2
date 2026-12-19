package de.felixlf.gradingscale2.features.rubric.components.weights

/**
 * Inbound user intents processed by `WeightsEditorUIModel`.
 */
internal sealed interface WeightsEditorCommand {
    data class FocusCriterion(
        val index: Int,
    ) : WeightsEditorCommand

    data class DragHandle(
        val handle: WeightsDonutHandle,
        val targetFraction: Double,
    ) : WeightsEditorCommand

    data class ChangeSlider(
        val index: Int,
        val weight: Double,
    ) : WeightsEditorCommand

    data class ChangeFieldText(
        val index: Int,
        val text: String,
    ) : WeightsEditorCommand

    data class SubmitField(
        val index: Int,
    ) : WeightsEditorCommand

    data class BlurField(
        val index: Int,
    ) : WeightsEditorCommand

    data class ToggleLock(
        val index: Int,
    ) : WeightsEditorCommand

    data object SplitEvenly : WeightsEditorCommand

    data object Cancel : WeightsEditorCommand

    data object Apply : WeightsEditorCommand
}
