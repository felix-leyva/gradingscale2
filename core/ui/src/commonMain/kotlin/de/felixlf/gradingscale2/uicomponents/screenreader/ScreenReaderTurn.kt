package de.felixlf.gradingscale2.uicomponents.screenreader

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * TalkBack waits 550 ms after a window or the keyboard came or went, then chooses its own focus, and drops the focus events
 * of the app until then and for another 200 ms. The rest is for the 100 ms in which Compose collects its events.
 */
private const val WINDOWS_SETTLED_MILLIS = 1_000L

/**
 * How long a title is on screen before it takes the focus, also in a window that is long open. Compose needs up to 200 ms of
 * it: it reports a focus only on a node it has reported before. The rest is a guess, not yet tried with TalkBack: on a phone,
 * a new step in the open account sheet was asked for after 200 ms and TalkBack stayed on the drag handle; steps that also
 * waited for the closing keyboard were read. In a tablet dialog and in the share sheet 200 ms was enough. It runs beside
 * the wait for windows and keyboard, so opening is not slower.
 */
private const val TITLE_ON_SCREEN_MILLIS = 1_000L

/** Null outside a modal of the app, and while no screen reader is on. */
internal val LocalScreenReaderTurn: ProvidableCompositionLocal<ScreenReaderTurn?> = staticCompositionLocalOf { null }

/** When a window may move the focus of the screen reader, so that the request is neither lost nor takes the focus from a field. */
@Stable
internal class ScreenReaderTurn {
    private var areWindowsSettled by mutableStateOf(false)
    private var hasFocus by mutableStateOf(false)

    /** True when it is time; false if something else in the modal took the focus first, usually a field. */
    suspend fun await(): Boolean {
        delay(TITLE_ON_SCREEN_MILLIS)
        return snapshotFlow {
            when {
                hasFocus -> false
                areWindowsSettled -> true
                else -> null
            }
        }.filterNotNull().first()
    }

    fun Modifier.watchFocus(): Modifier = onFocusEvent { hasFocus = it.hasFocus }

    suspend fun watchKeyboard(isKeyboardOpen: () -> Boolean) = snapshotFlow(isKeyboardOpen).collectLatest { isOpen ->
        areWindowsSettled = false
        if (!isOpen) {
            delay(WINDOWS_SETTLED_MILLIS)
            areWindowsSettled = true
        }
    }
}

/** Call it inside the window: it counts from the opening, and only there is its keyboard known. */
@Composable
internal fun rememberScreenReaderTurn(): ScreenReaderTurn? {
    if (!isScreenReaderOn()) return null
    val turn = remember { ScreenReaderTurn() }
    val keyboard by rememberUpdatedState(WindowInsets.ime)
    val density by rememberUpdatedState(LocalDensity.current)
    LaunchedEffect(turn) { turn.watchKeyboard { keyboard.getBottom(density) > 0 } }
    return turn
}
