package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private val MIN_FONT_SIZE = 8.sp
private val FONT_SIZE_STEP = 0.5.sp

/**
 * A number with its unit: always on one line and complete. Where even the whole width is too narrow, the font shrinks.
 * No ellipsis here: with one, `StepBased` never shrinks on desktop and web (#7).
 */
@Composable
internal fun WholeLineText(text: String, style: TextStyle, color: Color) {
    Text(
        text = text,
        // In em, so that the line gets lower with the font.
        style = style.copy(lineHeight = (style.lineHeight.value / style.fontSize.value).em),
        color = color,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = MIN_FONT_SIZE, maxFontSize = style.fontSize, stepSize = FONT_SIZE_STEP),
    )
}
