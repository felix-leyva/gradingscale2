package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

private val SUB_CRITERION_INDENT = 28.dp
private val GRADED_DIRECTLY_INDENT = 16.dp

/**
 * One tappable phone row: name, "x% of the final grade · x of n written" (amber while incomplete), level bars and
 * a pencil. a11y: "Edit level descriptors of <name>, x of n written" replaces the children; bars are decorative.
 */
@Composable
internal fun DescriptorLeafCard(
    row: DescriptorLeafRow,
    isOpen: Boolean,
    compactBars: Boolean,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val rubricColors = MaterialTheme.rubricColors
    val contentDescription = descriptorOpenContentDescription(row)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .background(if (isOpen) rubricColors.warningContainer else rubricColors.raisedCard)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                this.contentDescription = contentDescription
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            }
            .padding(
                start = if (row.isSubCriterion) SUB_CRITERION_INDENT else GRADED_DIRECTLY_INDENT,
                top = 10.dp,
                end = 8.dp,
                bottom = 10.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LeafTexts(row = row, compactBars = compactBars, modifier = Modifier.weight(1f))
        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun LeafTexts(row: DescriptorLeafRow, compactBars: Boolean, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = nameOrMissing(row.name),
            style = MaterialTheme.typography.bodyLarge,
            color = if (row.isNameMissing) colorScheme.error else colorScheme.onSurface,
        )
        Text(
            text = descriptorLeafMetaText(row),
            style = MaterialTheme.typography.bodySmall,
            color = if (row.isComplete) colorScheme.onSurfaceVariant else MaterialTheme.rubricColors.warning,
        )
        if (row.levelCount > 0) {
            DescriptorLevelBars(levelWritten = row.levelWritten, compact = compactBars)
        }
    }
}

@Composable
private fun DescriptorLeafCardPreview(darkTheme: Boolean, row: DescriptorLeafRow, isOpen: Boolean, compactBars: Boolean) =
    AppTheme(darkTheme = darkTheme) {
        DescriptorLeafCard(row = row, isOpen = isOpen, compactBars = compactBars)
    }

@Preview
@Composable
private fun DescriptorLeafCardIncompleteLightPreview() = DescriptorLeafCardPreview(
    darkTheme = false,
    row = DescriptorPreviewData.germanModel.groups[1].leaves[0],
    isOpen = false,
    compactBars = false,
)

@Preview
@Composable
private fun DescriptorLeafCardOpenDarkPreview() = DescriptorLeafCardPreview(
    darkTheme = true,
    row = DescriptorPreviewData.germanModel.groups[1].leaves[0],
    isOpen = true,
    compactBars = false,
)

@Preview
@Composable
private fun DescriptorLeafCardNameMissingLightPreview() = DescriptorLeafCardPreview(
    darkTheme = false,
    row = DescriptorPreviewData.pointsModel.groups[1].leaves[2],
    isOpen = false,
    compactBars = true,
)

@Preview
@Composable
private fun DescriptorLeafCardCompleteDarkPreview() = DescriptorLeafCardPreview(
    darkTheme = true,
    row = DescriptorPreviewData.customModel.groups[0].leaves[1],
    isOpen = false,
    compactBars = false,
)
