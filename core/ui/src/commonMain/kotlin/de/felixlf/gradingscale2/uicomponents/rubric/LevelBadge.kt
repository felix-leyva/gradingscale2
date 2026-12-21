package de.felixlf.gradingscale2.uicomponents.rubric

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

/** At this size ramp squares switch to larger corners and regular weight (descriptor sheet design). */
private val LARGE_BADGE_SIZE = 36.dp

/**
 * Level badge shared by the levels step and the descriptor editor. The caller passes [fontSize] because each
 * component has its own design table. Grade → serif, Normal, circle; Ramp → default family, Medium below 36 dp and
 * Normal from 36 dp, radius 8 dp below 36 dp and 10 dp from 36 dp. Decorative: the level name next to it carries the
 * meaning, so it is cleared from semantics. The box grows with the font scale ([fontScaledSize]) so multi-digit levels
 * never clip, while style decisions stay on the unscaled design [size].
 */
@Composable
fun LevelBadge(
    text: String,
    style: LevelBadgeStyle,
    size: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val isLarge = size >= LARGE_BADGE_SIZE
    val colors = when (style) {
        LevelBadgeStyle.Grade -> LevelRampColor(
            container = MaterialTheme.colorScheme.primaryContainer,
            onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        is LevelBadgeStyle.Ramp -> MaterialTheme.rubricColors.levelRampColor(style.rampIndex)
    }
    val isGrade = style == LevelBadgeStyle.Grade
    val shape: Shape = if (isGrade) CircleShape else RoundedCornerShape(if (isLarge) 10.dp else 8.dp)
    Box(
        modifier = modifier
            .size(fontScaledSize(size))
            .clip(shape)
            .background(colors.container)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.onContainer,
            fontFamily = if (isGrade) FontFamily.Serif else FontFamily.Default,
            fontWeight = if (isGrade || isLarge) FontWeight.Normal else FontWeight.Medium,
            fontSize = fontSize,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun LevelBadgePreviewRow(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LevelBadge(text = "1", style = LevelBadgeStyle.Grade, size = 32.dp, fontSize = 18.sp)
            LevelBadge(text = "15", style = LevelBadgeStyle.Grade, size = 32.dp, fontSize = 18.sp)
            LevelBadge(text = "1,0", style = LevelBadgeStyle.Grade, size = 32.dp, fontSize = 14.sp)
            (0 until 6).forEach { index ->
                LevelBadge(text = "${index + 1}", style = LevelBadgeStyle.Ramp(index), size = 28.dp, fontSize = 13.sp)
            }
            LevelBadge(text = "1", style = LevelBadgeStyle.Ramp(0), size = 36.dp, fontSize = 16.sp)
        }
    }
}

@Preview
@Composable
private fun LevelBadgeLightPreview() = LevelBadgePreviewRow(darkTheme = false)

@Preview
@Composable
private fun LevelBadgeDarkPreview() = LevelBadgePreviewRow(darkTheme = true)

@Preview(fontScale = 2f)
@Composable
private fun LevelBadgeHugeFontPreview() = LevelBadgePreviewRow(darkTheme = false)
