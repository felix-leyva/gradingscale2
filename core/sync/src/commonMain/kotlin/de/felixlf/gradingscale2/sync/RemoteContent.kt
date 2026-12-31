package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow

/** What a server row says. No data classes: items hold names. */
internal sealed interface RemoteContent {
    /** [by]: the device that wrote this version. */
    class Upsert(val item: SyncItem, val rev: Long, val by: String) : RemoteContent {
        fun asKnown(): KnownRow = KnownRow(item.key, rev, isDeleted = false, hash = ContentHash.of(item), base = SyncBase.of(item))
    }

    /** [keptItem]: a rubric or a class keeps its content, so that it can come back. Null if it has none or nobody can read it. */
    class Tombstone(val key: RowKey, val rev: Long, val by: String, val keptItem: SyncItem?) : RemoteContent {
        /**
         * The content that an evaluation can need back ([SyncBase.isKept]; no other row has any): the tombstone's, which is the
         * server's last living version, or what was known [before], because nobody can fetch it again.
         */
        fun asKnown(before: KnownRow?): KnownRow =
            KnownRow(key, rev, isDeleted = true, hash = null, base = keptItem?.let { SyncBase.of(it) } ?: before?.base)
    }

    /** This app version cannot tell what happened to the row. */
    data object Unreadable : RemoteContent
}
