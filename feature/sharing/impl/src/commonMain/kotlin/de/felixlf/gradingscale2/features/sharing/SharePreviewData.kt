package de.felixlf.gradingscale2.features.sharing

import de.felixlf.gradingscale2.entities.features.sharing.ShareDetails
import de.felixlf.gradingscale2.entities.features.sharing.ShareNotice
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.entities.sharing.SharingError

/** The form of the boards. */
internal object SharePreviewData {
    fun rubricForm(
        notice: ShareNotice = ShareNotice.None,
        error: SharingError? = null,
        isSending: Boolean = false,
    ) = ShareUIState.Form(
        itemName = "Oral exam",
        isRubric = true,
        details = ShareDetails(name = "Oral exam, year 9", country = "DE", subject = "Spanish"),
        notice = notice,
        error = error,
        isSending = isSending,
        scaleName = "School grades",
        hasDescriptors = true,
    )
}
