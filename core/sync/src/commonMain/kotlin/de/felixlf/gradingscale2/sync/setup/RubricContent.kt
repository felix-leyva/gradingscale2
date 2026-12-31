package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem

/**
 * The place in the list is not compared: it is the time of creation, which differs between devices. So equal does not mean
 * that there is nothing to write: only a row with the account's place too is known.
 */
internal fun SyncItem.Rubric.hasContentOf(other: SyncItem.Rubric): Boolean =
    ContentHash.of(copy(sortKey = 0)) == ContentHash.of(other.copy(sortKey = 0))
