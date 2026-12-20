package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_many_criteria
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_many_levels
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Board hint above a grid with more than seven columns: "16 levels · scroll sideways …" (criteria in rows) or
 * "9 criteria · … The level column stays in place." when swapped (the board reuses the levels text there, a slip).
 */
@Composable
internal fun ManyColumnsHint(grid: GradingGrid, modifier: Modifier = Modifier) {
    val count = grid.columns.size
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.UnfoldMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp).rotate(90f),
        )
        Text(
            text = stringResource(
                if (grid.axesSwapped) Res.string.rubric_grading_desktop_many_criteria else Res.string.rubric_grading_desktop_many_levels,
                count,
            ),
            style = desktopTextStyle(12, 16),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ManyColumnsHintsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val kmk = GradingDesktopPreviewData.kmkGrid
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ManyColumnsHint(kmk)
            ManyColumnsHint(kmk.copy(axesSwapped = true, columns = kmk.columns.take(9).toImmutableList()))
        }
    }
}

@Preview(widthDp = 700)
@Composable
private fun ManyColumnsHintLightPreview() = ManyColumnsHintsPreview(darkTheme = false)

@Preview(widthDp = 700)
@Composable
private fun ManyColumnsHintDarkPreview() = ManyColumnsHintsPreview(darkTheme = true)
