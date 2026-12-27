package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** A living server row that is parked because its place is missing here. Not a data class: [remote] holds names. */
internal class WaitingRow(val remote: RemoteRow, val upsert: RemoteContent.Upsert) {
    val item: SyncItem = upsert.item
    val key: RowKey = item.key
}
