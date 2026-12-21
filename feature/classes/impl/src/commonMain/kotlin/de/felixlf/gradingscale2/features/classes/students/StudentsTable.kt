package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_table_classes
import de.felixlf.gradingscale2.core.ui.resources.classes_table_name
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.entities.features.classes.students.StudentRowItem
import de.felixlf.gradingscale2.features.classes.components.InitialsAvatar
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop students table (board 65): "NAME · 14" / "CLASSES" header, rows of 52 dp, the open student amber with
 * selected semantics. Lazy, because it has the pane's height (unlike the class table, which sits in a FlowRow). Each
 * row is a FlowRow of the two cells (min 200 / 160 dp, canvas grid), so in a narrow pane the classes drop under the
 * name instead of squeezing it.
 */
@Composable
internal fun StudentsTable(uiState: AllStudentsUIState, onSelect: (studentId: String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    LazyColumn(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        item(key = "header", contentType = "header") { TableHeader(count = uiState.filteredCount) }
        if (uiState.rows.isEmpty()) {
            item(key = "empty", contentType = "empty") { AllStudentsEmptyText(uiState = uiState, modifier = Modifier.padding(16.dp)) }
        }
        itemsIndexed(uiState.rows, key = { _, row -> row.studentId }, contentType = { _, _ -> "student-row" }) { index, row ->
            if (index > 0) HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            TableRow(row = row, onClick = { onSelect(row.studentId) })
        }
    }
}

@Composable
private fun TableHeader(count: Int) {
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp)
    Column {
        TableCells(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            name = {
                Text(
                    stringResource(Res.string.classes_table_name, count),
                    style = style,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            classes = {
                Text(stringResource(Res.string.classes_table_classes), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            },
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun TableRow(row: StudentRowItem, onClick: () -> Unit) {
    val background = if (row.isSelected) MaterialTheme.rubricColors.warningContainer else Color.Transparent
    val contentColor = if (row.isSelected) MaterialTheme.rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        TableCells(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .background(background)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { selected = row.isSelected }
                .padding(horizontal = 16.dp, vertical = 4.dp),
            name = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    InitialsAvatar(initials = row.initials, size = 32.dp)
                    StudentNameText(name = row.name, isNameMissing = row.isNameMissing)
                }
            },
            classes = {
                Text(
                    text = studentClassesText(row.classesText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (row.isSelected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
    }
}

/** The two columns of the canvas grid (minmax(200, 1fr) / minmax(160, 1fr)); they wrap when the table is narrower. */
@Composable
private fun TableCells(modifier: Modifier, name: @Composable () -> Unit, classes: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.widthIn(min = 200.dp).weight(1f)) { name() }
        Row(modifier = Modifier.widthIn(min = 160.dp).weight(1f)) { classes() }
    }
}

@Composable
private fun StudentsTablePreview(darkTheme: Boolean, uiState: AllStudentsUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        StudentsTable(uiState = uiState, onSelect = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 640, heightDp = 900)
@Composable
private fun StudentsTableLightPreview() = StudentsTablePreview(darkTheme = false, uiState = StudentsPreviewData.lenaOpen)

@Preview(widthDp = 640, heightDp = 900)
@Composable
private fun StudentsTableDarkPreview() = StudentsTablePreview(darkTheme = true, uiState = StudentsPreviewData.lenaOpen)

@Preview(widthDp = 300, heightDp = 400)
@Composable
private fun StudentsTableNarrowNoMatchPreview() = StudentsTablePreview(darkTheme = false, uiState = StudentsPreviewData.noMatch)
