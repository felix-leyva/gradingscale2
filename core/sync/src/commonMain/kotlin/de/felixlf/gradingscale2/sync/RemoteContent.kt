package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** What a server row says. No data classes: items hold names. */
internal sealed interface RemoteContent {
    class Upsert(val item: SyncItem, val rev: Long) : RemoteContent

    /** [keptItem]: a class keeps its content, so that it can come back (#113). Null if it has none or nobody can read it. */
    class Tombstone(val key: RowKey, val rev: Long, val keptItem: SyncItem?) : RemoteContent

    /** This app version cannot tell what happened to the row. */
    data object Unreadable : RemoteContent
}
