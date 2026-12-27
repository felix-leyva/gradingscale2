package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ShareId

internal data class SharedOpening(val id: ShareId, val attempt: Int = 0)
