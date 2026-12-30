package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** The marked elements that are on the screen now. Everything it answers is snapshot state. */
@Stable
class CoachMarkAnchors {
    private val anchors = mutableStateListOf<CoachMarkAnchor>()

    /** Being scrolled out of view does not count against it: the mark scrolls it back. */
    fun isPlaced(target: CoachMarkTarget): Boolean = readyAnchorsOf(target).isNotEmpty()

    internal fun add(anchor: CoachMarkAnchor) {
        anchors.add(anchor)
    }

    internal fun remove(anchor: CoachMarkAnchor) {
        anchors.remove(anchor)
    }

    /** One frame around all elements of the target; null if none is there. */
    internal fun boundsInRoot(target: CoachMarkTarget): Rect? =
        readyAnchorsOf(target).mapNotNull { it.readyBounds() }.reduceOrNull(::enclosing)

    /** From the last to the first, so that the first one is in view if they do not fit together. */
    internal suspend fun bringIntoView(target: CoachMarkTarget) =
        readyAnchorsOf(target).sortedByDescending { it.boundsInRoot?.top }.forEach { bringIntoView(it) }

    /** Another scroll cancels this one with an exception although nobody cancelled the caller: the mark shows anyway. */
    private suspend fun bringIntoView(anchor: CoachMarkAnchor) = try {
        anchor.bringIntoView()
    } catch (_: CancellationException) {
        currentCoroutineContext().ensureActive()
    }

    private fun readyAnchorsOf(target: CoachMarkTarget) = anchors.filter { it.target == target && it.readyBounds() != null }

    private fun enclosing(one: Rect, other: Rect) = Rect(
        left = minOf(one.left, other.left),
        top = minOf(one.top, other.top),
        right = maxOf(one.right, other.right),
        bottom = maxOf(one.bottom, other.bottom),
    )
}
