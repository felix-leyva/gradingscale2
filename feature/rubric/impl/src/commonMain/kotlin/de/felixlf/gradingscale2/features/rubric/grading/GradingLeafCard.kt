package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_choose_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_level_gone
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_unreadable
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLeafItem
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

private val TEXTS_MIN_WIDTH = 140.dp

/**
 * White tappable card of one leaf (board lines 53–80): name + summary ("Some slight errors · 88%" or "20% of final
 * grade"), the grade badge and a chevron. A directly graded main shows "Choose a grade" / "Not graded yet" or its
 * descriptor / "Grade 1" instead, because its name is already the grey card's title. A damaged grade replaces that
 * second line with "Can't be read. Choose again." and shows "!", one whose level is gone with "This level no longer
 * exists. Choose again." and "?". At large font scales the badge and chevron wrap under the texts, right-aligned, instead of squeezing them mid-word (spec §11).
 */
@Composable
internal fun GradingLeafCard(
    leaf: GradingLeafItem,
    isGradedDirectly: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = leafContentDescription(leaf)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = description },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.rubricColors.raisedCard,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        FlowRow(
            modifier = Modifier.heightIn(min = 60.dp).padding(start = 16.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(TEXTS_MIN_WIDTH))) {
                if (isGradedDirectly) DirectTexts(leaf) else SubTexts(leaf)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LeafGradeBadge(choice = leaf.choice, isDamaged = leaf.isDamaged, isLevelGone = leaf.isLevelGone)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.offset(x = (-4).dp).size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun SubTexts(leaf: GradingLeafItem) {
    PrimaryText(text = nameOrMissing(leaf.name), color = MaterialTheme.colorScheme.onSurface, isEmphasised = false)
    ProblemText(leaf) { SecondaryText(leafSummaryText(leaf)) }
}

@Composable
private fun DirectTexts(leaf: GradingLeafItem) {
    val choice = leaf.choice
    if (choice == null) {
        PrimaryText(
            text = stringResource(Res.string.rubric_grading_choose_grade),
            color = MaterialTheme.colorScheme.primary,
            isEmphasised = true,
        )
    } else {
        PrimaryText(text = choiceText(choice), color = MaterialTheme.colorScheme.onSurface, isEmphasised = false)
    }
    ProblemText(leaf) { SecondaryText(directGradeLine(choice)) }
}

@Composable
private fun PrimaryText(text: String, color: Color, isEmphasised: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontSize = 16.sp, lineHeight = 24.sp)),
        color = color,
        fontWeight = if (isEmphasised) FontWeight.Medium else FontWeight.Normal,
    )
}

/** Why the stored grade does not count, in place of [otherwise]. */
@Composable
private fun ProblemText(leaf: GradingLeafItem, otherwise: @Composable () -> Unit) {
    val problem = when {
        leaf.isDamaged -> Res.string.rubric_grading_unreadable
        leaf.isLevelGone -> Res.string.rubric_grading_level_gone
        else -> null
    }
    if (problem == null) otherwise() else SecondaryText(text = stringResource(problem), color = MaterialTheme.colorScheme.error)
}

@Composable
private fun SecondaryText(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp)),
        color = color,
    )
}

@Composable
private fun GradingLeafCardsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GradingPreviewData.lena.criteria.forEach { criterion ->
                criterion.leaves.forEach { GradingLeafCard(leaf = it, isGradedDirectly = criterion.isGradedDirectly, onClick = {}) }
            }
            GradingLeafCard(leaf = GradingPreviewData.anna.criteria.last().leaves.first(), isGradedDirectly = true, onClick = {})
            GradingLeafCard(leaf = GradingPreviewData.customLevels.criteria.last().leaves.first(), isGradedDirectly = true, onClick = {})
            (GradingPreviewData.damaged.criteria + GradingPreviewData.levelGone.criteria).forEach { criterion ->
                criterion.leaves.filter { it.isDamaged || it.isLevelGone }.forEach {
                    GradingLeafCard(leaf = it, isGradedDirectly = criterion.isGradedDirectly, onClick = {})
                }
            }
        }
    }
}

@Preview(widthDp = 366)
@Composable
private fun GradingLeafCardLightPreview() = GradingLeafCardsPreview(darkTheme = false)

@Preview(widthDp = 366)
@Composable
private fun GradingLeafCardDarkPreview() = GradingLeafCardsPreview(darkTheme = true)

@Preview(widthDp = 336, fontScale = 1.3f)
@Composable
private fun GradingLeafCardLargeFontPreview() = GradingLeafCardsPreview(darkTheme = false)

@Preview(widthDp = 336, fontScale = 2f)
@Composable
private fun GradingLeafCardHugeFontPreview() = GradingLeafCardsPreview(darkTheme = false)
