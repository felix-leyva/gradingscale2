package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.ShareId

/**
 * One version of an item which was taken offline. The id alone is not enough: a publish whose answer was lost keeps its
 * id, so the same id can be online again.
 */
internal data class StoppedShare(val id: ShareId, val createdAt: Long) {
    constructor(share: OwnShare) : this(share.id, share.createdAt)
}
