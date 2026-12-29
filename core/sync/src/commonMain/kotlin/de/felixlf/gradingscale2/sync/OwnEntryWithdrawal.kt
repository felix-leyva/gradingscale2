package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** For a write on its way, and then for the removal. A sign-out does not wait longer: the entry only keeps a name in a list. */
private val LONGEST_WAIT = 3.seconds

/** Takes the entry of this device out of the account of the stored owner, and keeps it out while the sign-out runs. */
internal class OwnEntryWithdrawal(
    private val feed: SyncFeed,
    private val server: SyncServer,
    private val ownEntry: OwnDeviceEntry,
) {
    /** While a write is still on its way the entry stays: removed now, it could come back. */
    suspend fun <T> during(signOut: suspend () -> T): T {
        if (!ownEntry.hold(LONGEST_WAIT)) return signOut()
        return try {
            attempt("Removing the entry of this device") { withTimeoutOrNull(LONGEST_WAIT) { remove() } }
            signOut()
        } finally {
            ownEntry.release()
        }
    }

    /** Without an owner there is no entry. The transport sends nothing unless the owner is signed in. */
    private suspend fun remove() {
        val owner = feed.owner().first()
        val account = SyncPermit.Run(owner.uid ?: return, owner.deviceId ?: return)
        ownEntry.forget(account)
        server.transport(account.uid, account.deviceId).removeOwnDevice()
    }
}
