package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_body
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_body_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_button
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_title
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Shown above a list while the server takes nothing from a version this old. [onUpdate] is null where the app cannot lead there. */
@Composable
fun UpdateAppNotice(waitingChanges: Int, onUpdate: (() -> Unit)?, modifier: Modifier = Modifier) = AccountNotice(
    title = stringResource(Res.string.account_sync_update_title),
    body = if (waitingChanges > 0) {
        pluralStringResource(Res.plurals.account_sync_update_body_waiting, waitingChanges, waitingChanges)
    } else {
        stringResource(Res.string.account_sync_update_body)
    },
    action = onUpdate?.let { stringResource(Res.string.account_sync_update_button) },
    onAction = { onUpdate?.invoke() },
    modifier = modifier,
)

@Composable
private fun UpdateAppNoticePreview(darkTheme: Boolean, waitingChanges: Int, onUpdate: (() -> Unit)? = {}) =
    AppTheme(darkTheme = darkTheme) {
        Surface { UpdateAppNotice(waitingChanges, onUpdate, modifier = Modifier.padding(16.dp)) }
    }

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun UpdateAppNoticeLightPreview() = UpdateAppNoticePreview(darkTheme = false, waitingChanges = 4)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun UpdateAppNoticeWithoutButtonDarkPreview() =
    UpdateAppNoticePreview(darkTheme = true, waitingChanges = 0, onUpdate = null)

@Preview(widthDp = 320, heightDp = 1400, fontScale = 2f)
@Composable
private fun UpdateAppNoticeHugeFontPreview() = UpdateAppNoticePreview(darkTheme = false, waitingChanges = 1)
