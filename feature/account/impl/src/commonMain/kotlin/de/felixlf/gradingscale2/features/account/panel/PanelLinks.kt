package de.felixlf.gradingscale2.features.account.panel

/** Where the panel leads. A null link is not offered. */
internal data class PanelLinks(
    val onSignInAgain: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    val onShowSyncChanges: () -> Unit = {},
    val onSignInMethods: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onMySharedItems: (() -> Unit)? = null,
    val onUpdate: (() -> Unit)? = null,
)
