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
 * A pushed ClassRoute at desktop width (the class was opened in a narrow window that was then widened): the rail is
 * hidden on non-tab routes, so the Back in the title is the route's only way back, also when the class is
 * missing. The Classes tab's pane (ClassPane, board 61) has no Back.
 */
@Composable
internal fun ClassRouteDesktopContent(
    uiState: ClassUIState,
    onBack: () -> Unit,
    onCommand: (ClassCommand) -> Unit,
    onCopyToNewClass: () -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ClassDesktopContent(
        uiState = uiState,
        onCommand = onCommand,
        onCopyToNewClass = onCopyToNewClass,
        onOpenEvaluation = onOpenEvaluation,
        modifier = modifier,
        onBack = onBack,
    )
}

@Composable
private fun ClassRouteDesktopContentPreview(darkTheme: Boolean, uiState: ClassUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ClassRouteDesktopContent(uiState = uiState, onBack = {}, onCommand = {}, onCopyToNewClass = {}, onOpenEvaluation = {})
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
