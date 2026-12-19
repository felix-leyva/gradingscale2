package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Largest step from [maxFontSize] down to [minFontSize] whose layout fits, so text inside fixed geometry (the pie
 * hole) shrinks instead of ellipsizing. Unlike `TextAutoSize.StepBased`, a cut line also counts as overflow when the
 * platform does not mark it as ellipsized: Skiko (desktop, web) reports `didOverflowHeight` but never
 * `isLineEllipsized`, so `StepBased` + `TextOverflow.Ellipsis` never shrank there. At [minFontSize] the caller's
 * overflow (ellipsis) applies.
 */
internal data class FitToBoundsTextAutoSize(
    private val minFontSize: TextUnit,
    private val maxFontSize: TextUnit,
    private val stepSize: TextUnit,
) : TextAutoSize {
    init {
        require(minFontSize.isSp && maxFontSize.isSp && stepSize.isSp) { "Font sizes must be in sp" }
        require(stepSize.value > 0f) { "stepSize must be positive" }
        require(minFontSize.value <= maxFontSize.value) { "minFontSize must not exceed maxFontSize" }
    }

    /** Largest first; always ends with [minFontSize] even when the step does not divide the range. */
    val candidateFontSizes: List<TextUnit> = generateSequence(maxFontSize.value) { size -> size - stepSize.value }
        .takeWhile { size -> size > minFontSize.value }
        .map { size -> size.sp }
        .plus(minFontSize)
        .toList()

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        candidateFontSizes.firstOrNull { fontSize -> !performLayout(constraints, text, fontSize).overflows() } ?: minFontSize
}

private fun TextLayoutResult.overflows(): Boolean =
    didOverflowWidth || didOverflowHeight || (lineCount > 0 && isLineEllipsized(lineCount - 1))
