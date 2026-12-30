package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.entities.features.rubric.editor.OtherDeviceNote

/**
 * What can still be undone on a screen, and the [note] about another device that nobody could read yet. A tap on another tab
 * takes the screen and its snackbar away before the message could be read, so it is kept here and offered again when the
 * screen comes back. It belongs to the route: leaving the screen with Back forgets it.
 */
internal class PendingUndos : ViewModel() {
    var criteria by mutableStateOf<CriteriaUndo?>(null)
    var gradeScale by mutableStateOf<EditRubricUIEvent.ScaleChanged?>(null)
    var note by mutableStateOf<OtherDeviceNote?>(null)
}

/** Not from Koin: it only holds state and needs nothing injected. Previews have no route. */
@Composable
internal fun rememberPendingUndos(): PendingUndos =
    if (LocalViewModelStoreOwner.current == null) remember { PendingUndos() } else viewModel { PendingUndos() }
