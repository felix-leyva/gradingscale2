package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLeafChoice
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadge
import de.felixlf.gradingscale2.uicomponents.rubric.LevelBadgeStyle
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import org.jetbrains.compose.resources.stringResource

private val BADGE_SIZE = 40.dp
private val BADGE_FONT_SIZE = 22.sp

/**
 * The 40 dp badge of a leaf card: the grade circle (serif, primaryContainer) or, with custom levels, the level-ramp
 * square with the level number (OQ-3); "–" on surfaceContainer while ungraded. Decorative: the card's description
 * carries the grade.
 */
@Composable
internal fun LeafGradeBadge(choice: GradingLeafChoice?, modifier: Modifier = Modifier) {
    if (choice != null) {
        LevelBadge(
            text = choice.badgeText,
            style = choice.rampIndex?.let(LevelBadgeStyle::Ramp) ?: LevelBadgeStyle.Grade,
            size = BADGE_SIZE,
            fontSize = BADGE_FONT_SIZE,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier
                .size(fontScaledSize(BADGE_SIZE))
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.rubric_grading_no_value),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Serif,
                fontSize = BADGE_FONT_SIZE,
            )
        }
    }
}

@Composable
private fun LeafGradeBadgePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.rubricColors.raisedCard) {
        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val lena = GradingPreviewData.lena.criteria.flatMap { it.leaves }
            lena.forEach { LeafGradeBadge(choice = it.choice) }
            LeafGradeBadge(choice = GradingPreviewData.annaKmk.criteria.first().leaves.first().choice)
            GradingPreviewData.customLevels.criteria.flatMap { it.leaves }.mapNotNull { it.choice }.forEach { LeafGradeBadge(choice = it) }
        }
    }
}

@Preview
@Composable
private fun LeafGradeBadgeLightPreview() = LeafGradeBadgePreview(darkTheme = false)

@Preview
@Composable
private fun LeafGradeBadgeDarkPreview() = LeafGradeBadgePreview(darkTheme = true)
