package de.felixlf.gradingscale2.features.account.panel

/** Where the panel leads. A null link is not offered. */
internal data class PanelLinks(
    val onSignInAgain: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    val onShowSyncChanges: () -> Unit = {},
    val onSignInMethods: () -> Unit = {},
    val onMySharedItems: (() -> Unit)? = null,
    /** The window with the terms for students' data comes once the panel is closed. */
    val onReadTerms: () -> Unit = {},
    val onUpdate: (() -> Unit)? = null,
)
