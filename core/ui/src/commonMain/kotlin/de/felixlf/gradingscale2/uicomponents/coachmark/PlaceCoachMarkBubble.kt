package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize

/**
 * Below, above, right or left of [target], on the first side where the [bubble] fits with its [gap]; where it fits nowhere,
 * on the side where the least is missing. It never leaves [safeArea], so its buttons can always be reached.
 */
internal fun placeCoachMarkBubble(target: IntRect, bubble: IntSize, safeArea: IntRect, gap: Int): IntOffset {
    val centredX = target.center.x - bubble.width / 2
    val centredY = target.center.y - bubble.height / 2
    val sides = listOf(
        BubbleSide(IntOffset(centredX, target.bottom + gap), safeArea.bottom - target.bottom - gap - bubble.height),
        BubbleSide(IntOffset(centredX, target.top - gap - bubble.height), target.top - gap - bubble.height - safeArea.top),
        BubbleSide(IntOffset(target.right + gap, centredY), safeArea.right - target.right - gap - bubble.width),
        BubbleSide(IntOffset(target.left - gap - bubble.width, centredY), target.left - gap - bubble.width - safeArea.left),
    )
    val side = sides.firstOrNull { it.spareRoom >= 0 } ?: sides.maxBy { it.spareRoom }
    return side.position.keptIn(safeArea, bubble)
}

/** [spareRoom] is what stays free on this side, and negative if the bubble does not fit. */
private class BubbleSide(val position: IntOffset, val spareRoom: Int)

private fun IntOffset.keptIn(area: IntRect, bubble: IntSize) = IntOffset(
    x = x.coerceAtMost(area.right - bubble.width).coerceAtLeast(area.left),
    y = y.coerceAtMost(area.bottom - bubble.height).coerceAtLeast(area.top),
)
