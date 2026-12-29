package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_delete_body
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_delete_confirm
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_delete_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** "Delete these grades?", in the place of the list of the grades: the same sheet or panel. */
@Composable
internal fun SetAsideDeleteContent(
    gradeCount: Int,
    layout: AdaptiveLayout,
    isConfirmEnabled: Boolean = true,
    onConfirm: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    ConfirmContent(
        title = pluralStringResource(Res.plurals.sync_set_aside_delete_title, gradeCount, gradeCount),
        body = pluralStringResource(Res.plurals.sync_set_aside_delete_body, gradeCount),
        confirmLabel = stringResource(Res.string.sync_set_aside_delete_confirm),
        layout = layout,
        onConfirm = onConfirm,
        onCancel = onCancel,
        isConfirmEnabled = isConfirmEnabled,
    )
}

@Preview(widthDp = 390)
@Composable
private fun SetAsideDeleteContentPreview() = AppTheme(darkTheme = false) {
    Surface { SetAsideDeleteContent(gradeCount = 2, layout = AdaptiveLayout.Phone) }
}

@Preview(widthDp = 420)
@Composable
private fun SetAsideDeleteContentDesktopPreview() = AppTheme(darkTheme = true) {
    Surface { SetAsideDeleteContent(gradeCount = 1, layout = AdaptiveLayout.Desktop) }
}
