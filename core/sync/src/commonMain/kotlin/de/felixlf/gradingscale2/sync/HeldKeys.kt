package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder

/** Whether these server keys, as `sync_parked` has them, name the row [key]. One the server cannot have is never held. */
internal fun Set<String>.holds(key: RowKey): Boolean =
    SyncRowEncoder.encodeKey(key).fold(ifLeft = { false }, ifRight = { it in this })
