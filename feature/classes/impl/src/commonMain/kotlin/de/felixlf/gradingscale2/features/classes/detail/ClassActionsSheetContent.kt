package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_archive_class
import de.felixlf.gradingscale2.core.ui.resources.classes_archive_sub
import de.felixlf.gradingscale2.core.ui.resources.classes_copy_to_new
import de.felixlf.gradingscale2.core.ui.resources.classes_copy_to_new_sub
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_blocked
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_class
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_sub
import de.felixlf.gradingscale2.core.ui.resources.classes_restore_class
import de.felixlf.gradingscale2.core.ui.resources.classes_restore_sub
import de.felixlf.gradingscale2.core.ui.resources.export_grades_none
import de.felixlf.gradingscale2.core.ui.resources.export_grades_subtitle
import de.felixlf.gradingscale2.core.ui.resources.export_grades_title
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.disabledButton
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Phone ⋮ sheet (board 57): Export grades, Copy to a new class, Archive ↔ Restore, Delete. Delete stays visible but disabled while
 * evaluations use the class, with the reason as its subtitle (spec §5.2), so the teacher learns why.
 */
@Composable
internal fun ClassActionsSheetContent(
    uiState: ClassUIState,
    onExportGrades: () -> Unit,
    onCopyToNewClass: () -> Unit,
    onSetArchived: (archived: Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 16.dp)) {
        Text(
            text = nameOrMissing(uiState.name),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Normal,
                fontStyle = if (uiState.isNameMissing) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (uiState.isNameMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
        )
        ActionRow(
            icon = Icons.Outlined.Download,
            title = stringResource(Res.string.export_grades_title),
            subtitle = stringResource(if (uiState.isUsed) Res.string.export_grades_subtitle else Res.string.export_grades_none),
            onClick = onExportGrades,
            enabled = uiState.isUsed,
            titleColor = if (uiState.isUsed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ActionRow(
            icon = Icons.Outlined.ContentCopy,
            title = stringResource(Res.string.classes_copy_to_new),
            subtitle = stringResource(Res.string.classes_copy_to_new_sub),
            onClick = onCopyToNewClass,
        )
        if (uiState.isArchived) {
            ActionRow(
                icon = Icons.Outlined.Unarchive,
                title = stringResource(Res.string.classes_restore_class),
                subtitle = stringResource(Res.string.classes_restore_sub),
                onClick = { onSetArchived(false) },
            )
        } else {
            ActionRow(
                icon = Icons.Outlined.Archive,
                title = stringResource(Res.string.classes_archive_class),
                subtitle = stringResource(Res.string.classes_archive_sub),
                onClick = { onSetArchived(true) },
            )
        }
        ActionRow(
            icon = Icons.Outlined.Delete,
            title = stringResource(Res.string.classes_delete_class),
            subtitle = if (uiState.isUsed) {
                pluralStringResource(Res.plurals.classes_delete_blocked, uiState.evaluationCount, uiState.evaluationCount)
            } else {
                stringResource(Res.string.classes_delete_sub)
            },
            onClick = onDelete,
            enabled = uiState.canDelete,
            titleColor = if (uiState.isUsed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.disabledButton())
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) titleColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ClassActionsSheetContentPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        ClassActionsSheetContent(uiState = uiState, onExportGrades = {}, onCopyToNewClass = {}, onSetArchived = {}, onDelete = {})
    }
}

@Preview(widthDp = 360)
@Composable
private fun ClassActionsSheetContentUsedPreview() = ClassActionsSheetContentPreview(
    darkTheme = false,
    uiState = ClassesPreviewData.classNineB,
)

@Preview(widthDp = 360)
@Composable
private fun ClassActionsSheetContentUnusedDarkPreview() = ClassActionsSheetContentPreview(
    darkTheme = true,
    uiState = ClassesPreviewData.unusedClass,
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ClassActionsSheetContentArchivedHugeFontPreview() = ClassActionsSheetContentPreview(
    darkTheme = false,
    uiState = ClassesPreviewData.archived,
)
