package de.felixlf.gradingscale2.features.list.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_confirm
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_title
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_edit_cancel
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleCommand
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleUIState
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricsUsingScale
import de.felixlf.gradingscale2.features.list.deletegradescaledialog.DeleteGradeScaleViewModel
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

@FormFactorPreviews
@Preview
@Composable
private fun DeleteGradeScaleDialogPreview() = AppTheme {
    DeleteGradeScaleDialog(
        uiState = DeleteGradeScaleUIState.Known(RubricsUsingScale(persistentListOf("Oral exam, year 9"), persistentListOf())),
        onConfirm = {},
        onDismiss = {},
    )
}

/** Asks before a grade scale is deleted, with the rubrics whose results that hides. */
@Composable
internal fun DeleteGradeScaleDialog(
    gradeScaleId: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeleteGradeScaleViewModel = dialogScopedViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(gradeScaleId) { viewModel.sendCommand(DeleteGradeScaleCommand.Load(gradeScaleId)) }
    DeleteGradeScaleDialog(uiState = uiState, onConfirm = onConfirm, onDismiss = onDismiss, modifier = modifier)
}

@Composable
internal fun DeleteGradeScaleDialog(
    uiState: DeleteGradeScaleUIState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(
                text = stringResource(Res.string.gradescale_list_dialog_delete_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            DeleteGradeScaleMessage(uiState)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = uiState != DeleteGradeScaleUIState.Loading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(Res.string.gradescale_list_dialog_delete_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.gradescale_list_dialog_edit_cancel))
            }
        },
    )
}
