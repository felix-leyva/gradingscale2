package de.felixlf.gradingscale2.entities.features.account.delete

internal sealed interface DeleteAccountUIEvent {
    /** Nothing is left to ask or to say: close the window. */
    data object Finished : DeleteAccountUIEvent

    /** Close the screens underneath, then send [DeleteAccountCommand.ScreensLeft] or [DeleteAccountCommand.MayBeClosing]. */
    data object LeaveScreens : DeleteAccountUIEvent
}
