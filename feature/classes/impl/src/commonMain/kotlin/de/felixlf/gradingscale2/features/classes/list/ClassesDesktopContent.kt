package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.detail.ClassDesktopContent
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Desktop Classes (boards 61/69): header, left navigation and a right pane. Stateless: the pane is a slot, so previews
 * and renders pass stateless bodies and only ClassesScreen passes the stateful panes. The snackbar host sits
 * bottom-start in this Box, not in a Scaffold slot (a Scaffold centres its snackbar).
 */
@Composable
internal fun ClassesDesktopContent(
    uiState: ClassesUIState,
    isArchivedExpanded: Boolean,
    onSelect: (ClassesSelection) -> Unit,
    onToggleArchived: () -> Unit,
    onNewClass: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    detailPane: @Composable (selection: ClassesSelection) -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ClassesDesktopHeader(isLoading = uiState.isLoading, onNewClass = onNewClass)
            Row(modifier = Modifier.weight(1f)) {
                ClassesDesktopNav(
                    uiState = uiState,
                    isArchivedExpanded = isArchivedExpanded,
                    onSelect = onSelect,
                    onToggleArchived = onToggleArchived,
                    modifier = Modifier.width(260.dp),
                )
                VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (!uiState.isLoading) detailPane(uiState.selection)
                }
            }
        }
        Box(modifier = Modifier.align(Alignment.BottomStart)) { snackbarHost() }
    }
}

@Composable
private fun ClassesDesktopContentPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassesDesktopContent(
            uiState = ClassesPreviewData.classes,
            isArchivedExpanded = false,
            onSelect = {},
            onToggleArchived = {},
            onNewClass = {},
        ) {
            ClassDesktopContent(
                uiState = ClassesPreviewData.classNineB,
                onCommand = {},
                onExportGrades = {},
                onCopyToNewClass = {},
                onOpenStudent = {},
                onOpenEvaluation = {},
            )
        }
    }
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun ClassesDesktopContentLightPreview() = ClassesDesktopContentPreview(darkTheme = false)

@Preview(widthDp = 840, heightDp = 800)
@Composable
private fun ClassesDesktopContentDarkPreview() = ClassesDesktopContentPreview(darkTheme = true)
