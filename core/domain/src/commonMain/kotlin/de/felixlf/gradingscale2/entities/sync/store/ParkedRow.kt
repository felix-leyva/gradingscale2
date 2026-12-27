package de.felixlf.gradingscale2.entities.sync.store

/**
 * A server row that this device could not apply, or not completely ([ParkReason.NEWER_SCHEMA]). Not a data class:
 * [source] holds names, which toString() would print.
 */
class ParkedRow(
    /** The key as the server has it; it need not decode. */
    val rowKey: String,
    /** Null if the row has no readable one: then nobody can say whether it is new. Real ones start at 1. */
    val rev: Long?,
    /** The JSON text of the whole row as the server sent it, `deletedAt` included: [ParkedRows.heldTombstoneKeys] reads it. */
    val source: String,
    val reason: ParkReason,
    /** The app version that could not read the row; another one may. */
    val appVersion: String,
)
