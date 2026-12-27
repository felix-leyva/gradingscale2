package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * [PullChanges] for the account [uid]. [appVersion] decides when unreadable rows are tried again. Not to be run in the app
 * before #113: until then a pulled rubric, also one that was merged with a change made here, deletes unsent grades on the
 * criteria it no longer has.
 */
fun pullChanges(
    uid: String,
    store: SyncStore,
    transport: SyncTransport,
    appVersion: String,
    onParked: ParkedRowReport,
): PullChanges = PullChangesImpl(uid, store, transport, PageApplier(store, appVersion, onParked))
