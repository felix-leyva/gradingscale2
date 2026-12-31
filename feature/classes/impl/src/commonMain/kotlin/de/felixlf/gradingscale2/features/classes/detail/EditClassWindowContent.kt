package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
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
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Body of the "Edit class" window: name, "Add students" and the members. Evaluations, copy and archive stay on
 * the class page. Only the header is pinned: a phone on its side or an open keyboard leaves no room for a footer too,
 * and above the members the button is also near in a big class. [snackbarHost] (with the Undo of ×) covers the last rows.
 * [onOpenStudent] is a tap on a member; the caller keeps [listState], so the list is where it was after the student.
 * On a phone on its side the keyboard leaves the header no [room] either.
 */
@Composable
internal fun EditClassWindowContent(
    uiState: ClassUIState,
    layout: AdaptiveLayout,
    onCommand: (ClassCommand) -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    snackbarHost: @Composable () -> Unit = {},
    room: KeyboardRoom = currentKeyboardRoom(),
) {
    val sidePadding = if (layout == AdaptiveLayout.Desktop) 24.dp else 16.dp
    Column(modifier = modifier.fillMaxWidth()) {
        if (room != KeyboardRoom.FieldOnly) {
            EditClassWindowHeader(uiState = uiState, layout = layout, onClose = onClose, showsStatus = room == KeyboardRoom.Full)
        }
        Box(modifier = Modifier.weight(1f, fill = false)) {
            when {
                uiState.isLoading -> Unit
                uiState.isMissing -> Text(
                    text = stringResource(Res.string.classes_class_missing),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                )
                else -> NameAndMembers(uiState, onCommand, onOpenStudent, listState, sidePadding)
            }
            Box(modifier = Modifier.align(Alignment.BottomCenter)) { snackbarHost() }
        }
    }
}

@Composable
private fun NameAndMembers(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onOpenStudent: (String) -> Unit,
    listState: LazyListState,
    sidePadding: Dp,
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = sidePadding, end = sidePadding, top = 8.dp, bottom = 24.dp),
    ) {
        item(key = "name", contentType = "name") {
            LabeledTextField(
                value = uiState.name,
                onValueChange = { onCommand(ClassCommand.EditName(it)) },
                label = stringResource(Res.string.classes_class_name_label),
                missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
                containerColor = MaterialTheme.rubricColors.raisedCard,
            )
        }
        item(key = "add-students", contentType = "add-students") {
            AddStudentsButton(
                className = uiState.name,
                onClick = { onCommand(ClassCommand.AddStudents(AddStudentsCommand.Open)) },
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        studentsCardItems(uiState = uiState, onCommand = onCommand, onOpenStudent = onOpenStudent, showsQuickAdd = false)
    }
}

@Composable
private fun AddStudentsButton(className: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(Res.string.classes_add_students_cd, nameOrMissing(className))
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = description },
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text = stringResource(Res.string.classes_add_students),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun EditClassWindowContentPreview(
    darkTheme: Boolean,
    layout: AdaptiveLayout,
    uiState: ClassUIState,
    room: KeyboardRoom = KeyboardRoom.Full,
) = AppTheme(darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == AdaptiveLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        EditClassWindowContent(uiState = uiState, layout = layout, onCommand = {}, onOpenStudent = {}, onClose = {}, room = room)
    }
}

@Preview(widthDp = 360, heightDp = 756)
@Composable
private fun EditClassWindowContentPhonePreview() =
    EditClassWindowContentPreview(darkTheme = false, layout = AdaptiveLayout.Phone, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 320, heightDp = 756, fontScale = 2f)
@Composable
private fun EditClassWindowContentHugeFontPreview() =
    EditClassWindowContentPreview(darkTheme = true, layout = AdaptiveLayout.Phone, uiState = ClassesPreviewData.blankName)

@Preview(widthDp = 640, heightDp = 336)
@Composable
private fun EditClassWindowContentSidewaysPreview() =
    EditClassWindowContentPreview(darkTheme = false, layout = AdaptiveLayout.Phone, uiState = ClassesPreviewData.noMembers)

@Preview(widthDp = 592, heightDp = 154)
@Composable
private fun EditClassWindowContentShortPreview() = EditClassWindowContentPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    uiState = ClassesPreviewData.classNineB,
    room = KeyboardRoom.Short,
)

@Preview(widthDp = 640, heightDp = 89, fontScale = 2f)
@Composable
private fun EditClassWindowContentFieldOnlyDarkPreview() = EditClassWindowContentPreview(
    darkTheme = true,
    layout = AdaptiveLayout.Phone,
    uiState = ClassesPreviewData.classNineB,
    room = KeyboardRoom.FieldOnly,
)

@Preview(widthDp = 560, heightDp = 752)
@Composable
private fun EditClassWindowContentDesktopDarkPreview() =
    EditClassWindowContentPreview(darkTheme = true, layout = AdaptiveLayout.Desktop, uiState = ClassesPreviewData.classNineB)
