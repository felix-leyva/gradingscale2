package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The All students route (phone; a pushed route at desktop width shows the desktop body under a Back). Owns its
 * snackbar host (on the phone it moves into the open student sheet) and the "Add to a class" expansion (view state,
 * reset for each student); the sheet and the delete confirmation follow the UIModel's state.
 */
@Composable
internal fun AllStudentsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AllStudentsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentAdaptiveLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    var isAddToExpanded by rememberSaveable(uiState.selectedStudentId) { mutableStateOf(false) }
    val toggleAddTo = { isAddToExpanded = !isAddToExpanded }
    val back = dropUnlessResumed(block = onBack)
    val phoneSnackbarHost: @Composable () -> Unit = { AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState) }
    if (layout == AdaptiveLayout.Phone) {
        AllStudentsPhoneContent(
            uiState = uiState,
            onCommand = viewModel::sendCommand,
            onBack = back,
            modifier = modifier,
            // One visible host: while the student sheet is open, it is the sheet's.
            snackbarHost = { if (uiState.selected == null) phoneSnackbarHost() },
        )
    } else {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                AllStudentsRouteDesktopContent(
                    uiState = uiState,
                    isAddToExpanded = isAddToExpanded,
                    onToggleAddTo = toggleAddTo,
                    onBack = back,
                    onCommand = viewModel::sendCommand,
                )
                AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomStart))
            }
        }
    }
    StudentWindows(
        student = uiState.selected,
        layout = layout,
        isAddToExpanded = isAddToExpanded,
        onToggleAddTo = toggleAddTo,
        onCommand = viewModel::sendCommand,
        snackbarHost = phoneSnackbarHost,
    )
}
