package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_a11y_item
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_a11y_separator
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_a11y_summary
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import org.jetbrains.compose.resources.stringResource

/**
 * One readable sentence for the Canvas, which has no child semantics, e.g.
 * "Share of the final grade: Vocabulary 30 %, 2 sub-criteria; Range 18 %, 60 % of Vocabulary; …".
 */
@Composable
internal fun gradeShareAccessibleSummary(breakdown: GradeShareBreakdown): String {
    val items = remember(breakdown) { gradeShareSummaryItems(breakdown) }
    val itemTexts = items.map { item -> summaryItemText(item) }
    val separator = stringResource(Res.string.rubric_share_a11y_separator)
    return stringResource(Res.string.rubric_share_a11y_summary, itemTexts.joinToString(separator = separator))
}

@Composable
private fun summaryItemText(item: GradeShareSummaryItem): String = stringResource(
    Res.string.rubric_share_a11y_item,
    if (item.isNameMissing) stringResource(Res.string.rubric_criteria_name_missing) else item.name,
    gradeSharePercentText(item.shareOfTotal),
    gradeShareNoteText(item.note),
)
