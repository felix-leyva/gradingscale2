package de.felixlf.gradingscale2.entities.features.account.panel

/** The question before signing out, and its call. */
internal data class PanelSignOut(
    val step: SignOutStep = SignOutStep.Choice(canRemove = false),
    val isRunning: Boolean = false,
    val hasFailed: Boolean = false,
    /** The window was closed during the call, and the call ended with something that the teacher must hear. */
    val reopensWindow: Boolean = false,
)
