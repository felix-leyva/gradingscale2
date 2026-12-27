package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.ParkReason

/** What became of one server row. */
internal data class RowResult(
    val collection: String,
    /** It was taken over, or parked with other content than before. */
    val isNews: Boolean,
    /** Null if the row is not parked, was parked for the same reason before, or only waits for the last page. */
    val newlyParkedAs: ParkReason?,
)
