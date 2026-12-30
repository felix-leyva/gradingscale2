package de.felixlf.gradingscale2.feature.sharing.api

import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode

/** The shared item a teacher looks at and who shared it ([by]). [sharedBy] is null if that person gave no name. */
data class ModerationTarget(val id: ShareId, val type: SharedType, val by: SharerCode, val sharedBy: String?, val name: String)
