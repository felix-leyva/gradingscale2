package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_only_here_lowercase
import de.felixlf.gradingscale2.core.ui.resources.account_sync_word_synced_lowercase
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_hint
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_invalid
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_preview_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_preview_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_suffix
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_line
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_leaf_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_leaf_cd_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_leaf_cd_level_gone
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_leaf_cd_not_graded
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_leaf_cd_unreadable
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_level_gone_note
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_level_gone_note_named
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_not_graded
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_entered
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_fallback
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_option_range
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_position
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_progress
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_saved
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_saving
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_share
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_subtotal
import de.felixlf.gradingscale2.core.ui.resources.rubric_level_gone_grades
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_graded
import de.felixlf.gradingscale2.core.ui.resources.title_grading
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLeafChoice
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLeafItem
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelGoneNote
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelOption
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelSheet
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.features.rubric.evaluations.unreadableGradesText
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SEPARATOR = " · "

/** "Grading · 9b · 4 of 6" under the student; the arrow and [gradingContextText] name the evaluation. */
@Composable
internal fun gradingSubtitle(uiState: GradeStudentUIState): String =
    joinParts(stringResource(Res.string.title_grading), uiState.className, positionText(uiState))

/** "Grading · Spanish oral exam · 9b · 4 of 6", where there is room for all of it. */
@Composable
internal fun gradingContextText(uiState: GradeStudentUIState): String =
    joinParts(stringResource(Res.string.title_grading), uiState.evaluationName, uiState.className, positionText(uiState))

@Composable
private fun positionText(uiState: GradeStudentUIState): String =
    if (uiState.position > 0) stringResource(Res.string.rubric_grading_position, uiState.position, uiState.studentCount) else ""

private fun joinParts(vararg parts: String): String = parts.filter { it.isNotBlank() }.joinToString(SEPARATOR)

/**
 * "3 of 6 graded · saved" in the result bar. [syncWord] replaces "saved" with "synced" or "saved on this device"; without
 * it this is also what screen readers hear, so that uploads announce nothing during grading.
 */
@Composable
internal fun gradingProgressText(
    gradedCount: Int,
    totalCount: Int,
    saveStatus: GradingSaveStatus,
    syncWord: SyncWord = SyncWord.Unsaid,
): String {
    val saveText = when (saveStatus) {
        GradingSaveStatus.Saved -> savedText(syncWord)
        GradingSaveStatus.Saving -> stringResource(Res.string.rubric_grading_saving)
        GradingSaveStatus.Failed -> stringResource(Res.string.rubric_grading_not_saved)
    }
    val graded = stringResource(Res.string.rubric_student_status_graded, gradedCount, totalCount)
    return stringResource(Res.string.rubric_grading_progress, graded, saveText)
}

@Composable
private fun savedText(syncWord: SyncWord): String = stringResource(
    when (syncWord) {
        SyncWord.Unsaid -> Res.string.rubric_grading_saved
        SyncWord.Synced -> Res.string.account_sync_word_synced_lowercase
        is SyncWord.OnlyHere -> Res.string.account_sync_word_only_here_lowercase
    },
)

/** "Grade 1 · 92%"; the grade part is "–" when the scale has no band for the subtotal. */
@Composable
internal fun gradingSubtotalText(gradeName: String?, percentText: String): String = stringResource(
    Res.string.rubric_grading_subtotal,
    gradeName ?: stringResource(Res.string.rubric_grading_no_value),
    percentText.localizedDecimals(),
)

/**
 * A main criterion's result, shared by the phone calculation sheet and the desktop group rows / calculation table:
 * "Grade 2 · 90%" when complete, else "1 of 3 graded" or "Not graded yet". Unreadable grades and those whose level is
 * gone are named first ("1 grade can't be read · 2 of 3 graded"), so such a criterion never reads as not graded.
 */
@Composable
internal fun gradingMainResultText(
    gradedCount: Int,
    totalCount: Int,
    damagedCount: Int,
    levelGoneCount: Int,
    gradeName: String?,
    percentText: String?,
): String = when {
    percentText != null -> gradingSubtotalText(gradeName, percentText)
    damagedCount > 0 || levelGoneCount > 0 -> joinParts(
        if (damagedCount > 0) unreadableGradesText(damagedCount) else "",
        if (levelGoneCount > 0) pluralStringResource(Res.plurals.rubric_level_gone_grades, levelGoneCount, levelGoneCount) else "",
        if (gradedCount > 0) stringResource(Res.string.rubric_student_status_graded, gradedCount, totalCount) else "",
    )
    gradedCount > 0 -> stringResource(Res.string.rubric_student_status_graded, gradedCount, totalCount)
    else -> stringResource(Res.string.rubric_grading_not_graded)
}

