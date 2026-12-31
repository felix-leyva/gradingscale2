package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * A pushed ClassRoute at desktop width: it was opened in a narrower window that was then widened. It is a screen above
 * the list and not its pane, so its title has a Back, also when the class is missing. The list's pane (ClassPane, board
 * 61) has none.
 */
@Composable
internal fun ClassRouteDesktopContent(
    uiState: ClassUIState,
    onBack: () -> Unit,
    onCommand: (ClassCommand) -> Unit,
    onExportGrades: () -> Unit,
    onCopyToNewClass: () -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ClassDesktopContent(
        uiState = uiState,
        onCommand = onCommand,
        onExportGrades = onExportGrades,
        onCopyToNewClass = onCopyToNewClass,
        onOpenStudent = onOpenStudent,
        onOpenEvaluation = onOpenEvaluation,
        modifier = modifier,
        onBack = onBack,
    )
}

@Composable
private fun ClassRouteDesktopContentPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassRouteDesktopContent(
            uiState = uiState,
            onBack = {},
            onCommand = {},
            onExportGrades = {},
            onCopyToNewClass = {},
            onOpenStudent = {},
            onOpenEvaluation = {},
        )
    }
}

@Preview(widthDp = 840, heightDp = 800)
@Composable
private fun ClassRouteDesktopContentLightPreview() = ClassRouteDesktopContentPreview(
    darkTheme = false,
    uiState = ClassesPreviewData.classNineB,
)

@Preview(widthDp = 840, heightDp = 300)
@Composable
private fun ClassRouteDesktopContentMissingDarkPreview() = ClassRouteDesktopContentPreview(
    darkTheme = true,
    uiState = ClassesPreviewData.missing,
)
