package de.felixlf.gradingscale2.features.list.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.features.list.GradeScaleListDialogCommand
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Layout coordinator for grade scale dialog actions.
 * Automatically adapts between an extended row and a compact dropdown menu.
 * [onOpenSettings] is null where the navigation rail has the button; then nothing here leads to the settings.
 */
@Composable
internal fun DialogActionsMenu(
    gradeScaleId: String,
    modifier: Modifier = Modifier,
    isExtended: Boolean = false,
    canShare: Boolean = false,
    onOpenSettings: (() -> Unit)? = null,
    onAction: (GradeScaleListDialogCommand) -> Unit = {},
) {
    if (isExtended) {
        DialogActionsRow(
            gradeScaleId = gradeScaleId,
            canShare = canShare,
            onOpenSettings = onOpenSettings,
            onAction = onAction,
            modifier = modifier,
        )
    } else {
        DialogActionsDropdown(
            gradeScaleId = gradeScaleId,
            canShare = canShare,
            onOpenSettings = onOpenSettings,
            onAction = onAction,
            modifier = modifier,
        )
    }
}

@Preview
@Composable
private fun DialogActionsMenuExtendedPreview() = AppTheme {
    DialogActionsMenu(gradeScaleId = "test-id", isExtended = true, onOpenSettings = {})
}

@Preview
@Composable
private fun DialogActionsMenuCompactPreview() = AppTheme {
    DialogActionsMenu(gradeScaleId = "test-id", isExtended = false)
}
