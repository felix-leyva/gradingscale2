package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/**
 * How far the rows of one collection are. [done]: rows which the server is known to have alive and which have no change on
 * its way. [waiting]: rows with such a change, a deletion too. A refused change is none.
 */
data class SetupCount(val collection: SyncCollectionType, val done: Int, val waiting: Int)
