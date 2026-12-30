package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import de.felixlf.gradingscale2.feature.account.api.AccountPanelEntry

/**
 * A class and no lambda like the other entries: from ten parameters on, the Compose compiler counts those of a lambda
 * differently from those of the interface, and the web build fails.
 */
internal class AccountPanelEntryImpl : AccountPanelEntry {
    @Composable
    override fun invoke(
        railWidth: Dp?,
        onDismiss: () -> Unit,
        onSignInAgain: () -> Unit,
        onDeleteAccount: () -> Unit,
        onShowSyncChanges: () -> Unit,
        onSignInMethods: () -> Unit,
        onSettings: () -> Unit,
        onMySharedItems: (() -> Unit)?,
        onUpdate: (() -> Unit)?,
        leaveScreens: suspend () -> Unit,
    ) = AccountPanelWindow(
        railWidth = railWidth,
        onDismiss = onDismiss,
        links = PanelLinks(
            onSignInAgain = onSignInAgain,
            onDeleteAccount = onDeleteAccount,
            onShowSyncChanges = onShowSyncChanges,
            onSignInMethods = onSignInMethods,
            onSettings = onSettings,
            onMySharedItems = onMySharedItems,
            onUpdate = onUpdate,
        ),
        leaveScreens = leaveScreens,
    )
}
