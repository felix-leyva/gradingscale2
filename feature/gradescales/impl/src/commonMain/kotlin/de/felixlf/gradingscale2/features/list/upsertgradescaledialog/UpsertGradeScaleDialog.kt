package de.felixlf.gradingscale2.features.list.upsertgradescaledialog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpserGradeScaleUIEvent
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpsertGradeScaleUIState
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpsertGradeScaleUIState.State.Operation
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import de.felixlf.gradingscale2.uicomponents.CalculatorTextField
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.utils.dialogScopedViewModel
import de.felixlf.gradingscale2.utils.textFieldManager
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.default_grade_name
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_edit_cancel
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_error_saving
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameterProvider

@Composable
internal fun UpsertGradeScaleDialog(
    viewModel: UpsertGradeScaleViewModel = dialogScopedViewModel<UpsertGradeScaleViewModel>(),
    onDismiss: (gradeScaleId: String?) -> Unit = {},
    operation: Operation,
) {
    val uiState = viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(operation) {
        viewModel.sendCommand(UpserGradeScaleUIEvent.SetOperation(operation))
    }

    LaunchedEffect(uiState.value.state) {
        (uiState.value.state as? UpsertGradeScaleUIState.State.Success)?.gradeScaleId?.let { onDismiss(it) }
    }

    val defaultGradeName = stringResource(Res.string.default_grade_name)
    Dialog(onDismissRequest = { onDismiss(null) }) {
        UpsertGradeScaleDialogContent(
            uiState = uiState.value,
            onSetNewName = { viewModel.sendCommand(UpserGradeScaleUIEvent.SetNewName(it)) },
            onSave = { viewModel.sendCommand(UpserGradeScaleUIEvent.Save(defaultGradeName)) },
            onDismiss = { onDismiss(null) },
        )
    }
}

@Composable
internal fun UpsertGradeScaleDialogContent(
    uiState: UpsertGradeScaleUIState,
    onSetNewName: (String) -> Unit = {},
    onSave: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    Card {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .width(IntrinsicSize.Max)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            when (uiState.state) {
                UpsertGradeScaleUIState.State.Loading -> CircularProgressIndicator()
                is UpsertGradeScaleUIState.State.Loaded -> {
                    val textFieldState = textFieldManager(
                        externalFieldValue = uiState.newName ?: "",
                        delay = 0L,
                    ) {
                        onSetNewName(it)
                    }
                    CalculatorTextField(
                        state = textFieldState,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Done,
                        ),
                    )
                    uiState.error?.errorDescriptions?.let {
                        Text(stringResource(it))
                    }
                    if (uiState.saveFailed) SaveFailedSentence()
                    // Wraps: in some languages the two labels do not fit side by side.
                    FlowRow(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        Button(
                            onClick = {
                                val currentName = textFieldState.text.toString()
                                if (currentName != (uiState.newName ?: "")) {
                                    onSetNewName(currentName)
                                }
                                onSave()
                            },
                            enabled = uiState.isSaveEnabled,
                        ) {
                            Text(stringResource((uiState.state as UpsertGradeScaleUIState.State.Loaded).operation.button))
                        }
                        Button(onClick = onDismiss) {
                            Text(stringResource(Res.string.gradescale_list_dialog_edit_cancel))
                        }
                    }
                }

                is UpsertGradeScaleUIState.State.Success -> Unit
            }
        }
    }
}

/** A failed save is not caused by typing, so a screen reader has to be told. */
@Composable
private fun SaveFailedSentence() {
    Text(
        text = stringResource(Res.string.gradescale_list_dialog_error_saving),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@FormFactorPreviews
@Preview
@Composable
internal fun CreateNewGradeScaleDialogPreview() = AppTheme {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Workaround for https://youtrack.jetbrains.com/issue/KTIJ-33358/K2-PreviewParameters-leads-to-render-issues-for-Preview-in-commonMain-source-set
        CreateNewGradeScaleDialogPreviewParameter().values.forEach { UpsertGradeScaleDialogContent(uiState = it) }
    }
}

internal class CreateNewGradeScaleDialogPreviewParameter : PreviewParameterProvider<UpsertGradeScaleUIState> {
    override val values: Sequence<UpsertGradeScaleUIState> = sequenceOf(
        state(UpsertGradeScaleUIState.State.Loading),
        state(UpsertGradeScaleUIState.State.Loaded(Operation.Insert)),
        state(UpsertGradeScaleUIState.State.Loaded(Operation.Update("1"))),
        state(UpsertGradeScaleUIState.State.Success("1")),
        state(UpsertGradeScaleUIState.State.Loaded(Operation.Insert)).copy(saveFailed = true),
    )

    private fun state(state: UpsertGradeScaleUIState.State) = UpsertGradeScaleUIState(
        existingGradeScaleNames = MockGradeScalesGenerator().gradeScales.map { gradeScale ->
            GradeScaleNameAndId(
                name = gradeScale.gradeScaleName,
                id = gradeScale.id,
            )
        }.toImmutableList(),
        newName = "new grade scale",
        state = state,
    )
}
