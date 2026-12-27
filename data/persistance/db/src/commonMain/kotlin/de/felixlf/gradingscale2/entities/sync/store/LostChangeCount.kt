package de.felixlf.gradingscale2.entities.sync.store

/** How many rows of one [collection] lost a change to the deletion of [cause], a server row key. */
internal data class LostChangeCount(val cause: String?, val collection: String, val rowCount: Long)
