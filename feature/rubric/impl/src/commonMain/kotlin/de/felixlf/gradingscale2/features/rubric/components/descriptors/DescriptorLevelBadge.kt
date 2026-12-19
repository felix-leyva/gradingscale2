package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.LevelRampColor
import de.felixlf.gradingscale2.theme.rubricColors

/** Sheet badges are 36 dp; the table header uses 28 dp with smaller type and corners (design). */
private val LARGE_BADGE_SIZE = 36.dp

/**
 * 36 dp (sheet) / 28 dp (table header) badge; grade mode = serif circle, custom = ramp-coloured rounded square.
 * Decorative: the level name next to it carries the meaning.
 */
@Composable
internal fun DescriptorLevelBadge(
    column: DescriptorLevelColumn,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val isLarge = size >= LARGE_BADGE_SIZE
    val rampIndex = column.rampIndex
    val colors = if (rampIndex == null) {
        LevelRampColor(container = MaterialTheme.colorScheme.primaryContainer, onContainer = MaterialTheme.colorScheme.onPrimaryContainer)
    } else {
        MaterialTheme.rubricColors.levelRampColor(rampIndex)
    }
    val shape: Shape = if (rampIndex == null) CircleShape else RoundedCornerShape(if (isLarge) 10.dp else 8.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.container)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = column.badge,
            color = colors.onContainer,
            fontFamily = if (rampIndex == null) FontFamily.Serif else FontFamily.Default,
            fontWeight = if (rampIndex == null || isLarge) FontWeight.Normal else FontWeight.Medium,
            fontSize = badgeFontSize(isGrade = rampIndex == null, isLarge = isLarge, isLong = column.badge.length > 1),
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

private fun badgeFontSize(isGrade: Boolean, isLarge: Boolean, isLong: Boolean): TextUnit = when {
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
