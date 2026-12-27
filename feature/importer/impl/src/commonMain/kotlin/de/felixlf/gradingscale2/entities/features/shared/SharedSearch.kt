package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedType

/** [attempt] makes "Retry" a new value. */
internal data class SharedSearch(val type: SharedType, val country: String?, val attempt: Int = 0)
