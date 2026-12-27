package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow

/** One row of the next batch: what is sent, and what the device remembers of it. Not a data class: [write] holds names. */
internal class BatchRow(
    val frozen: FrozenRow,
    val write: RowWrite,
)
