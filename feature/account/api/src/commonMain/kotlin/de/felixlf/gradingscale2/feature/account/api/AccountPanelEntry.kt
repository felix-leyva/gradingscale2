package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * The account sheet (screen v2 06), or beside a navigation rail of [railWidth] a panel. It calls [onSignInAgain] at once
 * instead of showing where the sign-in window belongs: signed out, still restoring, address not confirmed, or an unfinished
 * deletion of this account. A callback which is null is not offered: the shell decides, because this feature knows nothing
 * of sharing or app stores. Every other callback replaces the panel. A sign-out can remove the data on this device, but only
 * after [leaveScreens] returned: then no screen is open that could still write.
 */
fun interface AccountPanelEntry {
    @Composable
    operator fun invoke(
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
    )
}
