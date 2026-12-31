package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_class_missing
import de.felixlf.gradingscale2.core.ui.resources.classes_class_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.FooterActionButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.closeKeyboardOnTap
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Phone class screen (boards 52/53/56/67): header, then one LazyColumn with the name field, the Students card and the
 * Evaluations card as keyed items (the 16 dp gaps are spacer items: spacedBy would also split the card slices).
 * "Add students" opens the Add students sheet (#47), is off until the class is loaded and hidden for a missing class,
 * and while the keyboard leaves no room ([KeyboardRoom]).
 * [snackbarHost] is filled by ClassScreen only.
 */
@Composable
internal fun ClassPhoneContent(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onBack: () -> Unit,
    onMoreActions: () -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
) {
    val room = currentKeyboardRoom()
    Column(modifier = modifier.fillMaxSize()) {
        ClassPhoneHeader(uiState = uiState, onBack = onBack, onMoreActions = onMoreActions)
        Scaffold(
            modifier = Modifier.weight(1f).belowEditingTopBar().closeKeyboardOnTap(room),
            bottomBar = {
                // A missing class has nobody to add students to: no footer rather than a dead one.
                if (!uiState.isMissing && room == KeyboardRoom.Full) {
                    FooterActionButton(
                        text = stringResource(Res.string.classes_add_students),
                        onClick = { onCommand(ClassCommand.AddStudents(AddStudentsCommand.Open)) },
                        enabled = !uiState.isLoading,
                        // Without the class there is no name to say yet: the plain label is read.
                        contentDescription = if (uiState.isLoading) {
                            null
                        } else {
                            stringResource(Res.string.classes_add_students_cd, nameOrMissing(uiState.name))
                        },
                    )
                }
            },
            snackbarHost = snackbarHost,
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0),
        ) { innerPadding ->
            when {
                uiState.isLoading -> Unit
                uiState.isMissing -> Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                    Text(text = stringResource(Res.string.classes_class_missing), style = MaterialTheme.typography.bodyLarge)
                }
                else -> ClassBody(uiState, onCommand, onOpenStudent, onOpenEvaluation, innerPadding)
            }
        }
    }
}

@Composable
private fun ClassBody(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onOpenStudent: (String) -> Unit,
    onOpenEvaluation: (String) -> Unit,
    innerPadding: PaddingValues,
) {
    // Between the bars, not behind them: rows would show through the header, and a focused field could hide behind the footer.
    LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp)) {
        item(key = "name", contentType = "name") {
            LabeledTextField(
                value = uiState.name,
                onValueChange = { onCommand(ClassCommand.EditName(it)) },
                label = stringResource(Res.string.classes_class_name_label),
                missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
                containerColor = MaterialTheme.rubricColors.raisedCard,
            )
        }
        item(key = "gap-students", contentType = "gap") { Spacer(modifier = Modifier.height(16.dp)) }
        studentsCardItems(uiState = uiState, onCommand = onCommand, onOpenStudent = onOpenStudent)
        item(key = "gap-evaluations", contentType = "gap") { Spacer(modifier = Modifier.height(16.dp)) }
        evaluationsCardItems(uiState = uiState, onOpenEvaluation = onOpenEvaluation)
    }
}

@Composable
private fun ClassPhoneContentPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    ClassPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, onMoreActions = {}, onOpenStudent = {}, onOpenEvaluation = {})
}

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassPhoneContentLightPreview() = ClassPhoneContentPreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassPhoneContentDarkPreview() = ClassPhoneContentPreview(darkTheme = true, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassPhoneContentLoadingPreview() = ClassPhoneContentPreview(darkTheme = false, uiState = ClassUIState.Loading)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassPhoneContentQuickAddPreview() = ClassPhoneContentPreview(darkTheme = false, uiState = ClassesPreviewData.quickAddSo)

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun ClassPhoneContentHugeFontPreview() = ClassPhoneContentPreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun ClassPhoneContentEmptyPreview() = ClassPhoneContentPreview(darkTheme = false, uiState = ClassesPreviewData.noMembers)
