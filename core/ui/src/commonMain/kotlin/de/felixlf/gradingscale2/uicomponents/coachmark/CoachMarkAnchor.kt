package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

/** One marked element while it is on the screen. */
@Stable
internal class CoachMarkAnchor(
    target: CoachMarkTarget,
    isReady: Boolean,
    val bringIntoView: suspend () -> Unit,
) {
    var target by mutableStateOf(target)
    var isReady by mutableStateOf(isReady)

    /** Its whole size in the root, also what is scrolled away; null while it has no place. */
    var boundsInRoot by mutableStateOf<Rect?>(null)

    /** Null also while the element is there without content, like a selector whose scales are still loading. */
    fun readyBounds(): Rect? = boundsInRoot?.takeIf { isReady && !it.isEmpty }
}
