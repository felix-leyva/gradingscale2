package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_close_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_student_name_hint
import de.felixlf.gradingscale2.core.ui.resources.classes_student_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.features.classes.components.NameSaveStatusLabel
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/** Title 22/28 (blank → "Name missing" in italic error colour) over "In 2 classes · grades in 2 evaluations"; × of a sheet or dialog. */
@Composable
internal fun StudentDetailsHeader(student: SelectedStudentState, onClose: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(modifier = Modifier.weight(1f).padding(start = if (onClose != null) 8.dp else 0.dp)) {
            Text(
                text = nameOrMissing(student.name),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Normal,
                    fontStyle = if (student.isNameMissing) FontStyle.Italic else FontStyle.Normal,
                ),
                color = if (student.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = selectedStudentMetaText(student),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.classes_close_cd))
            }
        }
    }
}

/** "Name" field + "Changes the name in every class and evaluation."; "Not saved" appears only when a write failed. */
@Composable
internal fun StudentNameSection(student: SelectedStudentState, onCommand: (AllStudentsCommand) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LabeledTextField(
            value = student.name,
            onValueChange = { onCommand(AllStudentsCommand.EditName(it)) },
            label = stringResource(Res.string.classes_student_name_label),
            missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
            containerColor = MaterialTheme.rubricColors.raisedCard,
        )
        FlowRow(
            modifier = Modifier.padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.classes_student_name_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (student.saveStatus == NameSaveStatus.Failed) NameSaveStatusLabel(status = student.saveStatus)
        }
    }
}

@Composable
private fun StudentDetailsHeaderPreview(darkTheme: Boolean, student: SelectedStudentState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudentDetailsHeader(student = student, onClose = {})
            StudentNameSection(student = student, onCommand = {})
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun StudentDetailsHeaderLightPreview() = StudentDetailsHeaderPreview(darkTheme = false, student = StudentsPreviewData.lena)

@Preview(widthDp = 360)
@Composable
private fun StudentDetailsHeaderBlankDarkPreview() = StudentDetailsHeaderPreview(
    darkTheme = true,
    student = StudentsPreviewData.blankEveryClass,
)
