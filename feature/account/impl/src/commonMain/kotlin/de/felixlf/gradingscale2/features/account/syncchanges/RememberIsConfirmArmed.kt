package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay

private const val ARM_DELAY_MILLIS = 500L

/**
 * False for a moment each time the caller enters the screen. "Delete" appears where the finger is which asked for it, so the
 * second tap of a double tap would delete. Never saved: a question which comes back after a restore waits again.
 */
@Composable
internal fun rememberIsConfirmArmed(): Boolean {
    val isArmed by produceState(initialValue = false) {
        delay(ARM_DELAY_MILLIS)
        value = true
    }
    return isArmed
}
