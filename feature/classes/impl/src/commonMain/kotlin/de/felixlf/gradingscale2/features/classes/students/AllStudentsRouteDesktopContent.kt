package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_all_students
import de.felixlf.gradingscale2.core.ui.resources.classes_back_cd
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsUIState
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleWithContext
import org.jetbrains.compose.resources.stringResource

/**
 * A pushed AllStudentsRoute at desktop width (opened in a narrow window that was then widened): the rail is hidden on
 * deeper routes, so this Back + title above the desktop body is the route's only way back. The list's pane
 * (board 65) has neither.
 */
@Composable
internal fun AllStudentsRouteDesktopContent(
    uiState: AllStudentsUIState,
    isAddToExpanded: Boolean,
    onToggleAddTo: () -> Unit,
    onBack: () -> Unit,
    onCommand: (AllStudentsCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        // 12 dp + the 48 dp target's 12 dp inset puts the arrow on the body's 24 dp content edge.
        Row(modifier = Modifier.padding(start = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.classes_back_cd))
            }
            TitleWithContext(
                title = stringResource(Res.string.classes_all_students),
                context = null,
                layout = AdaptiveLayout.Desktop,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        AllStudentsDesktopContent(
            uiState = uiState,
            isAddToExpanded = isAddToExpanded,
            onToggleAddTo = onToggleAddTo,
            onCommand = onCommand,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun AllStudentsRouteDesktopContentPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.background) {
        AllStudentsRouteDesktopContent(
            uiState = StudentsPreviewData.lenaOpen,
            isAddToExpanded = false,
            onToggleAddTo = {},
            onBack = {},
            onCommand = {},
        )
    }
}
