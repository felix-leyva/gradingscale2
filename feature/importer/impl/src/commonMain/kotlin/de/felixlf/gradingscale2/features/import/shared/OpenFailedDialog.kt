package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_grade_open_import_dialog_error
import de.felixlf.gradingscale2.core.ui.resources.shared_close
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** A tapped official scale could not be read. A dialog, so that it is seen wherever the list is scrolled to. */
@Composable
internal fun OpenFailedDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(stringResource(Res.string.import_grade_open_import_dialog_error)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.shared_close)) } },
    )
}

@Preview
@Composable
private fun OpenFailedDialogPreview() = AppTheme(darkTheme = false) { OpenFailedDialog(onDismiss = {}) }
