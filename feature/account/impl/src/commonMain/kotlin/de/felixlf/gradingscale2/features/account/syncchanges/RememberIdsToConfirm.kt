package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState

/**
 * What "OK to all" may mark now. The list as it was first read counts as a whole: the button is last, so the way to it leads
 * past those lines. What arrives later counts only once its line was on screen, because it can appear above a teacher who is
 * already at the bottom. Composed is not enough: a lazy list also composes lines which it never draws.
 */
@Composable
internal fun rememberIdsToConfirm(uiState: SyncChangesUIState, listState: LazyListState): Set<Long> {
    // Saved like the scroll position, or a restored list at the bottom would take what arrived above it for seen.
    var shown by rememberSaveable { mutableStateOf<LongArray?>(null) }
    val current by rememberUpdatedState(uiState)
    LaunchedEffect(listState) {
        snapshotFlow { current to listState.layoutInfo.visibleItemsInfo.map { it.key } }.collect { (state, onScreen) ->
            if (!state.isLoaded) return@collect
            val before = shown?.toSet() ?: state.idsToConfirm
            shown = (before + state.idsOfLines(onScreen.toSet())).toLongArray()
        }
    }
    val known = shown?.toSet() ?: return uiState.idsToConfirm
    return uiState.idsToConfirm.filter { it in known }.toSet()
}

private fun SyncChangesUIState.idsOfLines(keys: Set<Any>): Set<Long> =
    changes.filter { it.listKey() in keys }.flatMap { it.idsToConfirm }.toSet()
