package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelOption
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadge
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle

private val ROW_RADIUS = 12.dp
private val BORDER_WIDTH = 2.dp
private const val DASH_LENGTH_PX = 10f
private const val DASH_GAP_PX = 6f

/**
 * One level of the sheet (board lines 112–121): serif number column, descriptor 16/22 (italic when it falls back to the
 * grade name, Medium when chosen) and "Grade 1 · 92–100%". Chosen → primaryContainer with a primary border; the level
 * a typed percentage maps to → dashed primary border ([isPreview]). Custom levels show their ramp square (OQ-3).
 */
@Composable
internal fun GradingLevelOptionRow(
    option: GradingLevelOption,
    isPreview: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = if (option.isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
    val borderColor = if (option.isSelected || isPreview) colorScheme.primary else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(ROW_RADIUS))
            .background(if (option.isSelected) colorScheme.primaryContainer else MaterialTheme.rubricColors.raisedCard)
            .optionBorder(borderColor, dashed = isPreview && !option.isSelected)
            .selectable(selected = option.isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OptionBadge(option, contentColor)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.text,
                style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontSize = 16.sp, lineHeight = 22.sp)),
                color = contentColor,
                fontStyle = if (option.isFallback) FontStyle.Italic else FontStyle.Normal,
                fontWeight = if (option.isSelected) FontWeight.Medium else FontWeight.Normal,
            )
            Text(
                text = optionLineText(option),
                style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp)),
                color = contentColor,
            )
        }
    }
}

@Composable
private fun OptionBadge(option: GradingLevelOption, contentColor: Color) {
    val rampIndex = option.rampIndex
    Box(modifier = Modifier.widthIn(min = 24.dp), contentAlignment = Alignment.Center) {
        if (rampIndex == null) {
            Text(
                text = option.badgeText,
                style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 32.sp),
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        } else {
            LevelBadge(text = option.badgeText, style = LevelBadgeStyle.Ramp(rampIndex), size = 28.dp, fontSize = 14.sp)
        }
    }
}

/** Drawn by hand because Modifier.border has no dash option (DescriptorTextArea precedent). */
private fun Modifier.optionBorder(color: Color, dashed: Boolean): Modifier = drawBehind {
    val strokeWidth = BORDER_WIDTH.toPx()
    val inset = strokeWidth / 2
    val radius = ROW_RADIUS.toPx() - inset
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, inset),
        size = Size(size.width - strokeWidth, size.height - strokeWidth),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(
            width = strokeWidth,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(DASH_LENGTH_PX, DASH_GAP_PX)) else null,
        ),
    )
}

@Composable
private fun GradingLevelOptionRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val accents = GradingPreviewData.levelSheet("accents").levelSheet?.leaf?.options.orEmpty()
            val structure = GradingPreviewData.levelSheet("structure").levelSheet?.leaf?.options.orEmpty()
            accents.take(3).forEachIndexed { index, option ->
                GradingLevelOptionRow(option = option, isPreview = index == 2, onClick = {})
            }
            structure.drop(4).forEach { GradingLevelOptionRow(option = it, isPreview = false, onClick = {}) }
            GradingPreviewData.customLevels.levelSheet?.leaf?.options.orEmpty().take(2).forEach {
                GradingLevelOptionRow(option = it, isPreview = false, onClick = {})
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradingLevelOptionRowLightPreview() = GradingLevelOptionRowsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun GradingLevelOptionRowDarkPreview() = GradingLevelOptionRowsPreview(darkTheme = true)

@Preview(widthDp = 360, fontScale = 1.3f)
@Composable
private fun GradingLevelOptionRowLargeFontPreview() = GradingLevelOptionRowsPreview(darkTheme = false)

@Preview(widthDp = 360, fontScale = 2f)
@Composable
private fun GradingLevelOptionRowHugeFontPreview() = GradingLevelOptionRowsPreview(darkTheme = false)
