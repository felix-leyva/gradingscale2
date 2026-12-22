package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_note_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_list_separator
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_leaf_count
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_level_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_levels_custom
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_levels_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_levels_none
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_main_count
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_missing_count
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_missing_detail
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_missing_entry
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_missing_more
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_structure
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_subject_line
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_empty
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_help
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_help_many
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_option_summary
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_scale_option_summary_many
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_basics
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_criteria
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_descriptors
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_levels
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_step_review
import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummary
import de.felixlf.gradingscale2.entities.features.rubric.wizard.MissingDescriptorsSummary
import de.felixlf.gradingscale2.entities.features.rubric.wizard.ReviewSummary
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Maps the strings-free wizard summaries to English resources; kept in one place so all copy follows the board. */
internal val WizardStep.labelRes: StringResource
    get() = when (this) {
        WizardStep.Basics -> Res.string.rubric_wizard_step_basics
        WizardStep.Criteria -> Res.string.rubric_wizard_step_criteria
        WizardStep.Levels -> Res.string.rubric_wizard_step_levels
        WizardStep.Descriptors -> Res.string.rubric_wizard_step_descriptors
        WizardStep.Review -> Res.string.rubric_wizard_step_review
    }

/** Basics help line under the scale field ("6 grades, from 1 (92–100%) to 6 (0–22%). …"). */
@Composable
internal fun gradeScaleHelpText(summary: GradeScaleSummary): String {
    val best = summary.best ?: return stringResource(Res.string.rubric_wizard_scale_empty)
    val worst = summary.worst ?: best
    return if (summary.isManyGrades) {
        stringResource(Res.string.rubric_wizard_scale_help_many, summary.gradeCount, best.name, worst.name)
    } else {
        pluralStringResource(
            Res.plurals.rubric_wizard_scale_help,
            summary.gradeCount,
            summary.gradeCount,
            best.name,
            best.startPercent,
            best.endPercent,
            worst.name,
            worst.startPercent,
            worst.endPercent,
        )
    }
}

/** One line under each scale option ("6 grades · 1 = 92–100% … 6 = 0–22%"). */
@Composable
internal fun gradeScaleOptionText(summary: GradeScaleSummary): String {
    val best = summary.best ?: return stringResource(Res.string.rubric_wizard_scale_empty)
    val worst = summary.worst ?: best
    return if (summary.isManyGrades) {
        stringResource(Res.string.rubric_wizard_scale_option_summary_many, summary.gradeCount, best.name)
    } else {
        pluralStringResource(
            Res.plurals.rubric_wizard_scale_option_summary,
            summary.gradeCount,
            summary.gradeCount,
            best.name,
            best.startPercent,
            best.endPercent,
            worst.name,
            worst.startPercent,
            worst.endPercent,
        )
    }
}

@Composable
internal fun reviewSubjectLine(summary: ReviewSummary): String = summary.subject
    ?.let { stringResource(Res.string.rubric_wizard_review_subject_line, it, summary.scaleName) }
    ?: summary.scaleName

@Composable
internal fun reviewStructureLine(summary: ReviewSummary): String = stringResource(
    Res.string.rubric_wizard_review_structure,
    pluralStringResource(Res.plurals.rubric_wizard_review_main_count, summary.mainCount, summary.mainCount),
    pluralStringResource(Res.plurals.rubric_wizard_review_leaf_count, summary.leafCount, summary.leafCount),
)

@Composable
internal fun reviewLevelsLine(summary: ReviewSummary): String {
    val customLevels = summary.customLevels
        ?: return pluralStringResource(Res.plurals.rubric_wizard_review_levels_grade, summary.levelCount, summary.levelCount)
    if (customLevels.isEmpty()) return stringResource(Res.string.rubric_wizard_review_levels_none)
    val ranges = customLevels.map { level ->
        stringResource(Res.string.rubric_wizard_review_level_range, nameOrMissing(level.name), level.startPercent, level.endPercent)
    }
    return pluralStringResource(
        Res.plurals.rubric_wizard_review_levels_custom,
        customLevels.size,
        customLevels.size,
        ranges.joinToString(stringResource(Res.string.rubric_wizard_list_separator)),
    )
}

/** "Sentence structure: grade 5, grade 6 · … · and 2 more criteria. You can save now and fill them in later." */
@Composable
internal fun missingDescriptorsDetail(summary: MissingDescriptorsSummary): String {
    val separator = stringResource(Res.string.rubric_wizard_list_separator)
    val entries = summary.entries.map { entry -> missingEntryText(entry, summary.isGradeMode) }
    val more = if (summary.moreCriteriaCount > 0) {
        listOf(pluralStringResource(Res.plurals.rubric_wizard_review_missing_more, summary.moreCriteriaCount, summary.moreCriteriaCount))
    } else {
        emptyList()
    }
    return stringResource(Res.string.rubric_wizard_review_missing_detail, (entries + more).joinToString(separator))
}

@Composable
private fun missingEntryText(entry: MissingDescriptorsSummary.Entry, isGradeMode: Boolean): String {
    val labels = entry.emptyLevelLabels
    val levelsText = if (labels == null) {
        pluralStringResource(Res.plurals.rubric_wizard_review_missing_count, entry.emptyCount, entry.emptyCount)
    } else {
        labels.map { nameOrMissing(it) }
            .map { name -> if (isGradeMode) stringResource(Res.string.rubric_levels_note_grade, name) else name }
            .joinToString(", ")
    }
    return stringResource(Res.string.rubric_wizard_review_missing_entry, nameOrMissing(entry.criterionName), levelsText)
}