/** Descriptor of the choice, with " · 88%" when graded with an exact value. */
@Composable
internal fun choiceText(choice: GradingLeafChoice): String =
    choice.exactPercentText?.let { stringResource(Res.string.rubric_grading_exact_suffix, choice.text, it.localizedDecimals()) }
        ?: choice.text

/** Second line of a sub-criterion card: the choice, or "20% of final grade" while ungraded. */
@Composable
internal fun leafSummaryText(leaf: GradingLeafItem): String =
    leaf.choice?.let { choiceText(it) } ?: stringResource(Res.string.rubric_grading_share, leaf.shareText.localizedDecimals())

/** Second line of a directly graded main: "Grade 1" (custom levels: the level name) or "Not graded yet". */
@Composable
internal fun directGradeLine(choice: GradingLeafChoice?): String = when {
    choice == null -> stringResource(Res.string.rubric_grading_not_graded)
    choice.isGradeLevel -> stringResource(Res.string.rubric_grading_grade_line, choice.levelName)
    else -> choice.levelName
}

/** The footnote under the cards, naming the removed level where it can. */
@Composable
internal fun levelGoneNoteText(note: GradingLevelGoneNote): String = note.levelName
    ?.let { pluralStringResource(Res.plurals.rubric_grading_level_gone_note_named, note.gradeCount, it) }
    ?: pluralStringResource(Res.plurals.rubric_grading_level_gone_note, note.gradeCount)

/** Board aria-label "Grade Conjugation: not graded yet" / "…: grade 2" / "…: can't be read, choose again". */
@Composable
internal fun leafContentDescription(leaf: GradingLeafItem): String {
    val choice = leaf.choice
    val state = when {
        leaf.isDamaged -> stringResource(Res.string.rubric_grading_leaf_cd_unreadable)
        leaf.isLevelGone -> stringResource(Res.string.rubric_grading_leaf_cd_level_gone)
        choice != null -> stringResource(Res.string.rubric_grading_leaf_cd_grade, choice.badgeText)
        else -> stringResource(Res.string.rubric_grading_leaf_cd_not_graded)
    }
    return stringResource(Res.string.rubric_grading_leaf_cd, nameOrMissing(leaf.name), state)
}

/**
 * Option line: "Grade 1 · 92–100%", "From the grade scale · 30–49%" (blank descriptor), custom "Excellent · 80–100%"
 * or only the range when the custom level name is already the text; " · entered 88%" when chosen with an exact value.
 */
@Composable
internal fun optionLineText(option: GradingLevelOption): String {
    val line = when {
        option.isGradeLevel && option.isFallback ->
            stringResource(Res.string.rubric_grading_option_fallback, option.startPercent, option.endPercent)
        option.isGradeLevel ->
            stringResource(Res.string.rubric_grading_option_grade, option.levelName, option.startPercent, option.endPercent)
        option.isFallback -> stringResource(Res.string.rubric_grading_option_range, option.startPercent, option.endPercent)
        else -> stringResource(Res.string.rubric_grading_option_level, option.levelName, option.startPercent, option.endPercent)
    }
    return option.enteredPercentText?.let { stringResource(Res.string.rubric_grading_option_entered, line, it.localizedDecimals()) } ?: line
}

/** Hint under the exact field: explanation, the red range error, or the level the value maps to ("= grade 3"). */
@Composable
internal fun exactHintText(levelSheet: GradingLevelSheet): String {
    val preview = levelSheet.previewOption
    return when {
        levelSheet.percentInput is ExactPercentInput.Invalid -> stringResource(Res.string.rubric_grading_exact_invalid)
        preview == null -> stringResource(Res.string.rubric_grading_exact_hint)
        preview.isGradeLevel -> stringResource(Res.string.rubric_grading_exact_preview_grade, preview.levelName)
        else -> stringResource(Res.string.rubric_grading_exact_preview_level, preview.levelName)
    }
}
