package de.felixlf.gradingscale2.account

/** What the host handed to the account panel. */
internal class PanelCallbacks(
    val onSignInAgain: () -> Unit,
    val onDeleteAccount: () -> Unit,
    val onShowSyncChanges: () -> Unit,
    val onSignInMethods: () -> Unit,
    val onSettings: () -> Unit,
    val onMySharedItems: (() -> Unit)?,
    val onUpdate: (() -> Unit)?,
)
