package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.moderation_report_person
import de.felixlf.gradingscale2.core.ui.resources.report_person_about
import de.felixlf.gradingscale2.core.ui.resources.report_person_about_unnamed
import de.felixlf.gradingscale2.entities.features.sharing.ReportCommand
import de.felixlf.gradingscale2.entities.features.sharing.ReportSubject
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIState
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

/** The report of who shared an item (#298, screens 04 and 14). */
@Composable
internal fun PersonReportContent(
    uiState: ReportUIState,
    target: ModerationTarget,
    layout: AdaptiveLayout,
    onCommand: (ReportCommand) -> Unit = {},
    onClose: () -> Unit = {},
) {
    ShareColumn(title = stringResource(Res.string.moderation_report_person), titleModifier = Modifier.screenReaderTitle()) {
        Text(
            text = target.sharedBy
                ?.let { stringResource(Res.string.report_person_about, it, target.name) }
                ?: stringResource(Res.string.report_person_about_unnamed, target.name),
            style = MaterialTheme.typography.bodyMedium,
        )
        ReportForm(uiState, ReportSubject.Person(target.id, target.by), layout, onCommand, onClose)
    }
}

@Preview(widthDp = 390)
@Composable
private fun PersonReportPreview() = AppTheme(darkTheme = false) {
    Surface { PersonReportContent(ReportUIState(ReportReason.Person), ModerationPreviewData.rubric, AdaptiveLayout.Phone) }
}

@Preview(widthDp = 440)
@Composable
private fun PersonReportUnnamedPreview() = AppTheme(darkTheme = true) {
    Surface { PersonReportContent(ReportUIState(), ModerationPreviewData.unnamedScale, AdaptiveLayout.Desktop) }
}
