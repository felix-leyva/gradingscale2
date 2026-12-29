package de.felixlf.gradingscale2.entities.features.account.setup

internal sealed interface FirstSyncUIEvent {
    /** Close what can still write, then send [FirstSyncCommand.ScreensLeft]. */
    data object LeaveScreens : FirstSyncUIEvent
}
