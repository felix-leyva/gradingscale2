package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.ReportReason

internal sealed interface ReportCommand {
    data class Select(val reason: ReportReason) : ReportCommand

    data class Send(val subject: ReportSubject) : ReportCommand

    /** The window is gone: a report which then fails says so by snackbar. */
    data object Leave : ReportCommand
}
