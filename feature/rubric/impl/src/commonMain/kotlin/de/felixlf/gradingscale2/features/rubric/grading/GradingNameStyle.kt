package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import de.felixlf.gradingscale2.uicomponents.adaptive.currentContentWidth
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import kotlin.math.ceil

private const val LONG_NAME_MAX_LINES = 3

/** 28 sp at the full size. */
private val NAME_LINE_HEIGHT = (28f / 22f).em

/** Back + title are at least this wide, else previous / next get a line of their own. */
internal val TITLE_MIN_WIDTH = 180.dp

private val HEADER_PADDING = listOf(4.dp, 4.dp)
private val SWITCH_BUTTONS = listOf(48.dp, 48.dp)

/** What the title holds besides the name: back, its own padding on both sides, a gap and the chevron. */
private val TITLE_EXTRAS = listOf(48.dp, 4.dp, 4.dp, 4.dp, 20.dp)

@Composable
internal fun gradingNameStyle(size: TextUnit): TextStyle = MaterialTheme.typography.titleLarge.merge(
    TextStyle(fontFamily = FontFamily.Serif, fontSize = size, lineHeight = NAME_LINE_HEIGHT, fontWeight = FontWeight.Normal),
)

/** Measured before the layout, because the answer also decides where previous / next go. */
@Composable
internal fun gradingNameFit(name: String): GradingNameFit {
    val nameWidth = gradingNameWidth()
    val small = measureName(name, GradingNameFit.WideWord.fontSize, nameWidth)
    val full = measureName(name, GradingNameFit.Normal.fontSize, nameWidth)
    return when {
        small.lineCount > LONG_NAME_MAX_LINES -> GradingNameFit.VeryLong
        canTitleBeBesideButtons() && !full.fitsWords() && small.fitsWords() -> GradingNameFit.WideWord
        else -> GradingNameFit.Normal
    }
}

/** What the header leaves for the name, in pixels: beside previous / next, or alone when those need their own row. */
@Composable
internal fun gradingNameWidth(): Int {
    val beside = if (canTitleBeBesideButtons()) SWITCH_BUTTONS else emptyList()
    return widthWithout(HEADER_PADDING + beside + TITLE_EXTRAS).coerceAtLeast(0)
}

@Composable
private fun canTitleBeBesideButtons(): Boolean {
    val titleMinWidth = fontScaledSize(TITLE_MIN_WIDTH)
    return widthWithout(HEADER_PADDING + SWITCH_BUTTONS) >= with(LocalDensity.current) { titleMinWidth.roundToPx() }
}

/** Rounds each part like the layout does. Their sum rounded once is some pixels off, enough to split a word. */
@Composable
private fun widthWithout(parts: List<Dp>): Int {
    val width = currentContentWidth()
    return with(LocalDensity.current) { width.roundToPx() - parts.sumOf { it.roundToPx() } }
}

@Composable
internal fun measureName(name: String, size: TextUnit, width: Int): TextLayoutResult =
    rememberTextMeasurer().measure(text = name, style = gradingNameStyle(size), constraints = Constraints(maxWidth = width))

/** Rounded up like the width that the header's row asks for. */
internal fun TextLayoutResult.fitsWords(): Boolean =
    ceil(multiParagraph.intrinsics.minIntrinsicWidth) <= layoutInput.constraints.maxWidth
