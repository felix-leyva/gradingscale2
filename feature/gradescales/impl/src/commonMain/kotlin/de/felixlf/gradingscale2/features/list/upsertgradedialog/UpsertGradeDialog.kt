package de.felixlf.gradingscale2.features.list.upsertgradedialog

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIEvent
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIState
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import de.felixlf.gradingscale2.utils.textFieldManager
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_error_save_failed
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_name
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_percentage
import de.felixlf.gradingscale2.core.ui.resources.edit_grade_save_button
import de.felixlf.gradingscale2.core.ui.resources.upsert_grade_save_as_new
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.collections.immutable.persistentListOf

/** Fixed, so that an error sentence wraps instead of resizing the dialog while the teacher types. */
private val DialogContentWidth = 280.dp

/**
 * The Insert Grade Dialog is a dialog that allows the user to insert a new grade.
 */
@Composable
internal fun InsertGradeDialog(gradeScaleId: String, onDismiss: () -> Unit) {
    val viewModel = dialogScopedViewModel<UpsertGradeViewModel>()
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(gradeScaleId) { viewModel.sendCommand(UpsertGradeUIEvent.SetGradeScaleId(gradeScaleId)) }
    UpsertGradeDialog(onDismiss = onDismiss, uiState = uiState, viewModel = viewModel)
}

/**
 * The Edit Grade Dialog is a dialog that allows the user to edit a grade.
 */
@Composable
internal fun EditGradeDialog(uuid: String, onDismiss: () -> Unit) {
    val viewModel = dialogScopedViewModel<UpsertGradeViewModel>()
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uuid) { viewModel.sendCommand(UpsertGradeUIEvent.SetGradeUUID(uuid)) }
    UpsertGradeDialog(onDismiss = onDismiss, uiState = uiState, viewModel = viewModel)
}

@Composable
private fun UpsertGradeDialog(
    onDismiss: () -> Unit,
    uiState: State<UpsertGradeUIState>,
    viewModel: UpsertGradeViewModel,
) {
    LaunchedEffect(uiState.value.isSaved) {
        if (uiState.value.isSaved) onDismiss()
    }

    Dialog(onDismissRequest = onDismiss) {
        UpsertGradeDialogContent(
            uiState = uiState.value,
            onSetPercentage = { viewModel.sendCommand(UpsertGradeUIEvent.SetPercentage(it)) },
            onSetName = { viewModel.sendCommand(UpsertGradeUIEvent.SetGradeName(it)) },
            onSave = { viewModel.sendCommand(UpsertGradeUIEvent.Save) },
            onSaveNew = { viewModel.sendCommand(UpsertGradeUIEvent.SaveAsNew) },
        )
    }
}

@Composable
internal fun UpsertGradeDialogContent(
    uiState: UpsertGradeUIState,
    onSetPercentage: (String) -> Unit = {},
    onSetName: (String) -> Unit = {},
    onSave: () -> Unit = {},
    onSaveNew: () -> Unit = {},
) {
    Card {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .width(DialogContentWidth)
                .verticalScroll(rememberScrollState())
                // The first field's floating label sits above its border and the scroll would clip it.
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            if (uiState.isLoading) {
                CircularProgressIndicator(modifier = Modifier.padding(32.dp))
                return@Card
            }

            val keyboardController = LocalSoftwareKeyboardController.current
            val keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() })

            EditGradeTextField(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                value = uiState.name ?: "",
                onValueChange = onSetName,
                label = stringResource(Res.string.edit_grade_name),
                error = uiState.error.any { it == UpsertGradeUIState.Error.INVALID_NAME || it == UpsertGradeUIState.Error.DUPLICATE_NAME },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = keyboardActions,
            )
            EditGradeTextField(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                value = uiState.percentage ?: "",
                onValueChange = onSetPercentage,
                label = stringResource(Res.string.edit_grade_percentage),
                error = uiState.error.any {
                    it == UpsertGradeUIState.Error.INVALID_PERCENTAGE ||
                        it == UpsertGradeUIState.Error.DUPLICATE_PERCENTAGE
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = keyboardActions,
            )
            val validationSentences = uiState.error.map { stringResource(it.message()) }
            val saveFailedSentence = if (uiState.saveFailed) stringResource(Res.string.edit_grade_error_save_failed) else null
            (validationSentences + listOfNotNull(saveFailedSentence)).joinToString("\n").ifBlank { null }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        // A failed save is not caused by typing, so a screen reader has to be told.
                        .semantics { if (uiState.saveFailed) liveRegion = LiveRegionMode.Polite },
                )
            } ?: with(
                LocalDensity.current,
            ) {
                Spacer(modifier = Modifier.requiredHeight(MaterialTheme.typography.bodyMedium.lineHeight.toDp()).padding(bottom = 16.dp))
            }

            uiState.selectedGrade?.let {
                Button(
                    onClick = onSave,
                    enabled = uiState.isSaveButtonEnabled,
                ) {
                    Text(stringResource(Res.string.edit_grade_save_button))
                }
            }

            Button(
                onClick = onSaveNew,
                enabled = uiState.isSaveNewButtonEnabled,
            ) {
                Text(stringResource(Res.string.upsert_grade_save_as_new))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditGradeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: Boolean,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val textFieldValue = textFieldManager(externalFieldValue = value, delay = 0L) { onValueChange(it) }
    BasicTextField(
        modifier = modifier,
        state = textFieldValue,
        textStyle = TextStyle.Default.copy(color = MaterialTheme.colorScheme.primary),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = keyboardOptions,
        interactionSource = interactionSource,
        decorator = @Composable { textField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = textFieldValue.text.toString(),
                label = { Text(label) },
                innerTextField = textField,
                enabled = true,
                singleLine = true,
                interactionSource = interactionSource,
                visualTransformation = VisualTransformation.None,
                isError = error,
            )
        },
    )
}

@FormFactorPreviews
@Preview
@Composable
private fun EditGradeDialogPreview() {
    val grade = Grade(namedGrade = "A", percentage = 0.57, idOfGradeScale = "s", nameOfScale = "Test", uuid = "a")
    AppTheme {
        UpsertGradeDialogContent(
            uiState = UpsertGradeUIState(
                name = "A",
                percentage = "57",
                grade = grade,
                gradeScale = GradeScale("s", "Test", 10.0, persistentListOf(grade)),
                selectedGrade = grade,
            ),
        )
    }
}
