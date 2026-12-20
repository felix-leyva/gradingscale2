package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_more_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_remove
import de.felixlf.gradingscale2.core.ui.resources.rubric_students_rename
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItem
import de.felixlf.gradingscale2.features.rubric.components.StudentStatusRow
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** StudentStatusRow (tap → grading for this student) plus a 48 dp ⋮ with Rename / Remove (OQ-5 A). */
@Composable
internal fun StudentListRow(
    item: StudentStatusItem,
    isMenuOpen: Boolean,
    onOpen: () -> Unit,
    onMenuChange: (open: Boolean) -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayName = item.name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StudentStatusRow(item = item, onClick = onOpen, modifier = Modifier.weight(1f))
        Box {
            IconButton(onClick = { onMenuChange(true) }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(Res.string.rubric_students_more_cd, displayName),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = isMenuOpen, onDismissRequest = { onMenuChange(false) }) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.rubric_students_rename)) }, onClick = onRename)
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.rubric_students_remove), color = MaterialTheme.colorScheme.error) },
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun StudentListRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            EvaluationPreviewData.previewRows.forEach { item ->
                StudentListRow(item = item, isMenuOpen = false, onOpen = {}, onMenuChange = {}, onRename = {}, onRemove = {})
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun StudentListRowLightPreview() = StudentListRowsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun StudentListRowDarkPreview() = StudentListRowsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StudentListRowLargeFontPreview() = StudentListRowsPreview(darkTheme = false)
