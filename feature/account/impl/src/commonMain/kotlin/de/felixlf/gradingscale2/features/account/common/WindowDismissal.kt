package de.felixlf.gradingscale2.features.account.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.entities.features.account.common.CallState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Closing an account window hides it at once but is answered only when no call is running, so that the ViewModel, and with
 * it the call, stays alive until then.
 */
@Stable
internal class WindowDismissal(requested: MutableState<Boolean>, private val onDismiss: () -> Unit) {
    var isRequested by requested
        private set

    private var isAnswered = false

    fun request() {
        isRequested = true
    }

    /** The call that was waited for ended with something to read. */
    internal fun reopen() {
        isRequested = false
    }

    /** Only the first answer counts, also when the work of the window finishes in the meantime. */
    fun answer(close: () -> Unit = onDismiss) {
        if (isAnswered) return
        isAnswered = true
        close()
    }
}

/**
 * A wait for the browser would keep a call open for minutes, so a dismiss ends it with [onCancelBrowser]. With [mustReopen]
 * after the call the window shows again instead of being answered.
 */
@Composable
internal fun rememberWindowDismissal(
    callState: StateFlow<CallState>,
    onCancelBrowser: () -> Unit,
    onDismiss: () -> Unit,
    mustReopen: () -> Boolean = { false },
): WindowDismissal {
    val requested = rememberSaveable { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentMustReopen by rememberUpdatedState(mustReopen)
    val dismissal = remember { WindowDismissal(requested, onDismiss = { currentOnDismiss() }) }
    LaunchedEffect(callState, dismissal.isRequested) {
        if (dismissal.isRequested) {
            // Also a wait which has not started yet.
            val state = callState.first { !it.isBusy || it.browserCode != null }
            if (state.browserCode != null) onCancelBrowser()
            callState.first { !it.isBusy }
            if (currentMustReopen()) dismissal.reopen() else dismissal.answer()
        }
    }
    return dismissal
}
