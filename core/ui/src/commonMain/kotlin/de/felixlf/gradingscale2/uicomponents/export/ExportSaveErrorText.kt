package de.felixlf.gradingscale2.uicomponents.export

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_error_no_permission
import de.felixlf.gradingscale2.core.ui.resources.export_error_no_space
import de.felixlf.gradingscale2.core.ui.resources.export_error_not_saved
import de.felixlf.gradingscale2.core.ui.resources.export_error_older_incomplete
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Says nothing for a cancelled dialog: the teacher knows. */
@Composable
fun ExportSaveErrorText(failure: ExportSaveResult.Stopped, modifier: Modifier = Modifier) {
    val reason = when (failure.stop) {
        ExportSaveStop.Cancelled -> return
        ExportSaveStop.NoSpace -> Res.string.export_error_no_space
        ExportSaveStop.NoPermission -> Res.string.export_error_no_permission
        ExportSaveStop.Failed -> Res.string.export_error_not_saved
    }
    val olderFile = Res.string.export_error_older_incomplete.takeIf { failure.isOlderFileIncomplete }
    ExportErrorText(text = listOfNotNull(reason, olderFile).map { stringResource(it) }.joinToString(" "), modifier = modifier)
}

@Composable
private fun ExportSaveErrorTextPreview(darkTheme: Boolean, failure: ExportSaveResult.Stopped) = AppTheme(darkTheme = darkTheme) {
    Surface { ExportSaveErrorText(failure) }
}

@Preview(widthDp = 360)
@Composable
private fun ExportSaveErrorTextLightPreview() =
    ExportSaveErrorTextPreview(darkTheme = false, failure = ExportSaveResult.Stopped(ExportSaveStop.NoSpace, isOlderFileIncomplete = true))

@Preview(widthDp = 360)
@Composable
private fun ExportSaveErrorTextDarkPreview() =
    ExportSaveErrorTextPreview(darkTheme = true, failure = ExportSaveResult.Stopped(ExportSaveStop.Failed))
