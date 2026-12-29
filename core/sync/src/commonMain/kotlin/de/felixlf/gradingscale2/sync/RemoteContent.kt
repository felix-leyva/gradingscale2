package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow

/** What a server row says. No data classes: items hold names. */
internal sealed interface RemoteContent {
    /** [by]: the device that wrote this version. */
    class Upsert(val item: SyncItem, val rev: Long, val by: String) : RemoteContent {
        fun asKnown(): KnownRow = KnownRow(item.key, rev, isDeleted = false, hash = ContentHash.of(item), base = SyncBase.of(item))
    }

    /** [keptItem]: a class keeps its content, so that it can come back. Null if it has none or nobody can read it. */
    class Tombstone(val key: RowKey, val rev: Long, val by: String, val keptItem: SyncItem?) : RemoteContent {
        /** Nobody can fetch the content of a class again after its tombstone, and [WaitingRows] needs it to bring the class back. */
        fun asKnown(before: KnownRow?): KnownRow {
            val isOfClass = key.collection == SyncCollectionType.Classes
            val base = if (isOfClass) keptItem?.let { SyncBase.of(it) } ?: before?.base else null
            return KnownRow(key, rev, isDeleted = true, hash = null, base = base)
        }
    }

    /** This app version cannot tell what happened to the row. */
    data object Unreadable : RemoteContent
}
