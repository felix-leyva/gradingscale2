package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit

/**
 * One smaller size for a name that needs more than [maxLinesAtNormalSize] lines. It may still take as many lines as it
 * wants: at normal text a student's name is never cut, but at full size a very long one leaves a small phone too little
 * room for the criteria. The line height must be in em, so that it shrinks with the text.
 */
internal data class LongNameTextAutoSize(
    private val normalSize: TextUnit,
    private val longNameSize: TextUnit,
    private val maxLinesAtNormalSize: Int,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        if (performLayout(constraints, text, normalSize).lineCount <= maxLinesAtNormalSize) normalSize else longNameSize
}
