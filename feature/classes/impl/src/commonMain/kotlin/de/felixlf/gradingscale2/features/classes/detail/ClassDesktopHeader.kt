package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_archive
import de.felixlf.gradingscale2.core.ui.resources.classes_class_name_label
import de.felixlf.gradingscale2.core.ui.resources.classes_copy_to_new
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_class
import de.felixlf.gradingscale2.core.ui.resources.classes_restore
import de.felixlf.gradingscale2.core.ui.resources.export_grades_none
import de.felixlf.gradingscale2.core.ui.resources.export_grades_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextField
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop class header (board 61): name field and meta, then the actions; the title above has the save status.
 * Delete class is shown only while no evaluation uses the class (spec §6). Two FlowRows, so the buttons wrap below the
 * field in a narrow pane.
 */
@Composable
internal fun ClassDesktopHeader(
    uiState: ClassUIState,
    onCommand: (ClassCommand) -> Unit,
    onExportGrades: () -> Unit,
    onCopyToNewClass: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addStudentsDescription = stringResource(Res.string.classes_add_students_cd, nameOrMissing(uiState.name))
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        LabeledTextField(
            value = uiState.name,
            onValueChange = { onCommand(ClassCommand.EditName(it)) },
            label = stringResource(Res.string.classes_class_name_label),
            missingPlaceholder = stringResource(Res.string.rubric_criteria_name_missing),
            modifier = Modifier.widthIn(min = 220.dp, max = 320.dp),
            containerColor = MaterialTheme.rubricColors.raisedCard,
        )
        Text(
            text = classMetaText(uiState, isDesktop = true),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 18.dp),
        )
        // The buttons keep one line: when they do not fit beside the name and meta, the whole row wraps below them
        // (right-aligned) instead of leaving "Add students" alone on a second line. widthIn is clamped to the pane.
        FlowRow(
            modifier = Modifier
                .weight(1f)
                .widthIn(min = fontScaledSize(if (uiState.isUsed) USED_ACTIONS_WIDTH else UNUSED_ACTIONS_WIDTH))
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeaderOutlinedButton(
                text = stringResource(Res.string.export_grades_title),
                onClick = onExportGrades,
                enabled = uiState.isUsed,
                disabledReason = stringResource(Res.string.export_grades_none),
            )
            HeaderOutlinedButton(text = stringResource(Res.string.classes_copy_to_new), onClick = onCopyToNewClass)
            HeaderOutlinedButton(
                text = stringResource(if (uiState.isArchived) Res.string.classes_restore else Res.string.classes_archive),
                onClick = { onCommand(ClassCommand.SetArchived(!uiState.isArchived)) },
                enabled = !uiState.isBusy,
            )
            if (!uiState.isUsed) {
                HeaderOutlinedButton(
                    text = stringResource(Res.string.classes_delete_class),
                    onClick = { onCommand(ClassCommand.Delete) },
                    enabled = uiState.canDelete,
                    isDestructive = true,
                )
            }
            Button(
                onClick = { onCommand(ClassCommand.AddStudents(AddStudentsCommand.Open)) },
                modifier = Modifier.heightIn(min = 40.dp).semantics { contentDescription = addStudentsDescription },
                contentPadding = PaddingValues(start = 16.dp, end = 20.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(text = stringResource(Res.string.classes_add_students), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun HeaderOutlinedButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    disabledReason: String? = null,
) {
    val color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 40.dp).semantics { if (!enabled && disabledReason != null) stateDescription = disabledReason },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
        border = BorderStroke(1.dp, if (isDestructive) color else MaterialTheme.colorScheme.outline),
    ) {
        Text(text = text)
    }
}

@Composable
private fun ClassDesktopHeaderPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassDesktopHeader(
            uiState = uiState,
            onCommand = {},
            onExportGrades = {},
            onCopyToNewClass = {},
            modifier = Modifier.padding(24.dp),
        )
    }
}

@Preview(widthDp = 1020)
@Composable
private fun ClassDesktopHeaderUsedPreview() = ClassDesktopHeaderPreview(darkTheme = false, uiState = ClassesPreviewData.classNineB)

@Preview(widthDp = 580)
@Composable
private fun ClassDesktopHeaderUnusedNarrowDarkPreview() = ClassDesktopHeaderPreview(
    darkTheme = true,
    uiState = ClassesPreviewData.unusedClass,
)

/** One-line widths of the header buttons at 100 % (Export, Copy, Archive, Add students; + Delete class when unused). */
private val USED_ACTIONS_WIDTH = 580.dp
private val UNUSED_ACTIONS_WIDTH = 720.dp
