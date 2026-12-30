package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students
import de.felixlf.gradingscale2.core.ui.resources.classes_empty
import de.felixlf.gradingscale2.core.ui.resources.classes_nav_section
import de.felixlf.gradingscale2.entities.features.classes.list.ClassCardItem
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.evaluationCountText
import de.felixlf.gradingscale2.features.classes.components.metaPairText
import de.felixlf.gradingscale2.features.classes.components.studentCountText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop left navigation (boards 61/65/69): "CLASSES" with the active classes, All students, then the collapsible
 * archived classes. A plain scrolling Column: the list is short and its items have different shapes.
 */
@Composable
internal fun ClassesDesktopNav(
    uiState: ClassesUIState,
    isArchivedExpanded: Boolean,
    onSelect: (ClassesSelection) -> Unit,
    onToggleArchived: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Text(
            text = stringResource(Res.string.classes_nav_section),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp).semantics { heading() },
        )
        uiState.activeClasses.forEach { item -> ClassNavItem(item, uiState.selection, onSelect) }
        if (uiState.hasNoClasses) {
            Text(
                text = stringResource(Res.string.classes_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        ClassesNavItem(
            title = stringResource(Res.string.classes_all_students),
            meta = studentCountText(uiState.studentCount),
            isSelected = uiState.selection == ClassesSelection.AllStudents,
            onClick = { onSelect(ClassesSelection.AllStudents) },
            modifier = Modifier.coachMarkAnchor(CoachMarkTarget.AllStudents, isReady = !uiState.isLoading),
            icon = Icons.Outlined.Groups,
        )
        if (uiState.hasArchived) {
            ArchivedToggle(
                count = uiState.archivedCount,
                isExpanded = isArchivedExpanded,
                onToggle = onToggleArchived,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
        }
        if (isArchivedExpanded) uiState.archivedClasses.forEach { item -> ClassNavItem(item, uiState.selection, onSelect) }
    }
}

/** Canvas: active items show "· n evaluations" only when there are some; archived items show the student count. */
@Composable
private fun ClassNavItem(item: ClassCardItem, selection: ClassesSelection, onSelect: (ClassesSelection) -> Unit) {
    val students = studentCountText(item.studentCount)
    ClassesNavItem(
        title = nameOrMissing(item.name),
        meta = if (item.isArchived || item.evaluationCount == 0) {
            students
        } else {
            metaPairText(
                students,
                evaluationCountText(item.evaluationCount),
            )
        },
        isSelected = selection == ClassesSelection.Class(item.classId),
        onClick = { onSelect(ClassesSelection.Class(item.classId)) },
        isNameMissing = item.isNameMissing,
        minHeight = if (item.isArchived) 52.dp else 56.dp,
    )
}

@Composable
private fun ClassesDesktopNavPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassesDesktopNav(
            uiState = ClassesPreviewData.classesWithBlankName,
            isArchivedExpanded = true,
            onSelect = {},
            onToggleArchived = {},
            modifier = Modifier.width(260.dp),
        )
    }
}

@Preview(heightDp = 700)
@Composable
private fun ClassesDesktopNavLightPreview() = ClassesDesktopNavPreview(darkTheme = false)

@Preview(heightDp = 700)
@Composable
private fun ClassesDesktopNavDarkPreview() = ClassesDesktopNavPreview(darkTheme = true)
