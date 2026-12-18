package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import kotlinx.collections.immutable.ImmutableList

/**
 * What a criteria tree host shows when `onPieClick` fires: a sheet on phones and a dialog on desktop, using the
 * tree's own breakpoint so the pie button behaves consistently with the tree layout.
 */
@Composable
internal fun GradeShareOverlay(
    criteria: ImmutableList<Criterion>,
    onDismiss: () -> Unit,
    layout: CriteriaTreeLayout = currentCriteriaTreeLayout(),
) {
    when (layout) {
        CriteriaTreeLayout.Phone -> GradeShareSheet(criteria = criteria, onDismiss = onDismiss)
        CriteriaTreeLayout.Desktop -> GradeShareDialog(criteria = criteria, onDismiss = onDismiss)
    }
}
