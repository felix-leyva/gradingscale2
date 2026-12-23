package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize

/** Measured at normal text: from 386 dp "88.88% 15" fits beside the labels in full size, with the desktop's wider fonts. */
private val FULL_SIZE_MIN_WINDOW_WIDTH = 390.dp

/** In a narrower window: "88.88" + "2" and "88.8" + "15" still fit in full size. */
private const val FULL_SIZE_MAX_CHARS = 6

/** The shipped scales have grades of at most three characters ("G2+"); anything longer is an own name. */
private const val BIG_GRADE_MAX_CHARS = 2
private const val SHIPPED_GRADE_MAX_CHARS = 3
private val OWN_GRADE_NAME_MAX_WIDTH = 84.dp
private const val OWN_GRADE_NAME_MAX_LINES = 3

/** What a row of the bar holds besides percent and grade: its padding, the chevron and two gaps. */
private val VALUES_ROW_EXTRAS = (20 + 16 + 20 + 2 * 16).dp

/** Text sizes and widths of [GradingResultBar]. */
internal data class GradingResultSizes(
    val labelMinWidth: Dp,
    val valueSpacing: Dp,
    val percentStyle: TextStyle,
    val gradeStyle: TextStyle,
    val gradeMaxWidth: Dp = Dp.Unspecified,
    val gradeMaxLines: Int = 1,
)

/**
 * The only place that makes the result smaller, for two reasons: on a narrow phone a second row would take the room of a
 * criterion (issue #68, AC-4), and an own grade name that is wider than the bar would be cut at any width. To switch the
 * first one off, drop its line here.
 */
@Composable
internal fun gradingResultSizes(result: GradingResultSummary): GradingResultSizes {
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val full = fullSizes()
    return when {
        windowWidth < FULL_SIZE_MIN_WINDOW_WIDTH -> narrowSizes(result, full)
        result.hasOwnGradeName && valuesWidth(result, full) > windowWidth -> full.withSmallGradeName()
        else -> full
    }
}

private val GradingResultSummary.hasOwnGradeName: Boolean get() = gradeBadgeText.orEmpty().length > SHIPPED_GRADE_MAX_CHARS

@Composable
private fun fullSizes() = GradingResultSizes(
    labelMinWidth = fontScaledSize(140.dp),
    valueSpacing = 16.dp,
    percentStyle = resultPercentStyle(),
    gradeStyle = bigGradeStyle(),
)

@Composable
private fun narrowSizes(result: GradingResultSummary, full: GradingResultSizes): GradingResultSizes {
    val gradeLength = result.gradeBadgeText.orEmpty().length
    val isWide = result.percentText.orEmpty().length + gradeLength > FULL_SIZE_MAX_CHARS
    val narrow = full.copy(
        labelMinWidth = fontScaledSize(124.dp),
        valueSpacing = if (isWide) 8.dp else full.valueSpacing,
        percentStyle = if (isWide) full.percentStyle.merge(TextStyle(fontSize = 16.sp, lineHeight = 20.sp)) else full.percentStyle,
    )
    return when {
        result.hasOwnGradeName -> narrow.withSmallGradeName()
        gradeLength > BIG_GRADE_MAX_CHARS ->
            narrow.copy(gradeStyle = full.gradeStyle.merge(TextStyle(fontSize = 28.sp, lineHeight = 32.sp)))
        else -> narrow
    }
}

@Composable
private fun GradingResultSizes.withSmallGradeName() = copy(
    gradeStyle = gradeStyle.merge(TextStyle(fontSize = 14.sp, lineHeight = 20.sp)),
    gradeMaxWidth = fontScaledSize(OWN_GRADE_NAME_MAX_WIDTH),
    gradeMaxLines = OWN_GRADE_NAME_MAX_LINES,
)

/** The whole width of a bar whose values have a row of their own. */
@Composable
private fun valuesWidth(result: GradingResultSummary, sizes: GradingResultSizes): Dp {
    val textMeasurer = rememberTextMeasurer()
    val widthOf = { text: String, style: TextStyle -> textMeasurer.measure(text, style, softWrap = false, maxLines = 1).size.width }
    val textWidth = widthOf(resultPercentText(result.percentText), sizes.percentStyle) +
        widthOf(result.gradeBadgeText.orEmpty(), sizes.gradeStyle)
    return with(LocalDensity.current) { textWidth.toDp() } + VALUES_ROW_EXTRAS
}
