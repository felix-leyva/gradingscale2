package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharerCode

/** What a report is about. */
internal sealed interface ReportSubject {
    data class Item(val id: ShareId) : ReportSubject

    /** Who shared the item [id]. */
    data class Person(val id: ShareId, val by: SharerCode) : ReportSubject
}
