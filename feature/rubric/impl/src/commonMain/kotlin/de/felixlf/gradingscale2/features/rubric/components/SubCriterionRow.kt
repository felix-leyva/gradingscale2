package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_sub_name_label
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SubCriterionRow(
    criterion: Criterion,
    subIndex: Int,
    totalSubCount: Int,
    metrics: CriteriaTreeMetrics,
    dragState: CriterionRowDragVisualState,
    callbacks: SubCriterionRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val nameMissingLabel = stringResource(Res.string.rubric_criteria_name_missing)
    val displayName = criterion.name.trim().ifEmpty { nameMissingLabel }
    val hairlineColor = if (rubricColors.isDark) colorScheme.outlineVariant else colorScheme.surfaceContainerHighest

    CriterionRowContainer(
        modifier = modifier,
        backgroundColor = rubricColors.raisedCard,
        isDragging = dragState.isDragging,
        isDropTarget = dragState.isDropTarget,
    ) {
        HorizontalDivider(thickness = 1.dp, color = hairlineColor)
        CriteriaRowLayout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = metrics.subIndent, end = 4.dp, top = 6.dp, bottom = 6.dp),
            nameMinWidth = metrics.nameMinWidth,
            minRowHeight = 44.dp,
            horizontalGap = metrics.horizontalGap,
            leading = {
                CriteriaDragHandle(
                    dragKey = criterion.id,
                    displayName = displayName,
                    canMoveUp = subIndex > 0,
                    canMoveDown = subIndex < totalSubCount - 1,
                    callbacks = callbacks.dragCallbacks,
                )
            },
            nameContent = {
                CriterionNameField(
                    value = criterion.name,
                    onValueChange = callbacks.onNameChange,
                    contentDescription = stringResource(Res.string.rubric_criteria_sub_name_label),
                    fontWeight = FontWeight.Normal,
                )
            },
            controls = {
                CriterionRowControls(
                    criterionName = displayName,
                    weight = criterion.weight,
                    metrics = metrics,
                    onWeightClick = callbacks.onWeightClick,
                    onDeleteClick = callbacks.onDeleteClick,
                )
            },
        )
    }
}

private val previewSubCallbacks = SubCriterionRowCallbacks(
    onNameChange = {},
    onWeightClick = {},
    onDeleteClick = {},
    dragCallbacks = CriteriaDragCallbacks({}, {}, {}, {}, {}, {}),
)

@Preview
@Composable
private fun SubCriterionRowLightPreview() = AppTheme(darkTheme = false) {
    SubCriterionRow(
        criterion = Criterion(id = "range", name = "Range", weight = 0.6),
        subIndex = 0,
        totalSubCount = 2,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Phone),
        dragState = CriterionRowDragVisualState(isDragging = false, isDropTarget = false),
        callbacks = previewSubCallbacks,
    )
}

@Preview
@Composable
private fun SubCriterionRowBlankDarkPreview() = AppTheme(darkTheme = true) {
    SubCriterionRow(
        criterion = Criterion(id = "word-choice", name = "", weight = 0.4),
        subIndex = 1,
        totalSubCount = 2,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Phone),
        dragState = CriterionRowDragVisualState(isDragging = false, isDropTarget = false),
        callbacks = previewSubCallbacks,
    )
}
