package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * [PullChanges] for the account [uid]. [appVersion] decides when unreadable rows are tried again. Push after it: its repairs
 * are changes of this device, and the others get them only from there.
 */
fun pullChanges(
    uid: String,
    store: SyncStore,
    transport: SyncTransport,
    appVersion: String,
    onParked: ParkedRowReport,
): PullChanges = PullChangesImpl(uid, store, transport, PageApplier(store, appVersion, onParked))
