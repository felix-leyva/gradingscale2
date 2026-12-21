package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.features.rubric.components.RubricModalBottomSheet
import kotlinx.collections.immutable.ImmutableList

/** Phone scale picker of the wizard and the editor; a pick closes the sheet in the same gesture (board behaviour). */
@Composable
internal fun GradeScaleSheet(
    gradeScales: ImmutableList<GradeScale>,
    selectedId: String?,
    subtitle: String?,
    onSelect: (gradeScaleId: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RubricModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
    ) {
        GradeScaleSheetContent(
            gradeScales = gradeScales,
            selectedId = selectedId,
            subtitle = subtitle,
            onSelect = { id ->
                onSelect(id)
                onDismiss()
            },
            onClose = onDismiss,
        )
    }
}
