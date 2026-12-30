package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_waiting_remove
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.pluralStringResource

/** The amber sentence about changes which the server does not have. */
@Composable
internal fun SignOutWaitingNotice(waitingChanges: Int, removes: Boolean) {
    val text = if (removes) Res.plurals.account_panel_sign_out_waiting_remove else Res.plurals.account_panel_sign_out_waiting
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.rubricColors.warningContainer,
        contentColor = MaterialTheme.rubricColors.onWarningContainer,
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null)
            Text(pluralStringResource(text, waitingChanges, waitingChanges), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutWaitingNoticePreview() = AppTheme(darkTheme = false) {
    Surface { SignOutWaitingNotice(waitingChanges = 5, removes = false) }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutWaitingNoticeRemoveDarkPreview() = AppTheme(darkTheme = true) {
    Surface { SignOutWaitingNotice(waitingChanges = 1, removes = true) }
}
