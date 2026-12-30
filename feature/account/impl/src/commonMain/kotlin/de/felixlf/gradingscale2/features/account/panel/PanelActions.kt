package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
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

/** For a link which starts a line at the left: its text then starts where the content does. */
private val FlushPadding = PaddingValues(vertical = 8.dp)

/** [isWide]: side by side and to the left, as in the panel beside a rail (v1 11); else stacked, as in the sheet. */
@Composable
internal fun PanelActions(
    uiState: AccountPanelUIState,
    links: PanelLinks = PanelLinks(),
    isWide: Boolean = false,
    onCommand: (AccountPanelCommand) -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = if (isWide) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (isWide) {
            // It wraps where large text leaves no room for both.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (uiState.canSyncNow) SyncNowButton(uiState, Modifier.align(Alignment.CenterVertically), onCommand)
                val padding = if (uiState.canSyncNow) ButtonDefaults.TextButtonContentPadding else FlushPadding
                SignOutLink(Modifier.align(Alignment.CenterVertically), padding, onCommand)
            }
        } else {
            if (uiState.canSyncNow) SyncNowButton(uiState, Modifier.fillMaxWidth(), onCommand)
            SignOutLink(Modifier, ButtonDefaults.TextButtonContentPadding, onCommand)
        }
        if (uiState.canDeleteAccount) {
            LinkButton(
                text = stringResource(Res.string.account_delete_entry),
                enabled = true,
                onClick = links.onDeleteAccount,
                color = MaterialTheme.colorScheme.error,
                contentPadding = if (isWide) FlushPadding else ButtonDefaults.TextButtonContentPadding,
            )
        }
    }
}

@Composable
private fun SyncNowButton(uiState: AccountPanelUIState, modifier: Modifier, onCommand: (AccountPanelCommand) -> Unit) {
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
        modifier = modifier,
    )
}

@Composable
private fun SignOutLink(modifier: Modifier, contentPadding: PaddingValues, onCommand: (AccountPanelCommand) -> Unit) {
    LinkButton(
        text = stringResource(Res.string.account_panel_sign_out),
        enabled = true,
        onClick = { onCommand(AccountPanelCommand.AskSignOut) },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

@Composable
private fun PanelActionsPreview(darkTheme: Boolean, uiState: AccountPanelUIState, isWide: Boolean = false) =
    AppTheme(darkTheme = darkTheme) {
        Surface { PanelActions(uiState, isWide = isWide) }
    }

@Preview(widthDp = 390)
@Composable
private fun PanelActionsLightPreview() = PanelActionsPreview(darkTheme = false, previewPanel())

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelActionsSyncingDarkPreview() = PanelActionsPreview(darkTheme = true, previewPanel().copy(isSyncing = true))

@Preview(widthDp = 420)
@Composable
private fun PanelActionsWideDarkPreview() = PanelActionsPreview(darkTheme = true, previewPanel(), isWide = true)
