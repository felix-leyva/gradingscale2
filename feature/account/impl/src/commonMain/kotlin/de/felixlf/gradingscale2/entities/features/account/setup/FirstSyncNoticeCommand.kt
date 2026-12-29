package de.felixlf.gradingscale2.entities.features.account.setup

internal sealed interface FirstSyncNoticeCommand {
    /** The card is on a screen again, where the data may have changed meanwhile. */
    data object Shown : FirstSyncNoticeCommand
}
