package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.SegmentPosition
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.features.classes.components.cardSegment
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.closeKeyboardOnTap
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom

/**
 * Phone All students (board 58): header, then one LazyColumn with the search field, the note and the students as
 * slices of one raised card (each row stays its own lazy item). A row opens the student sheet (StudentWindows).
 * [snackbarHost] is filled by AllStudentsScreen only (one host per visible screen). The header gives way to the search
 * field when the keyboard leaves no [room] for both.
 */
@Composable
internal fun AllStudentsPhoneContent(
    uiState: AllStudentsUIState,
    onCommand: (AllStudentsCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    room: KeyboardRoom = currentKeyboardRoom(),
) {
    Scaffold(
        modifier = modifier.closeKeyboardOnTap(room),
        topBar = { if (room != KeyboardRoom.FieldOnly) AllStudentsPhoneHeader(uiState = uiState, onBack = onBack) },
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        if (!uiState.isLoading) {
            // Between the bars, not behind them: rows would show through the header.
            LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp)) {
                item(key = "search", contentType = "search") {
                    StudentSearchField(query = uiState.query, onQueryChange = { onCommand(AllStudentsCommand.Search(it)) })
                }
                item(
                    key = "note",
                    contentType = "note",
                ) { AllStudentsNote(modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)) }
                studentRowItems(uiState = uiState, onCommand = onCommand)
            }
        }
    }
}

private fun LazyListScope.studentRowItems(uiState: AllStudentsUIState, onCommand: (AllStudentsCommand) -> Unit) {
    if (uiState.rows.isEmpty()) {
        item(key = "empty", contentType = "empty") {
            AllStudentsEmptyText(
                uiState = uiState,
                modifier = Modifier
                    .fillMaxWidth()
                    .cardSegment(
                        SegmentPosition.Single,
                        12.dp,
                        MaterialTheme.rubricColors.raisedCard,
                        MaterialTheme.colorScheme.outlineVariant,
                    )
                    .padding(16.dp),
            )
        }
    }
    itemsIndexed(uiState.rows, key = { _, row -> row.studentId }, contentType = { _, _ -> "student" }) { index, row ->
        Column(
            modifier = Modifier.cardSegment(
                SegmentPosition.of(index, uiState.rows.size),
                12.dp,
                MaterialTheme.rubricColors.raisedCard,
                MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            if (index > 0) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(horizontal = 1.dp),
                )
            }
            StudentRow(item = row, onOpen = { onCommand(AllStudentsCommand.Select(row.studentId)) })
        }
    }
}

@Composable
private fun AllStudentsPhoneContentPreview(darkTheme: Boolean, uiState: AllStudentsUIState) = AppTheme(darkTheme = darkTheme) {
    AllStudentsPhoneContent(uiState = uiState, onCommand = {}, onBack = {})
}

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun AllStudentsPhoneContentLightPreview() = AllStudentsPhoneContentPreview(
    darkTheme = false,
    uiState = StudentsPreviewData.allStudents,
)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun AllStudentsPhoneContentDarkPreview() = AllStudentsPhoneContentPreview(
    darkTheme = true,
    uiState = StudentsPreviewData.allStudents,
)

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun AllStudentsPhoneContentNoMatchPreview() = AllStudentsPhoneContentPreview(
    darkTheme = false,
    uiState = StudentsPreviewData.noMatch,
)

@Preview(widthDp = 472, heightDp = 97)
@Composable
private fun AllStudentsPhoneContentFieldOnlyPreview() = AppTheme {
    AllStudentsPhoneContent(
        uiState = StudentsPreviewData.allStudents,
        onCommand = {},
        onBack = {},
        room = KeyboardRoom.FieldOnly,
    )
}

@Preview(widthDp = 320, heightDp = 780, fontScale = 2f)
@Composable
private fun AllStudentsPhoneContentHugeFontPreview() =
    AllStudentsPhoneContentPreview(darkTheme = false, uiState = StudentsPreviewData.allStudents)
