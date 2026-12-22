package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing

/** Phone list padding; the desktop table passes its tighter 8/12 dp. */
internal val DescriptorGroupHeaderListPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)

/** Shared by list and table: name + "x% of the final grade" on the same baseline; background surfaceContainerLow. */
@Composable
internal fun DescriptorGroupHeader(
    group: DescriptorCriterionGroup,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = DescriptorGroupHeaderListPadding,
) {
    // FlowRow: at 320 dp × 200 % the share text moves under the name instead of squeezing it to one letter per line.
    FlowRow(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(contentPadding)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = nameOrMissing(group.mainName),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (group.mainName.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = descriptorGroupShareText(group.shareOfTotal),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Preview
@Composable
private fun DescriptorGroupHeaderLightPreview() = AppTheme(darkTheme = false) {
    DescriptorGroupHeader(group = DescriptorPreviewData.germanModel.groups[1])
}

@Preview
@Composable
private fun DescriptorGroupHeaderDarkPreview() = AppTheme(darkTheme = true) {
    DescriptorGroupHeader(group = DescriptorPreviewData.germanModel.groups[0])
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DescriptorGroupHeaderHugeFontPreview() = AppTheme(darkTheme = false) {
    DescriptorGroupHeader(group = DescriptorPreviewData.germanModel.groups[1])
}
