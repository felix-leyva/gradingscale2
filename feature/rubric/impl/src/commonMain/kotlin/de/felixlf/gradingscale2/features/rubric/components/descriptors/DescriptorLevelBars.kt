package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList

private val WIDE_BAR_WIDTH = 18.dp
private val COMPACT_BAR_WIDTH = 10.dp
private val BAR_HEIGHT = 6.dp
private val BAR_GAP = 3.dp

/** Decorative bars; [compact] = model.usesCompactBars selects 10 dp instead of 18 dp width (height 6 dp, gap 3 dp). */
@Composable
internal fun DescriptorLevelBars(
    levelWritten: ImmutableList<Boolean>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val barWidth = if (compact) COMPACT_BAR_WIDTH else WIDE_BAR_WIDTH
    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(BAR_GAP),
    ) {
        levelWritten.forEach { isWritten ->
            Box(
                modifier = Modifier
                    .size(width = barWidth, height = BAR_HEIGHT)
                    .clip(CircleShape)
                    .background(if (isWritten) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

@Preview
@Composable
private fun DescriptorLevelBarsLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        DescriptorLevelBars(
            levelWritten = DescriptorPreviewData.germanModel.groups[1].leaves[0].levelWritten,
            compact = false,
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun DescriptorLevelBarsCompactDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        DescriptorLevelBars(
            levelWritten = DescriptorPreviewData.pointsModel.groups[1].leaves[0].levelWritten,
            compact = true,
            modifier = Modifier.padding(8.dp),
        )
    }
}
