package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.grading.fitsWords

private val SIZE_STEP = 0.5.dp

/**
 * For text in a box that does not grow with the font scale: the largest size at which nothing is cut and no word is
 * split. [maxFontSize] grows with the font scale up to [maxFontScale]; [minSize] does not grow, and there the text's own
 * overflow applies. The line height must be in em, so that it shrinks with the text.
 *
 * `TextAutoSize.StepBased` cannot do this: with an ellipsis it only asks `isLineEllipsized`, which stays false on desktop
 * and web. The font scale is read here because Compose keeps the first `autoSize` of a text that is already shown.
 */
internal data class FitToBoundsTextAutoSize(
    private val minSize: Dp,
    private val maxFontSize: TextUnit,
    private val maxFontScale: Float,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        candidateSizes(density = this)
            .first { size -> size == minSize || performLayout(constraints, text, size.toSp()).fits() }
            .toSp()

    /** Largest first, and always with [minSize] at the end, also when the steps do not meet it. */
    fun candidateSizes(density: Density): List<Dp> {
        val maxSize = minOf(with(density) { maxFontSize.toDp() }, maxFontSize.value.dp * maxFontScale)
        return generateSequence(maxSize) { size -> size - SIZE_STEP }.takeWhile { size -> size > minSize }.toList() + minSize
    }
}

private fun TextLayoutResult.fits(): Boolean = !hasVisualOverflow && !isLineEllipsized(lineCount - 1) && fitsWords()
