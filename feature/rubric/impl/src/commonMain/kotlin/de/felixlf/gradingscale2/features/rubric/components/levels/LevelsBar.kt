package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_bar_end
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_bar_start
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private val BAR_SHAPE = RoundedCornerShape(8.dp)
private val SEPARATOR_WIDTH = 2.dp

/**
 * 0–100 % bar: one weighted segment per non-empty level (weights avoid the design's 101 % CSS overflow), 2 dp card
 * coloured separators, and "0%" / "100%" underneath. One image for screen readers ([contentDescription]).
 */
@Composable
internal fun LevelsBar(
    segments: ImmutableList<LevelBarSegment>,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val separatorColor = MaterialTheme.rubricColors.raisedCard
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 28.dp)
                // Intrinsic height so every segment fills the row once 12 sp numbers outgrow 28 dp at large font scales.
                .height(IntrinsicSize.Min)
                .clip(BAR_SHAPE)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clearAndSetSemantics {
                    this.contentDescription = contentDescription
                    role = Role.Image
                },
        ) {
            segments.forEachIndexed { index, segment ->
                val separator = if (index == segments.lastIndex) null else separatorColor
                BarSegment(segment, separator, Modifier.weight(segment.widthPercent.toFloat()))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BarLabel(stringResource(Res.string.rubric_levels_bar_start))
            BarLabel(stringResource(Res.string.rubric_levels_bar_end))
        }
    }
}

/** [separatorColor] null = the rightmost segment, which ends at the bar's rounded edge without a separator. */
@Composable
private fun BarSegment(segment: LevelBarSegment, separatorColor: Color?, modifier: Modifier) {
    val colors = MaterialTheme.rubricColors.levelRampColor(segment.rampIndex)
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(colors.container)
            .drawWithContent {
                drawContent()
                if (separatorColor == null) return@drawWithContent
                val separator = SEPARATOR_WIDTH.toPx()
                drawLine(separatorColor, Offset(size.width - separator / 2, 0f), Offset(size.width - separator / 2, size.height), separator)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (segment.showsNumber) {
            Text(
                text = segment.number.toString(),
                color = colors.onContainer,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun BarLabel(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun LevelsBarPreview(darkTheme: Boolean, model: LevelsStepModel) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        LevelsBar(segments = model.barSegments, contentDescription = "", modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun LevelsBarKmkLightPreview() = LevelsBarPreview(darkTheme = false, model = LevelsPreviewData.kmkPreset)

@Preview(widthDp = 390)
@Composable
private fun LevelsBarInvalidDarkPreview() = LevelsBarPreview(darkTheme = true, model = LevelsPreviewData.grundschuleInvalid)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun LevelsBarKmkHugeFontPreview() = LevelsBarPreview(darkTheme = false, model = LevelsPreviewData.kmkPreset)
