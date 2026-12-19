package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadge
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle

/** Sheet badges are 36 dp; the table header uses 28 dp with smaller type and corners (design). */
private val LARGE_BADGE_SIZE = 36.dp

/**
 * 36 dp (sheet) / 28 dp (table header) badge; grade mode = serif circle, custom = ramp-coloured rounded square.
 * Shape, weight and colours come from the shared [LevelBadge]; only the font table below is descriptor-specific.
 */
@Composable
internal fun DescriptorLevelBadge(
    column: DescriptorLevelColumn,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val rampIndex = column.rampIndex
    LevelBadge(
        text = column.badge,
        style = if (rampIndex == null) LevelBadgeStyle.Grade else LevelBadgeStyle.Ramp(rampIndex),
        size = size,
        fontSize = descriptorBadgeFontSize(
            isGrade = rampIndex == null,
            isLarge = size >= LARGE_BADGE_SIZE,
            isLong = column.badge.length > 1,
        ),
        modifier = modifier,
    )
}

/** #17's design table: sheet (large) badges 20/17 sp serif or 16 sp ramp, header badges 16/14 sp serif or 13 sp ramp. */
internal fun descriptorBadgeFontSize(isGrade: Boolean, isLarge: Boolean, isLong: Boolean): TextUnit = when {
    isGrade && isLarge -> if (isLong) 17.sp else 20.sp
    isGrade -> if (isLong) 14.sp else 16.sp
    isLarge -> 16.sp
    else -> 13.sp
}

@Composable
private fun DescriptorLevelBadgeRowPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DescriptorPreviewData.germanModel.columns.take(2).forEach { DescriptorLevelBadge(column = it, size = 36.dp) }
            DescriptorPreviewData.pointsModel.columns.take(1).forEach { DescriptorLevelBadge(column = it, size = 36.dp) }
            DescriptorPreviewData.customModel.columns.forEach { DescriptorLevelBadge(column = it, size = 36.dp) }
            DescriptorPreviewData.customModel.columns.take(2).forEach { DescriptorLevelBadge(column = it, size = 28.dp) }
        }
    }
}

@Preview
@Composable
private fun DescriptorLevelBadgeLightPreview() = DescriptorLevelBadgeRowPreview(darkTheme = false)

@Preview
@Composable
private fun DescriptorLevelBadgeDarkPreview() = DescriptorLevelBadgeRowPreview(darkTheme = true)
