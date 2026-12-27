package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_cancel
import de.felixlf.gradingscale2.core.ui.resources.data_export_download_started_before
import de.felixlf.gradingscale2.core.ui.resources.data_export_failed_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_handed_over_before
import de.felixlf.gradingscale2.core.ui.resources.data_export_no_permission
import de.felixlf.gradingscale2.core.ui.resources.data_export_no_permission_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_no_space
import de.felixlf.gradingscale2.core.ui.resources.data_export_no_space_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_not_read_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_older_incomplete
import de.felixlf.gradingscale2.core.ui.resources.data_export_other_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_retry
import de.felixlf.gradingscale2.core.ui.resources.data_export_saved_before
import de.felixlf.gradingscale2.core.ui.resources.data_export_unchanged
import de.felixlf.gradingscale2.entities.features.dataexport.ExportFailure
import de.felixlf.gradingscale2.entities.features.dataexport.ExportStep
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Why the export stopped, which files are missing and which are there. */
@Composable
internal fun ExportFailedStep(
    step: ExportStep.Failed,
    layout: AdaptiveLayout,
    isBusy: Boolean = false,
    onRetry: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    ExportColumn(title = stringResource(Res.string.data_export_failed_title)) {
        ExportNoticeCard(
            title = stringResource(titleOf(step.reason)),
            text = stringResource(textOf(step.reason)),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
        NotSavedLines(step.notSaved)
        if (step.isOlderFileIncomplete) {
            Text(text = stringResource(Res.string.data_export_older_incomplete), style = MaterialTheme.typography.bodyMedium)
        }
        if (step.saved.files.isNotEmpty()) {
            Text(
                text = stringResource(beforeTextOf(step.saved.place), step.saved.files.joinToString { it.name }),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        ExportStepButtons(
            layout = layout,
            primaryText = stringResource(Res.string.data_export_retry),
            onPrimary = onRetry,
            isBusy = isBusy,
            secondaryText = stringResource(Res.string.data_export_cancel),
            onSecondary = onCancel,
        )
    }
}

private fun titleOf(reason: ExportFailure): StringResource = when (reason) {
    ExportFailure.ReadFailed -> Res.string.data_export_not_read_title
    ExportFailure.NoSpace -> Res.string.data_export_no_space_title
    ExportFailure.NoPermission -> Res.string.data_export_no_permission_title
    ExportFailure.Other -> Res.string.data_export_other_title
}

private fun textOf(reason: ExportFailure): StringResource = when (reason) {
    ExportFailure.ReadFailed, ExportFailure.Other -> Res.string.data_export_unchanged
    ExportFailure.NoSpace -> Res.string.data_export_no_space
    ExportFailure.NoPermission -> Res.string.data_export_no_permission
}

/** As on the saved step: only a place the teacher chose is known to hold the files. */
private fun beforeTextOf(place: SavedPlace): StringResource = when (place) {
    SavedPlace.Chosen, is SavedPlace.Folder -> Res.string.data_export_saved_before
    SavedPlace.Downloads -> Res.string.data_export_download_started_before
    SavedPlace.Shared -> Res.string.data_export_handed_over_before
}

@Preview(widthDp = 390)
@Composable
private fun ExportFailedStepPreview() = AppTheme(darkTheme = false) {
    Surface { ExportFailedStep(ExportPreviewData.failed(ExportFailure.NoSpace), AdaptiveLayout.Phone) }
}

@Preview(widthDp = 390)
@Composable
private fun ExportFailedStepAfterOneFileDarkPreview() = AppTheme(darkTheme = true) {
    Surface { ExportFailedStep(ExportPreviewData.failedAfterOne, AdaptiveLayout.Phone) }
}

@Preview(widthDp = 390)
@Composable
private fun ExportFailedStepBrowserPreview() = AppTheme(darkTheme = false) {
    Surface { ExportFailedStep(ExportPreviewData.failedAfterOne(SavedPlace.Downloads), AdaptiveLayout.Phone) }
}

@Preview(widthDp = 390)
@Composable
private fun ExportFailedStepSharedPreview() = AppTheme(darkTheme = false) {
    Surface { ExportFailedStep(ExportPreviewData.failedAfterOne(SavedPlace.Shared), AdaptiveLayout.Phone) }
}
