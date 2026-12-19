package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_donut_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_donut_item
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_error_max_100
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_error_max_locked
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_error_whole_number
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_revert_notice
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_title_main
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_title_sub
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Blank criterion names fall back to "Name missing" so titles, centre readouts, and rows are never empty. */
@Composable
internal fun weightsEditorDisplayName(name: String): String =
    if (name.isBlank()) stringResource(Res.string.rubric_criteria_name_missing) else name

@Composable
internal fun weightsEditorTitle(scope: WeightsEditorScope): String = when (scope) {
    WeightsEditorScope.MainCriteria -> stringResource(Res.string.rubric_weights_title_main)
    is WeightsEditorScope.SubCriteria -> stringResource(
        Res.string.rubric_weights_title_sub,
        weightsEditorDisplayName(scope.parentName),
    )
}

@Composable
internal fun weightsEditorPercentText(percent: Int): String =
    stringResource(Res.string.rubric_weights_percent, percent)

@Composable
internal fun weightsEditorFieldErrorText(error: WeightsEditorFieldError): String = when (error) {
    is WeightsEditorFieldError.MaxExceeded -> stringResource(
        Res.string.rubric_weights_error_max_locked,
        error.maxPercent,
        error.lockedPercent,
    )
    WeightsEditorFieldError.Max100Exceeded -> stringResource(Res.string.rubric_weights_error_max_100)
    is WeightsEditorFieldError.InvalidWholeNumber -> stringResource(
        Res.string.rubric_weights_error_whole_number,
        error.maxPercent,
    )
}

@Composable
internal fun weightsEditorRevertNoticeText(notice: WeightsEditorRevertNotice): String =
    stringResource(
        Res.string.rubric_weights_revert_notice,
        notice.previousPercent,
        weightsEditorFieldErrorText(notice.reason),
    )

@Composable
internal fun weightsEditorDonutDescription(items: ImmutableList<WeightsEditorItemState>): String {
    val parts = items.map { item ->
        stringResource(
            Res.string.rubric_weights_donut_item,
            weightsEditorDisplayName(item.name),
            item.displayPercent,
        )
    }
    return stringResource(Res.string.rubric_weights_donut_cd, parts.joinToString(separator = ", "))
}
