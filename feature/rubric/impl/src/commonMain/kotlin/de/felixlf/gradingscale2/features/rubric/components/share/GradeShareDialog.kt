package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import kotlinx.collections.immutable.ImmutableList

/**
 * Stateful desktop container. The platform default dialog width is too narrow for a 240 dp pie plus legend, so
 * it is disabled and [GradeShareDialogContent] caps its own width instead.
 */
@Composable
internal fun GradeShareDialog(
    criteria: ImmutableList<Criterion>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val breakdown = remember(criteria) { GradeShareCalculator.breakdown(criteria) }
    var selectedId by rememberGradeShareSelectionState(criteria)
    val selection = remember(breakdown, selectedId) { GradeShareSelection.resolve(breakdown, selectedId) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GradeShareDialogContent(
            breakdown = breakdown,
            selection = selection,
            modifier = modifier.padding(24.dp),
            onSelect = { selectedId = it },
            onDismiss = onDismiss,
        )
    }
}
