package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.koin.compose.viewmodel.koinViewModel

/**
 * All students as the desktop pane of the list of classes (board 65). Unkeyed ViewModel in the list's store, so the search
 * and the open student survive switching to a class and back. Never hosts a snackbar (the list's screen does) and has
 * no Back (the left navigation is beside it).
 */
@Composable
internal fun AllStudentsPane(
    modifier: Modifier = Modifier,
    viewModel: AllStudentsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isAddToExpanded by rememberSaveable(uiState.selectedStudentId) { mutableStateOf(false) }
    val toggleAddTo = { isAddToExpanded = !isAddToExpanded }
    AllStudentsDesktopContent(
        uiState = uiState,
        isAddToExpanded = isAddToExpanded,
        onToggleAddTo = toggleAddTo,
        onCommand = viewModel::sendCommand,
        modifier = modifier,
    )
    StudentWindows(
        student = uiState.selected,
        layout = AdaptiveLayout.Desktop,
        isAddToExpanded = isAddToExpanded,
        onToggleAddTo = toggleAddTo,
        onCommand = viewModel::sendCommand,
    )
}
