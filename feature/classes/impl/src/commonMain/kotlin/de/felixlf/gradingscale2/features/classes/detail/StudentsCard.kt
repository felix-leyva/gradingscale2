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
import de.felixlf.gradingscale2.core.ui.resources.classes_no_members_window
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
 * The phone Students card (boards 52/53/56) as lazy items: heading, one item per member, then the quick add. The
 * card and the raised list inside it are drawn per item (cardSegment), so every member stays its own lazy item. Member
 * keys are prefixed ("member-"). Without the quick add ("Edit class" window) the last member ends the card.
 */
internal fun LazyListScope.studentsCardItems(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    showsQuickAdd: Boolean = true,
) {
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
        val endsCard = !showsQuickAdd && index == uiState.members.lastIndex
        InnerSegment(
            innerPosition = SegmentPosition.of(index, count = uiState.members.size + if (showsQuickAdd) 1 else 0),
            showsDivider = index > 0,
            outerPosition = if (endsCard) SegmentPosition.Bottom else SegmentPosition.Middle,
        ) {
            MemberRow(
                item = member,
                className = uiState.name,
                onOpen = { onOpenStudent(member.studentId) },
                onRemove = { onCommand(ClassCommand.RemoveMember(member.studentId)) },
            )
        }
    }
    if (uiState.members.isEmpty()) {
        item(key = "members-empty", contentType = "empty") {
            InnerSegment(
                innerPosition = if (showsQuickAdd) SegmentPosition.Top else SegmentPosition.Single,
                showsDivider = false,
                outerPosition = if (showsQuickAdd) SegmentPosition.Middle else SegmentPosition.Bottom,
            ) {
                Text(
                    text = stringResource(if (showsQuickAdd) Res.string.classes_no_members else Res.string.classes_no_members_window),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
    // One item, not one per part: the field and its suggestions scroll into view together (QuickAddGroup).
    if (showsQuickAdd) {
        item(key = "quick-add", contentType = "quick-add") { QuickAddGroup(uiState = uiState, onCommand = onCommand) }
    }
}

@Composable
private fun StudentsCardPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        LazyColumn(modifier = Modifier.padding(16.dp)) { studentsCardItems(uiState = uiState, onCommand = {}, onOpenStudent = {}) }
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
