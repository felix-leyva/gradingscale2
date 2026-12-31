package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private const val SIZE_STEP = 0.5f

/**
 * The largest size at which a badge text (grade name, total weight) is neither cut nor broken inside a word; at [minSize]
 * the text's own overflow applies. `TextAutoSize.StepBased` cannot do this: with an ellipsis it only asks
 * `isLineEllipsized`, which stays false on desktop and web (#7).
 */
internal data class BadgeTextAutoSize(private val minSize: TextUnit, private val maxSize: TextUnit) : TextAutoSize {
    init {
        require(minSize.isSp && maxSize.isSp) { "sizes are in sp" }
    }

    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        generateSequence(maxSize.value) { it - SIZE_STEP }
            .takeWhile { it > minSize.value }
            .map { it.sp }
            .firstOrNull { performLayout(constraints, text, it).fits(text.text) }
            ?: minSize
}

private fun TextLayoutResult.fits(text: String): Boolean =
    !hasVisualOverflow && !isLineEllipsized(lineCount - 1) && (0 until lineCount - 1).none { splitsWord(text, getLineEnd(it)) }

/** A colon or a "+" belongs to its word too, so only a space or a hyphen may end a line. */
private fun splitsWord(text: String, lineEnd: Int): Boolean =
    lineEnd in 1 until text.length && !text[lineEnd - 1].isWhitespace() && text[lineEnd - 1] != '-' && !text[lineEnd].isWhitespace()
