package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList

/** Phone scale picker of the wizard and the editor; a pick closes the sheet in the same gesture (board behaviour). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradeScaleSheet(
    gradeScales: ImmutableList<GradeScale>,
    selectedId: String?,
    subtitle: String?,
    onSelect: (gradeScaleId: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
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
