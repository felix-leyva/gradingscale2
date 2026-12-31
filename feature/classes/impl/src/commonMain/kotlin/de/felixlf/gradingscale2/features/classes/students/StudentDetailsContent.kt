package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluations_heading
import de.felixlf.gradingscale2.core.ui.resources.classes_student_classes
import de.felixlf.gradingscale2.core.ui.resources.classes_student_no_evaluations
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.SelectedStudentState
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * One student (board 59 sheet / board 65 panel): name saved on every change, class chips, evaluations with % and grade,
 * Delete student. Shared by all of its windows; [onClose] = × of the sheet or dialog, null on the desktop panel. Scrolls itself
 * (a sheet body must, spec §11). Callers wrap it in key(studentId), so the name field is created per student.
 */
@Composable
internal fun StudentDetailsContent(
    student: SelectedStudentState,
    layout: AdaptiveLayout,
    isAddToExpanded: Boolean,
    onToggleAddTo: () -> Unit,
    onCommand: (AllStudentsCommand) -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(if (isDesktop) PaddingValues(20.dp) else PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(if (isDesktop) 16.dp else 12.dp),
    ) {
        StudentDetailsHeader(student = student, onClose = onClose)
        StudentNameSection(student = student, onCommand = onCommand)
        Section(title = stringResource(Res.string.classes_student_classes)) {
            StudentClassChips(
                student = student,
                layout = layout,
                isAddToExpanded = isAddToExpanded,
                onToggleAddTo = onToggleAddTo,
                onRemove = { onCommand(AllStudentsCommand.RemoveFromClass(it)) },
                onAdd = { onCommand(AllStudentsCommand.AddToClass(it)) },
            )
        }
        Section(title = stringResource(Res.string.classes_evaluations_heading), spacing = 4.dp) {
            if (student.hasNoEvaluations) {
                Text(
                    text = stringResource(Res.string.classes_student_no_evaluations),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            student.evaluations.forEach { StudentEvaluationRow(item = it, layout = layout) }
        }
        DeleteStudentButton(isDesktop = isDesktop, isEnabled = !student.isDeleting, onClick = { onCommand(AllStudentsCommand.Delete) })
    }
}

/** A 14/20 heading, 8 dp, then its content with [spacing] between the items (canvas: chips 8, evaluation rows 4). */
@Composable
private fun Section(title: String, spacing: Dp = 8.dp, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) { content() }
    }
}

/** Phone: a text button in error colour; desktop: an outlined pill (boards 59 / 65). */
@Composable
private fun DeleteStudentButton(isDesktop: Boolean, isEnabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(Res.string.classes_delete_student)
    val colors = MaterialTheme.colorScheme
    if (isDesktop) {
        OutlinedButton(
            onClick = onClick,
            enabled = isEnabled,
            modifier = Modifier.heightIn(min = 40.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
        ) { Text(label) }
    } else {
        TextButton(
            onClick = onClick,
            enabled = isEnabled,
            modifier = Modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
        ) { Text(label) }
    }
}

@Composable
private fun StudentDetailsContentPreview(
    darkTheme: Boolean,
    layout: AdaptiveLayout,
    student: SelectedStudentState,
    isAddToExpanded: Boolean = false,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        StudentDetailsContent(
            student = student,
            layout = layout,
            isAddToExpanded = isAddToExpanded,
            onToggleAddTo = {},
            onCommand = {},
            onClose = if (layout == AdaptiveLayout.Phone) ({}) else null,
        )
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StudentDetailsContentPhoneLightPreview() =
    StudentDetailsContentPreview(darkTheme = false, layout = AdaptiveLayout.Phone, student = StudentsPreviewData.lena)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StudentDetailsContentPhoneDarkPreview() =
    StudentDetailsContentPreview(darkTheme = true, layout = AdaptiveLayout.Phone, student = StudentsPreviewData.lena)

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun StudentDetailsContentNoClassPreview() = StudentDetailsContentPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    student = StudentsPreviewData.ninaNoClass,
    isAddToExpanded = true,
)

@Preview(widthDp = 440, heightDp = 640)
@Composable
private fun StudentDetailsContentDesktopPreview() =
    StudentDetailsContentPreview(darkTheme = false, layout = AdaptiveLayout.Desktop, student = StudentsPreviewData.lena)

@Preview(widthDp = 320, heightDp = 1600, fontScale = 2f)
@Composable
private fun StudentDetailsContentHugeFontPreview() =
    StudentDetailsContentPreview(darkTheme = false, layout = AdaptiveLayout.Phone, student = StudentsPreviewData.blankEveryClass)
