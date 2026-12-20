package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

private val DIALOG_WIDTH = 440.dp

/**
 * Phone bottom sheet or desktop dialog around a stateless body (DeleteCriterionSheet / DeleteCriterionDialog look):
 * one wrapper so every evaluation form and confirmation gets the same window on each layout. Scrim, drag, back and
 * Esc all mean [onDismissRequest]. Windows do not render in previews; the bodies have their own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdaptiveModal(
    layout: CriteriaTreeLayout,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    when (layout) {
        CriteriaTreeLayout.Desktop -> Dialog(onDismissRequest = onDismissRequest) {
            Surface(
                modifier = Modifier.widthIn(max = DIALOG_WIDTH),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                content = content,
            )
        }
        CriteriaTreeLayout.Phone -> ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
        ) {
            content()
        }
    }
}
