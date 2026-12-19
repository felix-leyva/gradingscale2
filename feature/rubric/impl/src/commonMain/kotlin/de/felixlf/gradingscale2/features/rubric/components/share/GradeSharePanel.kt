package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import kotlinx.collections.immutable.ImmutableList

/**
 * Stateful inline host for the wizard review and the desktop wizard preview panel (#15). [gapColor] must be the
 * host card's background.
 */
@Composable
internal fun GradeSharePanel(
    criteria: ImmutableList<Criterion>,
    gapColor: Color,
    modifier: Modifier = Modifier,
    chartSize: Dp = 160.dp,
    caption: (@Composable () -> Unit)? = null,
) {
    val breakdown = remember(criteria) { GradeShareCalculator.breakdown(criteria) }
    var selectedId by rememberGradeShareSelectionState(criteria)
    val selection = remember(breakdown, selectedId) { GradeShareSelection.resolve(breakdown, selectedId) }
    GradeShareContent(
        breakdown = breakdown,
        selection = selection,
        gapColor = gapColor,
        modifier = modifier,
        chartSize = chartSize,
        onSelect = { selectedId = it },
        caption = caption,
    )
}
