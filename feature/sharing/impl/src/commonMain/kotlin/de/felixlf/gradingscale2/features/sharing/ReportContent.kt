package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_send
import de.felixlf.gradingscale2.core.ui.resources.report_sending
import de.felixlf.gradingscale2.core.ui.resources.report_title_rubric
import de.felixlf.gradingscale2.core.ui.resources.report_title_scale
import de.felixlf.gradingscale2.core.ui.resources.share_cancel
import de.felixlf.gradingscale2.entities.features.sharing.ReportCommand
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIState
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.sharing.SharingContactLine
import org.jetbrains.compose.resources.stringResource

/** Three reasons, the contact and "Send report" (board 31). */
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
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportReason.entries.forEach { reason ->
                ReportReasonRow(
                    reason = reason,
                    isSelected = uiState.reason == reason,
                    enabled = !uiState.isSending,
                    onSelect = { onCommand(ReportCommand.Select(reason)) },
                )
            }
        }
        SharingContactLine()
        uiState.error?.let {
            Text(
                text = reportErrorOf(it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SendButton(uiState = uiState, onClick = { onCommand(ReportCommand.Send(id)) })
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.share_cancel))
        }
    }
}

@Composable
private fun SendButton(uiState: ReportUIState, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = uiState.canSend, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        if (uiState.isSending) {
            val sending = stringResource(Res.string.report_sending)
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp).semantics { contentDescription = sending },
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = stringResource(Res.string.report_send), textAlign = TextAlign.Center)
        }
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
