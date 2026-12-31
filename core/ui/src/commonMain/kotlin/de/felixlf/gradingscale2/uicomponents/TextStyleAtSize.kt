package de.felixlf.gradingscale2.uicomponents

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** The style at [sizeSp] with em-based line height and letter spacing, so both shrink with the text (§2.8). */
fun TextStyle.atSize(sizeSp: Float): TextStyle {
    val baseSp = fontSize.value
    fun TextUnit.relative(): TextUnit = if (isSp) (value / baseSp).em else this
    return copy(fontSize = sizeSp.sp, lineHeight = lineHeight.relative(), letterSpacing = letterSpacing.relative())
}
