package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_collapsed
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_expanded
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_hide_subs_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_main_name_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_show_subs_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_sub_count
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MainCriterionRow(
    criterion: Criterion,
    mainIndex: Int,
    totalMainCount: Int,
    isExpanded: Boolean,
    metrics: CriteriaTreeMetrics,
    dragState: CriterionRowDragVisualState,
    callbacks: MainCriterionRowCallbacks,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val hasSubs = criterion.subCriteria.isNotEmpty()
    val nameMissingLabel = stringResource(Res.string.rubric_criteria_name_missing)
    val displayName = criterion.name.trim().ifEmpty { nameMissingLabel }

    CriterionRowContainer(
        modifier = modifier,
        backgroundColor = colorScheme.surfaceContainerLow,
        isDragging = dragState.isDragging,
        isDropTarget = dragState.isDropTarget,
    ) {
        if (mainIndex > 0) {
            HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
        }
        CriteriaRowLayout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            nameMinWidth = metrics.nameMinWidth,
            minRowHeight = 44.dp,
            horizontalGap = metrics.horizontalGap,
            leading = {
                MainCriterionLeading(
                    criterionId = criterion.id,
                    displayName = displayName,
                    mainIndex = mainIndex,
                    totalMainCount = totalMainCount,
                    hasSubs = hasSubs,
                    isExpanded = isExpanded,
                    onToggleExpand = callbacks.onToggleExpand,
                    dragCallbacks = callbacks.dragCallbacks,
                )
            },
            nameContent = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CriterionNameField(
                        value = criterion.name,
                        onValueChange = callbacks.onNameChange,
                        contentDescription = stringResource(Res.string.rubric_criteria_main_name_label),
                        fontWeight = FontWeight.Medium,
                    )
                    if (hasSubs && !isExpanded) {
                        val subCount = criterion.subCriteria.size
                        Text(
                            text = pluralStringResource(Res.plurals.rubric_criteria_sub_count, subCount, subCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                }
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

@Composable
private fun MainCriterionLeading(
    criterionId: String,
    displayName: String,
    mainIndex: Int,
    totalMainCount: Int,
    hasSubs: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    dragCallbacks: CriteriaDragCallbacks,
) {
    val expandedStateText = stringResource(
        if (isExpanded) Res.string.rubric_criteria_expanded else Res.string.rubric_criteria_collapsed,
    )
    val toggleLabel = stringResource(
        if (isExpanded) Res.string.rubric_criteria_hide_subs_cd else Res.string.rubric_criteria_show_subs_cd,
        displayName,
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        CriteriaDragHandle(
            dragKey = criterionId,
            displayName = displayName,
            canMoveUp = mainIndex > 0,
            canMoveDown = mainIndex < totalMainCount - 1,
            callbacks = dragCallbacks,
        )
        if (hasSubs) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onToggleExpand)
                    .semantics {
                        contentDescription = toggleLabel
                        stateDescription = expandedStateText
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Rounded.KeyboardArrowDown
                    } else {
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(modifier = Modifier.width(28.dp))
        }
    }
}

private val previewCallbacks = MainCriterionRowCallbacks(
    onToggleExpand = {},
    onNameChange = {},
    onWeightClick = {},
    onDeleteClick = {},
    dragCallbacks = CriteriaDragCallbacks({}, {}, {}, {}, {}, {}),
)

@Preview
@Composable
private fun MainCriterionRowExpandedLightPreview() = AppTheme(darkTheme = false) {
    MainCriterionRow(
        criterion = Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 0.3,
            subCriteria = persistentListOf(Criterion(id = "range", name = "Range", weight = 1.0)),
        ),
        mainIndex = 0,
        totalMainCount = 3,
        isExpanded = true,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Phone),
        dragState = CriterionRowDragVisualState(isDragging = false, isDropTarget = false),
        callbacks = previewCallbacks,
    )
}

@Preview
@Composable
private fun MainCriterionRowCollapsedDarkPreview() = AppTheme(darkTheme = true) {
    MainCriterionRow(
        criterion = Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 0.4,
            subCriteria = persistentListOf(
                Criterion(id = "a", name = "Accents", weight = 0.5),
                Criterion(id = "b", name = "Conjugation", weight = 0.5),
            ),
        ),
        mainIndex = 1,
        totalMainCount = 3,
        isExpanded = false,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Desktop),
        dragState = CriterionRowDragVisualState(isDragging = false, isDropTarget = false),
        callbacks = previewCallbacks,
    )
}
