package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.ui.tooling.preview.PreviewParameterProvider

/** Default, selected main, selected sub and all-zero weights for the sheet and dialog previews. */
internal class GradeSharePreviewStateProvider : PreviewParameterProvider<GradeSharePreviewState> {
    override val values: Sequence<GradeSharePreviewState> = sequenceOf(
        GradeSharePreviewState(breakdown = GradeSharePreviewData.oralExam, selection = GradeShareSelection.None),
        GradeSharePreviewState(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, "grammar"),
        ),
        GradeSharePreviewState(
            breakdown = GradeSharePreviewData.oralExam,
            selection = GradeShareSelection.resolve(GradeSharePreviewData.oralExam, "range"),
        ),
        GradeSharePreviewState(breakdown = GradeSharePreviewData.allZero, selection = GradeShareSelection.None),
    )
}
