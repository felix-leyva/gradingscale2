package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.features.rubric.components.RubricModalBottomSheet

/** Phone leave flow; dismissing the sheet (scrim, drag, back) means "Keep editing". */
@Composable
internal fun LeaveWizardSheet(
    titleName: String?,
    canSaveDraft: Boolean,
    onSaveDraft: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RubricModalBottomSheet(
        onDismissRequest = onKeepEditing,
        modifier = modifier,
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
