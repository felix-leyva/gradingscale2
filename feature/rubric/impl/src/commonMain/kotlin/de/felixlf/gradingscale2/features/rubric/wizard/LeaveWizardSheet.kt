package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Phone leave flow; dismissing the sheet (scrim, drag, back) means "Keep editing". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LeaveWizardSheet(
    titleName: String?,
    canSaveDraft: Boolean,
    onSaveDraft: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onKeepEditing,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    ) {
        LeaveWizardContent(
            titleName = titleName,
            canSaveDraft = canSaveDraft,
            isDesktop = false,
            onSaveDraft = onSaveDraft,
            onKeepEditing = onKeepEditing,
            onDiscard = onDiscard,
        )
    }
}
