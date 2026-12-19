package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_criterion_column
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private val HEADER_BADGE_SIZE = 28.dp

/** Column headers on surfaceContainer: sticky "CRITERION", then badge + level name + "81–91%" per level. */
@Composable
internal fun DescriptorTableHeaderRow(
    columns: ImmutableList<DescriptorLevelColumn>,
    widths: DescriptorTableWidths,
    fixedCells: Boolean,
    stickyOffsetPx: () -> Int,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(colorScheme.surfaceContainer),
    ) {
        Box(
            modifier = Modifier
                .width(widths.firstColumn)
                .fillMaxHeight()
                .descriptorStickyCell(stickyOffsetPx = stickyOffsetPx, background = colorScheme.surfaceContainer)
                .descriptorCellEndBorder(colorScheme.outlineVariant)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Text(
                text = stringResource(Res.string.rubric_descriptors_criterion_column),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurfaceVariant,
            )
        }
        columns.forEach { column ->
            val cellWidth = if (fixedCells) Modifier.width(widths.fixedCell) else Modifier.weight(1f)
            LevelHeaderCell(column = column, modifier = cellWidth.fillMaxHeight().descriptorCellEndBorder(colorScheme.outlineVariant))
        }
    }
}

@Composable
private fun LevelHeaderCell(column: DescriptorLevelColumn, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DescriptorLevelBadge(column = column, size = HEADER_BADGE_SIZE)
            Text(
                text = column.name,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 18.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = descriptorLevelRangeText(column),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(widthDp = 1100)
@Composable
private fun DescriptorTableHeaderRowGermanLightPreview() = AppTheme(darkTheme = false) {
    DescriptorTableHeaderRow(
        columns = DescriptorPreviewData.germanModel.columns,
        widths = DescriptorTableWidths.Editor,
        fixedCells = false,
        stickyOffsetPx = { 0 },
    )
}

@Preview(widthDp = 1100)
@Composable
private fun DescriptorTableHeaderRowCustomDarkPreview() = AppTheme(darkTheme = true) {
    DescriptorTableHeaderRow(
        columns = DescriptorPreviewData.customModel.columns,
        widths = DescriptorTableWidths.Wizard,
        fixedCells = false,
        stickyOffsetPx = { 0 },
    )
}
