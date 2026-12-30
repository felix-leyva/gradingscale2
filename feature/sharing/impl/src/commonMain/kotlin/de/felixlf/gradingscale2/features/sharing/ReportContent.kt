package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_title_rubric
import de.felixlf.gradingscale2.core.ui.resources.report_title_scale
import de.felixlf.gradingscale2.entities.features.sharing.ReportCommand
import de.felixlf.gradingscale2.entities.features.sharing.ReportSubject
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIState
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/** The report of an item (board 31), whose buttons are stacked in the dialog too. */
@Composable
internal fun ReportContent(
    uiState: ReportUIState,
    id: ShareId,
    type: SharedType,
    onCommand: (ReportCommand) -> Unit = {},
    onClose: () -> Unit = {},
) {
    val title = if (type == SharedType.Rubrics) Res.string.report_title_rubric else Res.string.report_title_scale
    ShareColumn(title = stringResource(title)) {
        ReportForm(uiState, ReportSubject.Item(id), AdaptiveLayout.Phone, onCommand, onClose)
    }
}

private val previewId get() = MySharedPreviewData.waiting.id

@Preview(widthDp = 390)
@Composable
private fun ReportPreview() = AppTheme(darkTheme = false) {
    Surface { ReportContent(ReportUIState(reason = ReportReason.Person), previewId, SharedType.Rubrics) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ReportFailedPreview() = AppTheme(darkTheme = true) {
    Surface {
        ReportContent(
            ReportUIState(reason = ReportReason.Other, error = SharingError.Unreachable),
            previewId,
            SharedType.GradeScales,
        )
    }
}
