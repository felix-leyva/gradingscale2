package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos

/**
 * Provided around a window that opens in place of another one. Two windows cannot be swapped in one step: the old one has
 * to stay until the new one is drawn, or the screen behind shows undimmed in between (#472). Not null means: a window
 * appears at once, already open, and calls this when it is on screen, so that the old one can close.
 */
val LocalWindowTakeover: ProvidableCompositionLocal<(() -> Unit)?> = compositionLocalOf { null }

/** True for a window that replaces another one. It stays true for that window, also after a rotation. */
@Composable
internal fun rememberTakesOver(): Boolean {
    val takeover by rememberUpdatedState(LocalWindowTakeover.current)
    val takesOver = rememberSaveable { takeover != null }
    if (takesOver) {
        LaunchedEffect(Unit) {
            // The first frame only starts to draw the new window; at the second Android shows it. Elsewhere a dialog still
            // fades in then, but over the old one's place with about the same dimming.
            withFrameNanos {}
            withFrameNanos {}
            takeover?.invoke()
        }
    }
    return takesOver
}
