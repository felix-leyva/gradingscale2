package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** The place in the list is not compared: it is the time of creation, which differs between devices. */
internal fun SyncItem.Rubric.hasContentOf(other: SyncItem.Rubric): Boolean =
    ContentHash.of(copy(sortKey = 0)) == ContentHash.of(other.copy(sortKey = 0))
