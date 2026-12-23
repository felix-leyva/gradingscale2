package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_class_back_cd
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * A pushed ClassRoute at desktop width. This is the normal case in windows of 840 to 919 dp: beside the rail the
 * Classes tab has the phone layout and pushes the class, and without the rail the class has room for the desktop layout.
 * It also appears when a narrower window was widened. The rail is hidden on non-tab routes, so this Back above the
 * desktop body is the route's only way back, also when the class is missing. The Classes tab's pane (ClassPane, board
 * 61) has no Back.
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
    Column(modifier = modifier.fillMaxSize()) {
        // 12 dp + the 48 dp target's 12 dp inset puts the arrow on the body's 24 dp content edge.
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 12.dp, top = 12.dp).size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.classes_class_back_cd))
        }
        ClassDesktopContent(
            uiState = uiState,
            onCommand = onCommand,
            onCopyToNewClass = onCopyToNewClass,
            onOpenEvaluation = onOpenEvaluation,
            modifier = Modifier.weight(1f),
        )
    }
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
