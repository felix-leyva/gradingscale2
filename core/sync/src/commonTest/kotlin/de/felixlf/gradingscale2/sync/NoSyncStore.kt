package de.felixlf.gradingscale2.sync

import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

object NoSyncStore : SyncStore {
    override suspend fun <T> transaction(block: suspend SyncTransaction.() -> T): Option<T> = None
}
