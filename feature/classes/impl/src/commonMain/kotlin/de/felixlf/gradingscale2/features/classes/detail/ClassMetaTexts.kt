package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_archived_lower
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluation_done
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluation_rubric
import de.felixlf.gradingscale2.core.ui.resources.classes_no_evaluations
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_hint_already
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_hint_existing
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_hint_idle
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_hint_idle_desktop
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_hint_new
import de.felixlf.gradingscale2.core.ui.resources.classes_rubric_missing
import de.felixlf.gradingscale2.core.ui.resources.classes_used_by
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassEvaluationItem
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.entities.features.classes.detail.QuickAddHint
import de.felixlf.gradingscale2.features.classes.components.evaluationCountAfterPrepositionText
import de.felixlf.gradingscale2.features.classes.components.evaluationCountText
import de.felixlf.gradingscale2.features.classes.components.metaPairText
import de.felixlf.gradingscale2.features.classes.components.studentCountText
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/*
 * Composable meta lines of the class screen, shared by the phone and desktop bodies so both say the same thing.
 */

/** Phone "6 students · 2 evaluations"; desktop "6 students · used by 2 evaluations"; "· archived" wins on both. */
@Composable
internal fun classMetaText(uiState: ClassUIState, isDesktop: Boolean): String {
    val evaluations = evaluationCountText(uiState.evaluationCount)
    val second = when {
        uiState.isArchived -> stringResource(Res.string.classes_archived_lower)
        !uiState.isUsed -> stringResource(Res.string.classes_no_evaluations)
        isDesktop -> stringResource(Res.string.classes_used_by, evaluationCountAfterPrepositionText(uiState.evaluationCount))
        else -> evaluations
    }
    return metaPairText(studentCountText(uiState.studentCount), second)
}

/** "Rubric “Oral exam, year 9” · 4 of 6 done"; an unknown progress (rubric or scale missing) shows the rubric part only. */
@Composable
internal fun evaluationMetaText(item: ClassEvaluationItem): String {
    val rubric = item.rubricName?.let { stringResource(Res.string.classes_evaluation_rubric, it) }
        ?: stringResource(Res.string.classes_rubric_missing)
    return item.completedCount
        ?.let { done -> metaPairText(rubric, stringResource(Res.string.classes_evaluation_done, done, item.rosterCount)) }
        ?: rubric
}

/** What Enter will do (canvas quickHint); the idle text differs between phone and desktop. */
@Composable
internal fun quickAddHintText(hint: QuickAddHint, isDesktop: Boolean): String = when (hint) {
    QuickAddHint.Idle -> stringResource(
        if (isDesktop) Res.string.classes_quick_add_hint_idle_desktop else Res.string.classes_quick_add_hint_idle,
    )
    is QuickAddHint.AlreadyInClass -> stringResource(Res.string.classes_quick_add_hint_already, nameOrMissing(hint.className))
    is QuickAddHint.AddsExisting -> stringResource(Res.string.classes_quick_add_hint_existing, nameOrMissing(hint.studentName))
    QuickAddHint.AddsNew -> stringResource(Res.string.classes_quick_add_hint_new)
}
