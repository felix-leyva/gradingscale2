package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.SyncItem

/** A synced row as this device has it now. [Present] is not a data class: it holds names. */
sealed interface LocalRow {
    /** The item can hold values that the encoder refuses: this device has the row, whatever the server would say. */
    class Present(val item: SyncItem) : LocalRow

    data object Gone : LocalRow

    /** Stored, but no model can be built from it (a damaged rubric). Not [Gone], or the server would get a tombstone. */
    data object Damaged : LocalRow
}
