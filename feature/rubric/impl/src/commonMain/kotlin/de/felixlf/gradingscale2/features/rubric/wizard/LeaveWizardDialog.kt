package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

private val DIALOG_WIDTH = 440.dp

/** Desktop leave flow (440 dp, 28 dp corners); Esc / outside click map to "Keep editing". */
@Composable
internal fun LeaveWizardDialog(
    titleName: String?,
    canSaveDraft: Boolean,
    onSaveDraft: () -> Unit,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Dialog(onDismissRequest = onKeepEditing) {
        Surface(
            modifier = modifier.widthIn(max = DIALOG_WIDTH),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            LeaveWizardContent(
                titleName = titleName,
                canSaveDraft = canSaveDraft,
                isDesktop = true,
                onSaveDraft = onSaveDraft,
                onKeepEditing = onKeepEditing,
                onDiscard = onDiscard,
            )
        }
    }
}
