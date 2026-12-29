package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_error_not_copied
import de.felixlf.gradingscale2.entities.features.gradeexport.TableExportError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.export.ExportErrorText
import de.felixlf.gradingscale2.uicomponents.export.ExportSaveErrorText
import org.jetbrains.compose.resources.stringResource

/** What went wrong with the last press; nothing while all is well. */
@Composable
internal fun TableExportErrorText(error: TableExportError?, modifier: Modifier = Modifier) {
    when (error) {
        null -> Unit
        is TableExportError.NotSaved -> ExportSaveErrorText(failure = error.failure, modifier = modifier)
        TableExportError.NotCopied -> ExportErrorText(text = stringResource(Res.string.export_error_not_copied), modifier = modifier)
    }
}

@Preview(widthDp = 360)
@Composable
private fun TableExportErrorTextPreview() = AppTheme(darkTheme = false) {
    Surface { TableExportErrorText(TableExportError.NotCopied) }
}
