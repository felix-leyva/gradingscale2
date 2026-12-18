package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import kotlinx.collections.immutable.ImmutableList

/**
 * Stateful phone container, dismissed by swipe or scrim. The container colour is pinned to surfaceContainerLow
 * because [GradeShareSheetContent] paints the pie gaps in that colour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeShareSheet(
    criteria: ImmutableList<Criterion>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val breakdown = remember(criteria) { GradeShareCalculator.breakdown(criteria) }
    var selectedId by rememberGradeShareSelectionState(criteria)
    val selection = remember(breakdown, selectedId) { GradeShareSelection.resolve(breakdown, selectedId) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        GradeShareSheetContent(
            breakdown = breakdown,
            selection = selection,
            onSelect = { selectedId = it },
        )
    }
}
