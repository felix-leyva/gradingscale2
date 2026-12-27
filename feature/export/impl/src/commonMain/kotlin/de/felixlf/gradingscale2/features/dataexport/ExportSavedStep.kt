package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_done
import de.felixlf.gradingscale2.core.ui.resources.data_export_downloading
import de.felixlf.gradingscale2.core.ui.resources.data_export_downloading_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_saved
import de.felixlf.gradingscale2.core.ui.resources.data_export_saved_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_shared
import de.felixlf.gradingscale2.core.ui.resources.data_export_shared_title
import de.felixlf.gradingscale2.core.ui.resources.data_export_show_in_folder
import de.felixlf.gradingscale2.entities.features.dataexport.ExportStep
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Names the files, and says no more about where they are than the platform told. */
@Composable
internal fun ExportSavedStep(
    step: ExportStep.Saved,
    layout: AdaptiveLayout,
    onShowInFolder: () -> Unit = {},
    onDone: () -> Unit = {},
) {
    ExportColumn(title = stringResource(titleOf(step.saved.place)), icon = Icons.Rounded.Check) {
        step.saved.files.forEach { SavedFileCard(it) }
        NotSavedLines(step.notSaved)
        Text(
            text = stringResource(textOf(step.saved.place)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExportStepButtons(
            layout = layout,
            primaryText = stringResource(Res.string.data_export_done),
            onPrimary = onDone,
            secondaryText = stringResource(Res.string.data_export_show_in_folder).takeIf { step.saved.place is SavedPlace.Folder },
            onSecondary = onShowInFolder,
        )
    }
}

private fun titleOf(place: SavedPlace): StringResource = when (place) {
    SavedPlace.Chosen, is SavedPlace.Folder -> Res.string.data_export_saved_title
    SavedPlace.Downloads -> Res.string.data_export_downloading_title
    SavedPlace.Shared -> Res.string.data_export_shared_title
}

private fun textOf(place: SavedPlace): StringResource = when (place) {
    SavedPlace.Chosen, is SavedPlace.Folder -> Res.string.data_export_saved
    SavedPlace.Downloads -> Res.string.data_export_downloading
    SavedPlace.Shared -> Res.string.data_export_shared
}

@Preview(widthDp = 390)
@Composable
private fun ExportSavedStepPreview() = AppTheme(darkTheme = false) {
    Surface { ExportSavedStep(ExportPreviewData.saved(SavedPlace.Chosen), AdaptiveLayout.Phone) }
}

@Preview(widthDp = 520)
@Composable
private fun ExportSavedStepFolderDarkPreview() = AppTheme(darkTheme = true) {
    Surface { ExportSavedStep(ExportPreviewData.saved(SavedPlace.Folder("file")), AdaptiveLayout.Desktop) }
}

@Preview(widthDp = 390)
@Composable
private fun ExportSavedStepPartialPreview() = AppTheme(darkTheme = false) {
    Surface { ExportSavedStep(ExportPreviewData.partlySaved, AdaptiveLayout.Phone) }
}
