package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.SharingError

internal data class ReportUIState(
    val reason: ReportReason? = null,
    val isSending: Boolean = false,
    val error: SharingError? = null,
    /** The report arrived: the window closes. */
    val isSent: Boolean = false,
) {
    val canSend: Boolean = reason != null && !isSending && !isSent
}
