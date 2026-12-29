package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_table_criterion
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_table_of_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_table_weight
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_total
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import de.felixlf.gradingscale2.features.rubric.components.share.formatSharePercent
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.oralExamCriteria
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

// sp, not dp (spec §11 "number widths scale with text"): at 200 % the 4–5 digit percentages still fit their column.
private val WEIGHT_COLUMN = 64.sp
private val SHARE_COLUMN = 72.sp
private val SUB_INDENT = 32.dp
private val MAIN_INDENT = 16.dp

/** Desktop review table: CRITERION / WEIGHT / OF GRADE, mains on surfaceContainerLow, subs indented, "Total 100%". */
@Composable
internal fun ReviewCriteriaTable(
    criteria: ImmutableList<Criterion>,
    modifier: Modifier = Modifier,
) {
    val breakdown = remember(criteria) { GradeShareCalculator.breakdown(criteria) }
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.rubricColors.raisedCard,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column {
            HeaderRow()
            breakdown.orderedShares.forEach { share ->
                HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
                ShareRow(share)
            }
            HorizontalDivider(thickness = 2.dp, color = colorScheme.onSurface)
            TableRow(
                name = stringResource(Res.string.rubric_wizard_review_total),
                weight = null,
                share = percentText(breakdown.mains.sumOf { it.shareOfTotal }),
                shareColor = colorScheme.primary,
                isMain = false,
                indent = MAIN_INDENT,
                background = Color.Transparent,
            )
        }
    }
}

@Composable
private fun HeaderRow() {
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.5.sp)
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp, 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.rubric_wizard_review_table_criterion), style = style, color = color, modifier = Modifier.weight(1f))
        Text(
            stringResource(Res.string.rubric_wizard_review_table_weight),
            style = style,
            color = color,
            textAlign = TextAlign.End,
            modifier = Modifier.width(columnWidth(WEIGHT_COLUMN)),
        )
        Text(
            stringResource(Res.string.rubric_wizard_review_table_of_grade),
            style = style,
            color = color,
            textAlign = TextAlign.End,
            modifier = Modifier.width(columnWidth(SHARE_COLUMN)),
        )
    }
}

@Composable
private fun ShareRow(share: CriterionShare) {
    val isMain = share is CriterionShare.Main
    TableRow(
        name = nameOrMissing(share.name),
        weight = percentText(share.localWeight),
        share = percentText(share.shareOfTotal),
        shareColor = MaterialTheme.colorScheme.onSurface,
        isMain = isMain,
        indent = if (isMain) MAIN_INDENT else SUB_INDENT,
        background = if (isMain) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent,
    )
}

@Composable
private fun TableRow(
    name: String,
    weight: String?,
    share: String,
    shareColor: Color,
    isMain: Boolean,
    indent: Dp,
    background: Color,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bodyStyle = MaterialTheme.typography.bodyMedium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .heightIn(min = 44.dp)
            .padding(start = indent, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = name,
            style = bodyStyle,
            fontWeight = if (isMain) FontWeight.Medium else FontWeight.Normal,
            color = colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = weight.orEmpty(),
            style = bodyStyle,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(columnWidth(WEIGHT_COLUMN)),
        )
        Text(
            text = share,
            style = bodyStyle,
            fontWeight = FontWeight.Medium,
            color = shareColor,
            textAlign = TextAlign.End,
            modifier = Modifier.width(columnWidth(SHARE_COLUMN)),
        )
    }
}

@Composable
private fun columnWidth(width: TextUnit): Dp = with(LocalDensity.current) { width.toDp() }

@Composable
private fun percentText(fraction: Double): String =
    stringResource(Res.string.rubric_criteria_weight_percent, formatSharePercent(fraction).localizedDecimals())

@Composable
private fun ReviewCriteriaTablePreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ReviewCriteriaTable(criteria = oralExamCriteria, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 632)
@Composable
private fun ReviewCriteriaTableLightPreview() = ReviewCriteriaTablePreview(darkTheme = false)

@Preview(widthDp = 632)
@Composable
private fun ReviewCriteriaTableDarkPreview() = ReviewCriteriaTablePreview(darkTheme = true)

@Preview(widthDp = 632, fontScale = 2f)
@Composable
private fun ReviewCriteriaTableHugeFontPreview() = ReviewCriteriaTablePreview(darkTheme = false)
