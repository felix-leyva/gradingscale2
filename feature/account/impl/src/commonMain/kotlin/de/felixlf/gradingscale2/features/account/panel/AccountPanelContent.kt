package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIState
import de.felixlf.gradingscale2.theme.AppTheme

/** The account and its sync (v2 06, 13), or in its place the question before signing out. */
@Composable
internal fun AccountPanelContent(
    uiState: AccountPanelUIState,
    contentPadding: PaddingValues,
    links: PanelLinks = PanelLinks(),
    isWide: Boolean = false,
    onCommand: (AccountPanelCommand) -> Unit = {},
) {
    val signOut = uiState.signOut
    if (signOut != null) {
        PanelSignOutContent(signOut, uiState.waitingChanges, onCommand)
        return
    }
    val account = uiState.account ?: return
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PanelHeader(account)
        uiState.card?.let { PanelStateCardView(it, links) }
        uiState.look?.let { PanelLookCardView(it, onLook = links.onShowSyncChanges) }
        PanelDevices(uiState.devices)
        PanelRows(uiState, links)
        PanelActions(uiState, links, isWide, onCommand)
    }
}

@Composable
private fun AccountPanelContentPreview(darkTheme: Boolean, uiState: AccountPanelUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        AccountPanelContent(uiState, PaddingValues(24.dp), PanelLinks(onMySharedItems = {}, onUpdate = {}))
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AccountPanelSyncedPreview() = AccountPanelContentPreview(darkTheme = false, previewPanel())

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun AccountPanelLookDarkPreview() = AccountPanelContentPreview(darkTheme = true, previewPanelToLookAt())

@Preview(widthDp = 320, heightDp = 1600, fontScale = 2f)
@Composable
private fun AccountPanelExpiredLargeTextPreview() = AccountPanelContentPreview(darkTheme = false, previewPanelExpired())
