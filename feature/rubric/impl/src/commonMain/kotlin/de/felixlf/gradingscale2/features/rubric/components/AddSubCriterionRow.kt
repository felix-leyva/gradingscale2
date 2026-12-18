package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_add_sub
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_add_sub_to
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_graded_directly
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AddSubCriterionRow(
    parentName: String,
    hasSubCriteria: Boolean,
    layout: CriteriaTreeLayout,
    metrics: CriteriaTreeMetrics,
    dragState: CriterionRowDragVisualState,
    onAddSubClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val trimmedParentName = parentName.trim()
    val accessibleParentName = trimmedParentName.ifEmpty { stringResource(Res.string.rubric_criteria_name_missing) }
    val accessibleAddTo = stringResource(Res.string.rubric_criteria_add_sub_to, accessibleParentName)
    val buttonLabel = if (layout == CriteriaTreeLayout.Desktop && trimmedParentName.isNotEmpty()) {
        accessibleAddTo
    } else {
        stringResource(Res.string.rubric_criteria_add_sub)
    }
    val hairlineColor = if (rubricColors.isDark) colorScheme.outlineVariant else colorScheme.surfaceContainerHighest

    CriterionRowContainer(
        modifier = modifier,
        backgroundColor = rubricColors.raisedCard,
        isDragging = dragState.isDragging,
        isDropTarget = dragState.isDropTarget,
    ) {
        HorizontalDivider(thickness = 1.dp, color = hairlineColor)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = metrics.addSubIndent, end = 12.dp, top = 2.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            AddSubButton(
                label = buttonLabel,
                accessibleDescription = accessibleAddTo,
                onClick = onAddSubClick,
            )
            if (!hasSubCriteria) {
                Text(
                    text = stringResource(Res.string.rubric_criteria_graded_directly),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun AddSubButton(
    label: String,
    accessibleDescription: String,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
            .semantics { contentDescription = accessibleDescription },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = primary,
        )
    }
}

@Preview
@Composable
private fun AddSubCriterionRowDirectPhoneLightPreview() = AppTheme(darkTheme = false) {
    AddSubCriterionRow(
        parentName = "Execution",
        hasSubCriteria = false,
        layout = CriteriaTreeLayout.Phone,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Phone),
        dragState = CriterionRowDragVisualState(isDragging = false, isDropTarget = false),
        onAddSubClick = {},
    )
}

@Preview
@Composable
private fun AddSubCriterionRowDesktopDarkPreview() = AppTheme(darkTheme = true) {
    AddSubCriterionRow(
        parentName = "Grammar",
        hasSubCriteria = true,
        layout = CriteriaTreeLayout.Desktop,
        metrics = CriteriaTreeMetrics.forLayout(CriteriaTreeLayout.Desktop),
        dragState = CriterionRowDragVisualState(isDragging = false, isDropTarget = false),
        onAddSubClick = {},
    )
}
