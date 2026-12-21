package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_choose_student_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_student_position
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSheet
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val FIELD_SHAPE = RoundedCornerShape(4.dp)

/** Board: the menu is as wide as the field (300 dp basis), never below 280 dp. */
private val MENU_WIDTH = 300.dp
private val MENU_MAX_HEIGHT = 560.dp

/**
 * The outlined student field ("Student · 1 of 6", name, chevron) and its dropdown. The menu is the UIModel's student
 * sheet (#22), so the desktop needs no extra state; the field toggles it, sending CloseSheet while it is open, so a
 * click that also dismisses the popup cannot reopen it. The name is never truncated (spec §11): it wraps and the field
 * grows; the caller bounds the width.
 */
@Composable
internal fun GradingStudentField(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOpen = uiState.sheet == GradingSheet.Students
    Box(modifier = modifier) {
        FieldBox(uiState) { onCommand(if (isOpen) GradeStudentCommand.CloseSheet else GradeStudentCommand.OpenStudentSheet) }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { onCommand(GradeStudentCommand.CloseSheet) },
            modifier = Modifier.width(MENU_WIDTH).heightIn(max = MENU_MAX_HEIGHT),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            GradingStudentMenuContent(uiState = uiState, onCommand = onCommand)
        }
    }
}

@Composable
private fun FieldBox(uiState: GradeStudentUIState, onClick: () -> Unit) {
    val name = uiState.studentName
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(FIELD_SHAPE)
            .border(1.dp, MaterialTheme.colorScheme.outline, FIELD_SHAPE)
            .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.rubric_grading_choose_student_cd), onClick = onClick)
            .padding(start = 16.dp, top = 4.dp, end = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (name != null) {
                Text(
                    text = stringResource(Res.string.rubric_grading_desktop_student_position, uiState.position, uiState.studentCount),
                    style = desktopTextStyle(12, 16),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = name?.let { nameOrMissing(it) } ?: stringResource(Res.string.rubric_grading_choose_student_cd),
                style = desktopTextStyle(18, 24),
                color = if (name?.isBlank() == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun GradingStudentFieldsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(GradingDesktopPreviewData.anna, GradingPreviewData.studentMissing, GradingDesktopPreviewData.anna.copy(studentName = ""))
                .forEach { GradingStudentField(uiState = it, onCommand = {}, modifier = Modifier.width(300.dp)) }
        }
    }
}

@Preview(widthDp = 340)
@Composable
private fun GradingStudentFieldLightPreview() = GradingStudentFieldsPreview(darkTheme = false)

@Preview(widthDp = 340)
@Composable
private fun GradingStudentFieldDarkPreview() = GradingStudentFieldsPreview(darkTheme = true)

@Preview(widthDp = 360, fontScale = 2f)
@Composable
private fun GradingStudentFieldHugeFontPreview() = GradingStudentFieldsPreview(darkTheme = false)
