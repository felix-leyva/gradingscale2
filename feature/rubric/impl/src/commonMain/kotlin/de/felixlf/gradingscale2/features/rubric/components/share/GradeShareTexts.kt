package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_graded_directly
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_sub_count
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_of_parent
import de.felixlf.gradingscale2.core.ui.resources.rubric_share_percent
import de.felixlf.gradingscale2.utils.fractionToPercentText
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Blank names fall back to "Name missing" so the legend, centre and a11y text are never empty (OQ-10). */
@Composable
internal fun gradeShareDisplayName(name: String): String =
    if (name.isBlank()) stringResource(Res.string.rubric_criteria_name_missing) else name

/** "30 %" with a non-breaking space, so the sign never wraps away from its number. */
@Composable
internal fun gradeSharePercentText(shareOfTotal: Double): String =
    stringResource(Res.string.rubric_share_percent, formatSharePercent(shareOfTotal))

@Composable
internal fun gradeShareNoteText(note: GradeShareNote): String = when (note) {
    is GradeShareNote.SubCriteriaCount -> pluralStringResource(Res.plurals.rubric_criteria_sub_count, note.count, note.count)
    GradeShareNote.GradedDirectly -> stringResource(Res.string.rubric_criteria_graded_directly)
    is GradeShareNote.OfParent -> stringResource(
        Res.string.rubric_share_of_parent,
        note.localWeight.fractionToPercentText(),
        gradeShareDisplayName(note.parentName),
    )
}
