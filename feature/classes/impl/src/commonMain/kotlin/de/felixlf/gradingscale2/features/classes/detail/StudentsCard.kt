package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_no_members
import de.felixlf.gradingscale2.core.ui.resources.classes_students_heading
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.InnerSegment
import de.felixlf.gradingscale2.features.classes.components.SectionHeading
import de.felixlf.gradingscale2.features.classes.components.SegmentPosition
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The phone Students card (boards 52/53/56) as lazy items: heading, one item per member, then the quick add (field,
 * the suggestions group with the new-student row, hint). The card and the raised list inside it are drawn per item
 * (cardSegment), so every member stays its own lazy item and the field keeps its key and focus while suggestions come
 * and go. Member keys are prefixed ("member-").
 */
internal fun LazyListScope.studentsCardItems(uiState: ClassUIState, onCommand: (ClassCommand) -> Unit) {
    item(key = "students-header", contentType = "section-header") {
        SectionHeading(
            title = stringResource(Res.string.classes_students_heading),
            count = uiState.studentCount.toString(),
            position = SegmentPosition.Top,
        )
    }
    itemsIndexed(
        uiState.members,
        key = { _, member -> "member-" + member.studentId },
        contentType = { _, _ -> "member" },
    ) { index, member ->
        InnerSegment(innerPosition = if (index == 0) SegmentPosition.Top else SegmentPosition.Middle, showsDivider = index > 0) {
            MemberRow(item = member, className = uiState.name, onRemove = { onCommand(ClassCommand.RemoveMember(member.studentId)) })
        }
    }
    if (uiState.members.isEmpty()) {
        item(key = "members-empty", contentType = "empty") {
            InnerSegment(innerPosition = SegmentPosition.Top, showsDivider = false) {
                Text(
                    text = stringResource(Res.string.classes_no_members),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
    quickAddItems(uiState, onCommand)
}

private fun LazyListScope.quickAddItems(uiState: ClassUIState, onCommand: (ClassCommand) -> Unit) {
    item(key = "quick-add", contentType = "quick-add") {
        InnerSegment(innerPosition = SegmentPosition.Middle, showsDivider = true) {
            ClassQuickAddField(
                uiState,
                onCommand,
                isDesktop = false,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            )
        }
    }
    if (uiState.quickAdd.showsSuggestions) {
        // One item: the suggestions and the new-student row are one "Suggestions" group for accessibility (AC-8).
        item(key = "suggestions", contentType = "suggestions") {
            InnerSegment(innerPosition = SegmentPosition.Middle, showsDivider = false) {
                QuickAddSuggestions(uiState = uiState, onCommand = onCommand, rowModifier = Modifier.padding(horizontal = 8.dp))
            }
        }
    }
    item(key = "quick-hint", contentType = "hint") {
        InnerSegment(innerPosition = SegmentPosition.Bottom, showsDivider = false, outerPosition = SegmentPosition.Bottom) {
            QuickAddHintText(
                hint = uiState.quickAdd.hint,
                isDesktop = false,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun StudentsCardPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        LazyColumn(modifier = Modifier.padding(16.dp)) { studentsCardItems(uiState = uiState, onCommand = {}) }
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun StudentsCardLightPreview() = StudentsCardPreview(darkTheme = false, uiState = ClassesPreviewData.quickAddSo)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun StudentsCardDarkPreview() = StudentsCardPreview(darkTheme = true, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun StudentsCardEmptyPreview() = StudentsCardPreview(darkTheme = false, uiState = ClassesPreviewData.noMembers)
