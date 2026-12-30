package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_entry
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sync_now
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIState
import de.felixlf.gradingscale2.entities.features.account.panel.PanelStateCard
import de.felixlf.gradingscale2.features.account.signin.LinkButton
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PanelActions(
    uiState: AccountPanelUIState,
    links: PanelLinks = PanelLinks(),
    onCommand: (AccountPanelCommand) -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (uiState.canSyncNow) {
            SecondaryButton(
                text = stringResource(Res.string.account_panel_sync_now),
                enabled = true,
                isBusy = uiState.isSyncing,
                onClick = { onCommand(AccountPanelCommand.SyncNow) },
                // Quiet while offline, where it can do nothing yet (v1 06).
                contentColor = if (uiState.card is PanelStateCard.Offline) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        LinkButton(
            text = stringResource(Res.string.account_panel_sign_out),
            enabled = true,
            onClick = { onCommand(AccountPanelCommand.AskSignOut) },
        )
        if (uiState.canDeleteAccount) {
            LinkButton(
                text = stringResource(Res.string.account_delete_entry),
                enabled = true,
                onClick = links.onDeleteAccount,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun PanelActionsPreview(darkTheme: Boolean, uiState: AccountPanelUIState) = AppTheme(darkTheme = darkTheme) {
    Surface { PanelActions(uiState) }
}

@Preview(widthDp = 390)
@Composable
private fun PanelActionsLightPreview() = PanelActionsPreview(darkTheme = false, previewPanel())

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelActionsSyncingDarkPreview() = PanelActionsPreview(darkTheme = true, previewPanel().copy(isSyncing = true))
