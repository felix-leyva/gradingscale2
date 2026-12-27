package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport

/** [databaseUrl]: the root of the database that also holds the shares, blank if this build has none. */
internal class RtdbSyncServer(
    databaseUrl: String,
    private val newTransport: (databaseUrl: String, uid: String, deviceId: String) -> SyncTransport,
) : SyncServer {
    private val url = databaseUrl.trim()

    override val isConfigured: Boolean = url.isNotEmpty()

    override fun transport(uid: String, deviceId: String): SyncTransport {
        check(isConfigured) { "This build has no sync server" }
        return newTransport(url, uid, deviceId)
    }
}
