package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.ui.tooling.preview.PreviewParameterProvider

internal class WeightsEditorPreviewStateProvider : PreviewParameterProvider<WeightsEditorPreviewState> {
    override val values: Sequence<WeightsEditorPreviewState> = sequenceOf(
        WeightsEditorPreviewState(WeightsEditorPreviewData.defaultMain),
        WeightsEditorPreviewState(WeightsEditorPreviewData.lockedWithError),
        WeightsEditorPreviewState(WeightsEditorPreviewData.revertedWithInUseWarning),
        WeightsEditorPreviewState(WeightsEditorPreviewData.singleUnlocked),
    )
}
