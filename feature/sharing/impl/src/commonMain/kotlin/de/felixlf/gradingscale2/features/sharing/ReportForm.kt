package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import de.felixlf.gradingscale2.core.ui.resources.share_cancel
import de.felixlf.gradingscale2.entities.features.sharing.ReportCommand
import de.felixlf.gradingscale2.entities.features.sharing.ReportSubject
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIState
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.sharing.SharingContactLine
import org.jetbrains.compose.resources.stringResource

/** The three reasons, always in the same order, the contact, the way to report by email and "Send report" for either [subject]. */
@Composable
internal fun ReportForm(
    uiState: ReportUIState,
    subject: ReportSubject,
    layout: AdaptiveLayout,
    onCommand: (ReportCommand) -> Unit,
    onClose: () -> Unit,
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReportReason.entries.forEach { reason ->
            ReportReasonRow(
                reason = reason,
                isSelected = uiState.reason == reason,
                enabled = !uiState.isSending,
                isAboutPerson = subject is ReportSubject.Person,
                onSelect = { onCommand(ReportCommand.Select(reason)) },
            )
        }
    }
    SharingContactLine()
    SharingTermsLink(SharingTermsPart.Report)
    uiState.error?.let {
        Text(
            text = reportErrorOf(it),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    WindowButtons(layout = layout, dismissText = stringResource(Res.string.share_cancel), onDismiss = onClose) { modifier ->
        SendButton(uiState = uiState, onClick = { onCommand(ReportCommand.Send(subject)) }, modifier = modifier)
    }
}

@Composable
private fun SendButton(uiState: ReportUIState, onClick: () -> Unit, modifier: Modifier) {
    Button(onClick = onClick, enabled = uiState.canSend, modifier = modifier) {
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

@Preview(widthDp = 390)
@Composable
private fun ReportFormPreview() = AppTheme(darkTheme = false) {
    Surface {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ReportForm(
                uiState = ReportUIState(reason = ReportReason.Other),
                subject = ReportSubject.Item(MySharedPreviewData.waiting.id),
                layout = AdaptiveLayout.Phone,
                onCommand = {},
                onClose = {},
            )
        }
    }
}
