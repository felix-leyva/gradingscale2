package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_see_calculation
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.features.rubric.components.cappedFontScaleFactor
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private const val GRADE_MAX_FONT_SCALE = 1.5f

/** "G2+", the widest grade of the shipped scales, in the serif font of the desktop, which is wider than a phone's. */
private const val USUAL_GRADE_WIDTH_EM = 2.3f
private val BAR_PADDING = PaddingValues(start = 16.dp, top = 4.dp, end = 12.dp, bottom = 4.dp)

/** Tight on purpose: "FINAL RESULT 88.88% G2+" just fits on one line of 472 dp at 200 % text. */
private val ITEM_SPACING = 8.dp

/** At normal text the line is lower than a touch target; without this the missing part would be an unpainted strip. */
private val MIN_TOUCH_HEIGHT = 48.dp

/**
 * Result bar of the compact forms: one label ("Not saved" wins over "PROVISIONAL" / "FINAL RESULT"), percent, grade and
 * chevron. "See calculation" is only spoken, as what a tap does. The values take a second line when they do not fit
 * beside the label; with [isLowWindow] a long own grade name is cut instead. The calculation shows it in full.
 */
@Composable
internal fun GradingCompactResultBar(
    result: GradingResultSummary,
    saveStatus: GradingSaveStatus,
    isLowWindow: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val openLabel = stringResource(Res.string.rubric_grading_see_calculation)
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth().semantics {
            role = Role.Button
            liveRegion = LiveRegionMode.Polite
            onClick(label = openLabel, action = null)
        },
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        val gradeStyle = compactGradeStyle()
        val usualGradeWidth = with(LocalDensity.current) { gradeStyle.fontSize.toDp() } * USUAL_GRADE_WIDTH_EM
        CompactResultLayout(
            label = { ResultStateLabel(result, saveStatus) },
            percent = {
                Text(
                    text = resultPercentText(result.percentText),
                    style = resultPercentStyle().merge(TextStyle(fontSize = 16.sp, lineHeight = 20.sp)),
                    maxLines = 1,
                )
            },
            grade = {
                Text(
                    text = result.gradeBadgeText ?: stringResource(Res.string.rubric_grading_no_value),
                    style = gradeStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            icon = { Icon(imageVector = Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(20.dp)) },
            minGradeWidth = if (isLowWindow) usualGradeWidth else Dp.Infinity,
            spacing = ITEM_SPACING,
            modifier = Modifier.heightIn(min = MIN_TOUCH_HEIGHT).padding(BAR_PADDING),
        )
    }
}

@Composable
private fun ResultStateLabel(result: GradingResultSummary, saveStatus: GradingSaveStatus) = Text(
    text = if (saveStatus == GradingSaveStatus.Failed) {
        stringResource(Res.string.rubric_grading_desktop_not_saved)
    } else {
        resultLabel(result.isFinal)
    },
    style = resultLabelStyle(),
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun compactGradeStyle(): TextStyle {
    val sizeFactor = cappedFontScaleFactor(GRADE_MAX_FONT_SCALE)
    return bigGradeStyle().merge(TextStyle(fontSize = 28.sp * sizeFactor, lineHeight = 32.sp * sizeFactor))
}

@Composable
private fun GradingCompactResultBarsPreview(darkTheme: Boolean, isLowWindow: Boolean) = AppTheme(darkTheme = darkTheme) {
    val summary = GradingPreviewData.anna.result ?: return@AppTheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            summary,
            summary.copy(isFinal = false, percentText = "91"),
            summary.copy(percentText = "88.88", gradeBadgeText = "G2+"),
            summary.copy(percentText = "100", gradeBadgeText = "Outstanding"),
            summary.copy(isFinal = false, percentText = null, gradeBadgeText = null),
        ).forEach { GradingCompactResultBar(it, GradingSaveStatus.Saved, isLowWindow = isLowWindow, onOpen = {}) }
        GradingCompactResultBar(summary, GradingSaveStatus.Failed, isLowWindow = isLowWindow, onOpen = {})
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingCompactResultBarLightPreview() = GradingCompactResultBarsPreview(darkTheme = false, isLowWindow = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingCompactResultBarDarkPreview() = GradingCompactResultBarsPreview(darkTheme = true, isLowWindow = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingCompactResultBarSplitScreenPreview() = GradingCompactResultBarsPreview(darkTheme = false, isLowWindow = true)

@Preview(widthDp = 472, fontScale = 2f)
@Composable
private fun GradingCompactResultBarLowWindowPreview() = GradingCompactResultBarsPreview(darkTheme = false, isLowWindow = true)
