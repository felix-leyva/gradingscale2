package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncStore
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/**
 * [PullChanges] for the account [uid]. [appVersion] decides when unreadable rows are tried again. Not to be run in the app
 * before #113 is complete: until then rows that belong together can stay apart after a pull, such as a grade that waits for
 * its criterion or a class that an evaluation still needs.
 */
fun pullChanges(
    uid: String,
    store: SyncStore,
    transport: SyncTransport,
    appVersion: String,
    onParked: ParkedRowReport,
): PullChanges = PullChangesImpl(uid, store, transport, PageApplier(store, appVersion, onParked))
