package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState

@Composable
internal fun rememberSetAsideSelection(uiState: SyncChangesUIState): SetAsideSelection {
    val openId = rememberSaveable { mutableStateOf<Long?>(null) }
    val askedId = rememberSaveable { mutableStateOf<Long?>(null) }
    val selection = remember { SetAsideSelection(openId = openId, askedId = askedId) }
    val shown = selection.listIn(uiState)
    // A restored id waits for the stored list, which is not there at once.
    SideEffect { if (uiState.isLoaded) selection.follow(shown) }
    return selection
}
