package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow

/** A server row that this device has not taken over yet, with what it knows about the row: [entry] is from `sync_parked`. */
internal class DueRow(
    val row: RemoteRow,
    val entry: ParkedRow?,
    val known: KnownRow?,
)
