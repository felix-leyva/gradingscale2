package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.coach_mark_calculator_inputs
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Marks the place of the cut-out for tests; it is empty when there is none. */
const val COACH_MARK_CUT_OUT_TAG = "coachMarkCutOut"

private const val DARKNESS = 0.67f
private val CUT_OUT_CORNER = 12.dp
private val RING_WIDTH = 3.dp
private val BUBBLE_WIDTH = 290.dp
private val BUBBLE_GAP = 12.dp
private val BUBBLE_MARGIN = 8.dp

/**
 * Darkens everything except [cutOut] and puts [bubble] beside it, or in the middle if there is no cut-out. It covers the whole
 * window and takes every tap: only what is in the bubble answers. No popup, because a popup is a window of its own, whose
 * place, keyboard and Back differ between the platforms.
 */
@Composable
internal fun CoachMarkOverlay(cutOut: () -> Rect?, modifier: Modifier = Modifier, bubble: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val darkness = colors.scrim.copy(alpha = DARKNESS)
    // The ring stands on the dark layer in both themes, so it needs the light one of the two.
    val ring = if (colors.surface.luminance() > 0.5f) colors.inversePrimary else colors.primary
    val safeDrawing = WindowInsets.safeDrawing
    Layout(
        // It handles no tap, but as the topmost element that listens to them it keeps them from the screen below.
        modifier = modifier.fillMaxSize().pointerInput(Unit) {}.drawBehind { drawDarkness(cutOut(), darkness, ring) },
        content = {
            Box(Modifier.testTag(COACH_MARK_CUT_OUT_TAG))
            Box(propagateMinConstraints = true) { bubble() }
        },
    ) { (cutOutMeasurable, bubbleMeasurable), constraints ->
        val size = IntSize(constraints.maxWidth, constraints.maxHeight)
        val clear = cutOut()?.roundToIntRect()
        val safeArea = safeDrawing.safeArea(this, layoutDirection, size)
        val bubbleWidth = (BUBBLE_WIDTH * fontScale.coerceAtLeast(1f)).roundToPx().coerceAtMost(safeArea.width)
        val placedBubble = bubbleMeasurable.measure(
            Constraints(minWidth = bubbleWidth, maxWidth = bubbleWidth, maxHeight = safeArea.height),
        )
        val placedCutOut = cutOutMeasurable.measure(Constraints.fixed(clear?.width ?: 0, clear?.height ?: 0))
        val bubbleSize = IntSize(placedBubble.width, placedBubble.height)
        val position = clear?.let { placeCoachMarkBubble(it, bubbleSize, safeArea, BUBBLE_GAP.roundToPx()) }
            ?: (safeArea.center - bubbleSize.center)
        layout(size.width, size.height) {
            clear?.let { placedCutOut.place(it.topLeft) }
            placedBubble.place(position)
        }
    }
}

private fun WindowInsets.safeArea(density: Density, layoutDirection: LayoutDirection, size: IntSize): IntRect {
    val margin = with(density) { BUBBLE_MARGIN.roundToPx() }
    val left = getLeft(density, layoutDirection) + margin
    val top = getTop(density) + margin
    return IntRect(
        left = left,
        top = top,
        right = (size.width - getRight(density, layoutDirection) - margin).coerceAtLeast(left),
        bottom = (size.height - getBottom(density) - margin).coerceAtLeast(top),
    )
}

private fun DrawScope.drawDarkness(cutOut: Rect?, darkness: Color, ring: Color) {
    val corner = CornerRadius(CUT_OUT_CORNER.toPx())
    val path = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(0f, 0f, size.width, size.height))
        cutOut?.let { addRoundRect(RoundRect(it, corner)) }
    }
    drawPath(path, darkness)
    cutOut?.let {
        val ringWidth = RING_WIDTH.toPx()
        val outline = it.inflate(ringWidth / 2)
        drawRoundRect(ring, outline.topLeft, outline.size, corner, Stroke(ringWidth))
    }
}

@Composable
private fun CoachMarkOverlayPreviewContent(isDark: Boolean) = AppTheme(darkTheme = isDark) {
    CoachMarkOverlay(cutOut = { Rect(40f, 60f, 400f, 180f) }) {
        CoachMarkBubble(stringResource(Res.string.coach_mark_calculator_inputs), step = 1, stepCount = 3, onNext = {}, onClose = {})
    }
}

@Preview(widthDp = 400, heightDp = 480, showBackground = true)
@Composable
private fun CoachMarkOverlayPreview() = CoachMarkOverlayPreviewContent(isDark = false)

@Preview(widthDp = 400, heightDp = 480, showBackground = true)
@Composable
private fun CoachMarkOverlayDarkPreview() = CoachMarkOverlayPreviewContent(isDark = true)
