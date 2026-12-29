package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_graded_directly
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingCriterionItem
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

private val CARD_SHAPE = RoundedCornerShape(16.dp)

/** Below this the name breaks mid-word; the subtotal then moves under it, right-aligned (spec §11). */
private val NAME_MIN_WIDTH = 140.dp

/**
 * Grey card of one main criterion (board lines 45–82): name 16/24 Medium, weight "30%", and at the end the subtotal
 * "Grade 1 · 92%" (primary) once every sub is graded, or "Graded directly" for a main without subs; then its leaves.
 * At large font scales the subtotal wraps under the name instead of squeezing it.
 */
@Composable
internal fun GradingCriterionCard(
    item: GradingCriterionItem,
    onOpenLeaf: (criterionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CARD_SHAPE)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CARD_SHAPE)
            .padding(start = 8.dp, top = 12.dp, end = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CriterionHeader(item)
        item.leaves.forEach { leaf ->
            GradingLeafCard(leaf = leaf, isGradedDirectly = item.isGradedDirectly, onClick = { onOpenLeaf(leaf.criterionId) })
        }
    }
}

@Composable
private fun CriterionHeader(item: GradingCriterionItem) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        Row(
            modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(NAME_MIN_WIDTH)).alignByBaseline(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = nameOrMissing(item.name),
                style = MaterialTheme.typography.titleMedium.merge(
                    TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
                ),
                color = if (item.name.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline().semantics { heading() },
            )
            Text(
                text = stringResource(Res.string.rubric_criteria_weight_percent, item.weightText.localizedDecimals()),
                style = smallTextStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
        }
        when {
            item.isGradedDirectly -> Text(
                text = stringResource(Res.string.rubric_grading_graded_directly),
                style = smallTextStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alignByBaseline(),
            )
            item.subtotalPercentText != null -> Text(
                text = gradingSubtotalText(item.subtotalGradeName, item.subtotalPercentText),
                style = MaterialTheme.typography.titleSmall.merge(
                    TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                ),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

@Composable
private fun smallTextStyle(): TextStyle = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp))

@Composable
private fun GradingCriterionCardsPreview(darkTheme: Boolean, criteria: List<GradingCriterionItem>) = AppTheme(darkTheme = darkTheme) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        criteria.forEach { GradingCriterionCard(item = it, onOpenLeaf = {}) }
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradingCriterionCardLightPreview() =
    GradingCriterionCardsPreview(darkTheme = false, criteria = GradingPreviewData.lena.criteria)

@Preview(widthDp = 390)
@Composable
private fun GradingCriterionCardDarkPreview() = GradingCriterionCardsPreview(darkTheme = true, criteria = GradingPreviewData.anna.criteria)

@Preview(widthDp = 360, fontScale = 1.3f)
@Composable
private fun GradingCriterionCardLargeFontPreview() =
    GradingCriterionCardsPreview(darkTheme = false, criteria = GradingPreviewData.anna.criteria)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingCriterionCardHugeFontPreview() =
    GradingCriterionCardsPreview(darkTheme = false, criteria = GradingPreviewData.anna.criteria)
