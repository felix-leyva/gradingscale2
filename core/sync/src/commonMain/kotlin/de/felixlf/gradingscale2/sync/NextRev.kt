package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.KnownRow

/** The only rev the server takes for this row now. */
internal fun KnownRow?.nextRev(): Long = (this?.rev ?: 0) + 1
