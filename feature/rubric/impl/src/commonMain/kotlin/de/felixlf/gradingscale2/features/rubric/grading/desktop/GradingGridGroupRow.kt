package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_subtotal
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_share
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridRow
import de.felixlf.gradingscale2.features.rubric.grading.gradingMainResultText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * A main criterion's row on surfaceContainerLow: name and "30% of final grade" at the start, "Subtotal" and its value
 * at the end ("Grade 2 · 90%" in primary when complete, else "2 of 3 graded" / "Not graded yet", or in the error colour
 * "1 grade can't be read"). Both ends stay in
 * view while the grid scrolls sideways (board `position: sticky` left and right).
 */
@Composable
internal fun GradingGridGroupRow(group: GradingGridRow.Group, scroll: ScrollState, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .pinnedToViewport(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = nameOrMissing(group.name),
            style = desktopTextStyle(14, 20, FontWeight.Medium),
            color = if (group.name.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = stringResource(Res.string.rubric_grading_share, group.weightText.localizedDecimals()),
            style = desktopTextStyle(12, 16),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = stringResource(Res.string.rubric_grading_desktop_subtotal),
            style = desktopTextStyle(12, 16),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = gradingMainResultText(
                gradedCount = group.gradedCount,
                totalCount = group.totalCount,
                damagedCount = group.damagedCount,
                levelGoneCount = group.levelGoneCount,
                gradeName = group.subtotalGradeName,
                percentText = group.subtotalPercentText,
            ),
            style = desktopTextStyle(14, 20, FontWeight.Medium),
            color = when {
                group.damagedCount > 0 || group.levelGoneCount > 0 -> MaterialTheme.colorScheme.error
                group.subtotalPercentText == null -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
private fun GradingGridGroupRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val complete = GradingGridRow.Group("vocab", "Vocabulary", "30", 2, 2, "90", "2")
    val groups = persistentListOf(
        complete,
        complete.copy(
            key = "grammar",
            name = "Grammar",
            weightText = "40",
            gradedCount = 2,
            totalCount = 3,
            subtotalPercentText = null,
            subtotalGradeName = null,
        ),
        complete.copy(key = "listening", name = "Listening", gradedCount = 0, subtotalPercentText = null, subtotalGradeName = null),
        complete.copy(
            key = "kmk",
            name = "Grammar",
            weightText = "40",
            totalCount = 3,
            gradedCount = 3,
            subtotalPercentText = "89.5",
            subtotalGradeName = "13 (1-)",
        ),
        complete.copy(
            key = "damaged",
            name = "Grammar",
            weightText = "40",
            totalCount = 3,
            gradedCount = 2,
            subtotalPercentText = null,
            subtotalGradeName = null,
            damagedCount = 1,
        ),
        complete.copy(
            key = "gone",
            name = "Vocabulary",
            gradedCount = 1,
            subtotalPercentText = null,
            subtotalGradeName = null,
            levelGoneCount = 1,
        ),
    )
    Column {
        groups.forEach { GradingGridGroupRow(group = it, scroll = rememberScrollState()) }
    }
}

@Preview(widthDp = 1000)
@Composable
private fun GradingGridGroupRowLightPreview() = GradingGridGroupRowsPreview(darkTheme = false)

@Preview(widthDp = 1000)
@Composable
private fun GradingGridGroupRowDarkPreview() = GradingGridGroupRowsPreview(darkTheme = true)
