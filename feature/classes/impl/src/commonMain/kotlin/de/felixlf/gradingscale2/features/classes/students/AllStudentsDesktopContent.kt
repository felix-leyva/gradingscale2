package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Desktop All students (board 65): search (max 420 dp) with the note beside it, then the students table and the student
 * panel. Side by side when both fit ([StudentsPaneWidths]); otherwise the panel drops below the table, as the canvas'
 * flex-wrap does (DesktopClasses L156–174). Stateless: rendered inside AllStudentsPane, or under a Back on an
 * AllStudentsRoute at desktop width.
 */
@Composable
internal fun AllStudentsDesktopContent(
    uiState: AllStudentsUIState,
    isAddToExpanded: Boolean,
    onToggleAddTo: () -> Unit,
    onCommand: (AllStudentsCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (uiState.isLoading) return@Column
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            StudentSearchField(
                query = uiState.query,
                onQueryChange = { onCommand(AllStudentsCommand.Search(it)) },
                modifier = Modifier.widthIn(min = 240.dp, max = 420.dp),
            )
            AllStudentsNote(modifier = Modifier.widthIn(min = 240.dp).weight(1f))
        }
        StudentsTableAndPanel(
            table = { tableModifier ->
                StudentsTable(uiState = uiState, onSelect = { onCommand(AllStudentsCommand.Select(it)) }, modifier = tableModifier)
            },
            panel = { panelModifier ->
                StudentPanel(
                    uiState = uiState,
                    isAddToExpanded = isAddToExpanded,
                    onToggleAddTo = onToggleAddTo,
                    onCommand = onCommand,
                    modifier = panelModifier,
                )
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

/**
 * BoxWithConstraints is kept on purpose: whether the panel sits beside or below the table, and the stacked panel's
 * height cap, depend on the space left in composition. Both arrangements keep the lazy table's height bounded: beside,
 * it is as tall as the row; below, the panel takes at most [STACKED_PANEL_FRACTION] of the height (it scrolls itself)
 * and the table the rest.
 */
@Composable
private fun StudentsTableAndPanel(
    table: @Composable (Modifier) -> Unit,
    panel: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val panelWidth = StudentsPaneWidths.sidePanelWidth(maxWidth)
        val stackedPanelMaxHeight = maxHeight * STACKED_PANEL_FRACTION
        if (panelWidth != null) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(StudentsPaneWidths.Gap),
                verticalAlignment = Alignment.Top,
            ) {
                table(Modifier.weight(1f))
                panel(Modifier.width(panelWidth))
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(StudentsPaneWidths.Gap)) {
                // Weighted children measure last: the capped panel first, then the table wraps its rows in what is left.
                table(Modifier.fillMaxWidth().weight(1f, fill = false))
                panel(Modifier.fillMaxWidth().heightIn(max = stackedPanelMaxHeight))
            }
        }
    }
}

private const val STACKED_PANEL_FRACTION = 0.6f

@Composable
private fun AllStudentsDesktopContentPreview(darkTheme: Boolean, uiState: AllStudentsUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        AllStudentsDesktopContent(uiState = uiState, isAddToExpanded = false, onToggleAddTo = {}, onCommand = {})
    }
}

@Preview(widthDp = 1020, heightDp = 740)
@Composable
private fun AllStudentsDesktopContentLightPreview() = AllStudentsDesktopContentPreview(
    darkTheme = false,
    uiState = StudentsPreviewData.lenaOpen,
)

@Preview(widthDp = 1020, heightDp = 740)
@Composable
private fun AllStudentsDesktopContentDarkPreview() = AllStudentsDesktopContentPreview(
    darkTheme = true,
    uiState = StudentsPreviewData.lenaOpen,
)

/** Narrower than table min + gap + panel min: the panel drops below the table. */
@Preview(widthDp = 580, heightDp = 740)
@Composable
private fun AllStudentsDesktopContentStackedPreview() = AllStudentsDesktopContentPreview(
    darkTheme = false,
    uiState = StudentsPreviewData.lenaOpen,
)
